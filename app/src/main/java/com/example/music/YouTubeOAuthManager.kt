package com.example.music

import android.accounts.Account
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.util.Log
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

sealed class YouTubeOAuthOutcome {
    data class Authorized(val accessToken: String) : YouTubeOAuthOutcome()
    data class NeedsResolution(val pendingIntent: PendingIntent) : YouTubeOAuthOutcome()
    data class Failed(val message: String, val isUnavailable: Boolean = false) : YouTubeOAuthOutcome()
}

/**
 * Manages incremental read-only OAuth authorization (`youtube.readonly`) via Google Identity
 * [Identity.getAuthorizationClient]. Never requests YouTube scope during initial app sign-in.
 */
object YouTubeOAuthManager {
    private const val TAG = "YouTubeOAuth"

    private tailrec fun Context?.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    suspend fun authorizeReadOnly(
        context: Context,
        preferredEmail: String? = null
    ): YouTubeOAuthOutcome {
        val targetContext: Context = context.findActivity() ?: context
        val cleanEmail = preferredEmail?.trim()?.takeIf {
            it.length in 5..120 && it.contains('@') && !it.contains(' ')
        }
        return try {
            val builder = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(YOUTUBE_READONLY_SCOPE)))
            if (cleanEmail != null) {
                builder.setAccount(Account(cleanEmail, "com.google"))
            }
            val result = Identity.getAuthorizationClient(targetContext)
                .authorize(builder.build())
                .await()
            when {
                result.hasResolution() && result.pendingIntent != null -> {
                    YouTubeOAuthOutcome.NeedsResolution(result.pendingIntent!!)
                }
                !result.accessToken.isNullOrBlank() -> {
                    YouTubeOAuthOutcome.Authorized(result.accessToken!!)
                }
                else -> {
                    YouTubeOAuthOutcome.Failed("YouTube access token was not returned by Google Play Services.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            Log.w(TAG, "AuthorizationClient ApiException code=${e.statusCode}: ${e.message}")
            // If preferredEmail wasn't registered as an Android account on this device, retry once without forcing account
            if (cleanEmail != null && e.statusCode in setOf(4, 5, 10, 16, 12500)) {
                return authorizeReadOnly(context, preferredEmail = null)
            }
            val unavailable = e.statusCode in setOf(7, 8, 10, 16, 17, 12500, 12501, 28444)
            val msg = when (e.statusCode) {
                7 -> "Network error while requesting YouTube permission. Check your internet and retry."
                8 -> "Google Play Services internal error (code 8). Please try again."
                10, 28444 -> "OAuth SHA-1 or YouTube Data API v3 is not configured in Google Cloud Console (code ${e.statusCode})."
                16 -> "YouTube access permission was cancelled (code 16)."
                17 -> "Google Play Services API unavailable on this device (code 17)."
                12500 -> "Google authorization failed (code 12500). Check OAuth consent screen & test users in Google Cloud Console."
                12501 -> "YouTube access permission was cancelled."
                12502 -> "Another Google sign-in prompt is already in progress."
                else -> "YouTube authorization failed (code ${e.statusCode}): ${e.message?.take(120).orEmpty()}"
            }
            YouTubeOAuthOutcome.Failed(msg, isUnavailable = unavailable)
        } catch (e: Exception) {
            Log.w(TAG, "AuthorizationClient failed: ${e.message}")
            YouTubeOAuthOutcome.Failed(
                e.localizedMessage ?: "YouTube authorization is unavailable on this device.",
                isUnavailable = true
            )
        }
    }

    fun getAccessTokenFromIntent(context: Context, data: Intent?): YouTubeOAuthOutcome {
        val targetContext: Context = context.findActivity() ?: context
        if (data == null) {
            return YouTubeOAuthOutcome.Failed("YouTube permission prompt was dismissed.")
        }
        return try {
            val result = Identity.getAuthorizationClient(targetContext)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                YouTubeOAuthOutcome.Authorized(token)
            } else {
                YouTubeOAuthOutcome.Failed("YouTube read permission was not granted.")
            }
        } catch (e: ApiException) {
            Log.w(TAG, "getAuthorizationResultFromIntent ApiException code=${e.statusCode}: ${e.message}")
            YouTubeOAuthOutcome.Failed(
                when (e.statusCode) {
                    10, 28444 -> "OAuth SHA-1 or YouTube Data API v3 configuration mismatch (code ${e.statusCode})."
                    16, 12501 -> "YouTube read permission was cancelled."
                    12500 -> "Google authorization failed (code 12500). Verify OAuth consent screen test users."
                    else -> "Unable to complete YouTube authorization (code ${e.statusCode})."
                }
            )
        } catch (e: Exception) {
            Log.w(TAG, "getAuthorizationResultFromIntent failed: ${e.message}")
            YouTubeOAuthOutcome.Failed(e.localizedMessage ?: "Unable to read YouTube authorization result.")
        }
    }

    suspend fun clearCachedToken(context: Context, token: String?) {
        val clean = token?.trim().orEmpty()
        if (clean.isBlank()) return
        runCatching {
            val req = ClearTokenRequest.builder()
                .setToken(clean)
                .build()
            Identity.getAuthorizationClient(context.applicationContext).clearToken(req).await()
        }.onFailure { err ->
            Log.d(TAG, "clearToken skipped: ${err.message}")
        }
    }
}
