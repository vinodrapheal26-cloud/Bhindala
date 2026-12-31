package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.R
import com.example.ui.i18n.LocalAppStrings
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveGoogleWebClientId(context: Context): String? {
    val value = runCatching {
        context.getString(R.string.default_web_client_id).trim()
    }.getOrDefault("")
    if (value.isBlank() || value.equals("placeholder-web-client-id", ignoreCase = true)) {
        return null
    }
    return value
}

private fun extractGoogleIdToken(credential: Credential): String? {
    return when {
        credential is GoogleIdTokenCredential -> credential.idToken
        credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL -> {
            GoogleIdTokenCredential.createFrom(credential.data).idToken
        }
        else -> null
    }
}

/**
 * Silent auto sign-in on startup using previously authorized Google account.
 * Uses a single GetGoogleIdOption per GetCredentialRequest (API 36 bottom-sheet safety).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
): Job? {
    val existingUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    if (existingUser != null) {
        onAuthSuccess(existingUser)
        return null
    }
    val activity = context.findActivity()
    val clientId = resolveGoogleWebClientId(context)
    if (credentialManager == null || activity == null || clientId == null) {
        onUnauthenticated()
        return null
    }
    val request = runCatching {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
    }.getOrNull() ?: run {
        onUnauthenticated()
        return null
    }
    return scope.launch {
        try {
            val result = withTimeoutOrNull(2_500L) {
                credentialManager.getCredential(activity, request)
            }
            if (result == null) {
                Log.w("Auth", "Silent auto sign-in timed out after 2.5s; leaving button ready.")
                onUnauthenticated()
                return@launch
            }
            val token = extractGoogleIdToken(result.credential)
            if (!token.isNullOrBlank()) {
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                val signedInUser = authResult.user ?: Firebase.auth.currentUser
                if (signedInUser != null) {
                    onAuthSuccess(signedInUser)
                } else {
                    onUnauthenticated()
                }
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("Auth", "Silent auto sign-in skipped: ${e.javaClass.simpleName} - ${e.message}")
            onUnauthenticated()
        }
    }
}

@Suppress("DEPRECATION")
private fun buildClassicGoogleSignInIntent(context: Context): Intent? {
    val clientId = resolveGoogleWebClientId(context) ?: return null
    val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestIdToken(clientId)
        .requestEmail()
        .build()
    return runCatching {
        val client = GoogleSignIn.getClient(context, gso)
        client.signInIntent
    }.getOrNull()
}

@Suppress("DEPRECATION")
private fun handleClassicGoogleSignInResult(
    data: Intent?,
    isHindi: Boolean,
    scope: CoroutineScope,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit
) {
    if (data == null) {
        onAuthCancelled()
        return
    }
    scope.launch {
        try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account = task.getResult(ApiException::class.java)
            val idToken = account?.idToken
            if (idToken.isNullOrBlank()) {
                onAuthError(
                    if (isHindi) "Google से ID टोकन नहीं मिला। कृपया फिर से कोशिश करें।"
                    else "Google did not return an ID token. Please try again."
                )
                return@launch
            }
            val authResult = Firebase.auth
                .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                .await()
            val signedInUser = authResult.user ?: Firebase.auth.currentUser
            if (signedInUser != null) {
                Log.i("Auth", "Classic Google Sign-In succeeded for uid=${signedInUser.uid}")
                onAuthSuccess(signedInUser)
            } else {
                onAuthError(
                    if (isHindi) "साइन इन हुआ लेकिन सेशन नहीं मिला। कृपया फिर से कोशिश करें।"
                    else "Signed in, but active user session was not returned."
                )
            }
        } catch (e: ApiException) {
            Log.w("Auth", "Classic Google Sign-In ApiException status=${e.statusCode}: ${e.message}")
            when (e.statusCode) {
                12501 -> onAuthCancelled() // user cancelled
                10 -> onAuthError(
                    if (isHindi) "Google Sign-In SHA-1 Firebase से मेल नहीं खा रहा है (Code 10)। कृपया AI Studio APK इस्तेमाल करें।"
                    else "Google Sign-In SHA-1 mismatch with Firebase (Code 10). Please verify the build's SHA-1 in Firebase Console."
                )
                7 -> onAuthError(
                    if (isHindi) "इंटरनेट कनेक्शन नहीं है। कृपया नेटवर्क जांचकर दोबारा कोशिश करें।"
                    else "Network error during Google Sign-In (Code 7). Check your internet connection."
                )
                12500 -> onAuthError(
                    if (isHindi) "इस डिवाइस/प्रीव्यू में Google खाते से साइन-इन पूरा नहीं हुआ (Code 12500)। कृपया सेटिंग्स में Google खाता जोड़कर दोबारा कोशिश करें।"
                    else "Google Sign-In failed on this device/preview (Code 12500). Ensure a Google account is added in device Settings and Play Services is updated."
                )
                else -> onAuthError(
                    if (isHindi) "Google लॉगिन पूरा नहीं हो सका (Code ${e.statusCode})। कृपया फिर से कोशिश करें।"
                    else "Google Sign-In could not complete (Code ${e.statusCode}). Please try again."
                )
            }
        } catch (e: Exception) {
            Log.e("Auth", "Classic Google Sign-In failed", e)
            onAuthError(mapFriendlyGoogleAuthError(e, isHindi))
        }
    }
}

/**
 * Interactive Google Sign-In flow via Jetpack Credential Manager.
 * Uses a single GetSignInWithGoogleOption per GetCredentialRequest.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    isHindi: Boolean = false,
    onAuthCancelled: () -> Unit = {},
    onRequestClassicFallback: (() -> Unit)? = null
) {
    if (credentialManager == null) {
        if (onRequestClassicFallback != null) {
            onRequestClassicFallback()
        } else {
            onAuthError(
                if (isHindi) "इस डिवाइस पर Google Sign-In उपलब्ध नहीं है। कृपया Google Play Services अपडेट करें।"
                else "Google Sign-In is unavailable on this device. Please update Google Play Services."
            )
        }
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError(
            if (isHindi) "Google Sign-In विंडो नहीं खुल सकी। कृपया ऐप दोबारा खोलकर कोशिश करें।"
            else "Unable to open Google Sign-In window. Please reopen the app and try again."
        )
        return
    }
    val clientId = resolveGoogleWebClientId(context)
    if (clientId == null) {
        onAuthError(
            if (isHindi) "Google Sign-In कॉन्फ़िगरेशन अधूरा है (default_web_client_id नहीं मिला)।"
            else "Google Sign-In configuration missing: default_web_client_id not found."
        )
        return
    }
    val request = runCatching {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
    }.getOrElse {
        if (onRequestClassicFallback != null) {
            onRequestClassicFallback()
        } else {
            onAuthError(
                if (isHindi) "Google Sign-In शुरू नहीं हो सका: ${it.localizedMessage ?: "कॉन्फ़िगरेशन त्रुटि"}"
                else "Unable to start Google Sign-In: ${it.localizedMessage ?: "invalid configuration"}"
            )
        }
        return
    }
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            val token = extractGoogleIdToken(cred)
            if (!token.isNullOrBlank()) {
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                val signedInUser = authResult.user ?: Firebase.auth.currentUser
                if (signedInUser != null) {
                    Log.i("Auth", "Google Sign-In succeeded for uid=${signedInUser.uid}")
                    onAuthSuccess(signedInUser)
                } else {
                    onAuthError(
                        if (isHindi) "साइन इन हुआ लेकिन सेशन नहीं मिला। कृपया फिर से कोशिश करें।"
                        else "Signed in, but active user session was not returned. Please try again."
                    )
                }
            } else {
                onAuthError(
                    if (isHindi) "अमान्य Google क्रेडेंशियल प्राप्त हुआ।"
                    else "Unexpected credential type received."
                )
            }
        } catch (e: GetCredentialCancellationException) {
            val detail = (e.errorMessage?.toString() ?: e.message.orEmpty()).trim()
            Log.w("Auth", "Google Sign-In cancelled or interrupted: $detail", e)
            val looksLikeConfigOrAccountError =
                detail.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                    detail.contains("28444") ||
                    detail.contains("reauth", ignoreCase = true) ||
                    detail.contains("No credentials", ignoreCase = true) ||
                    detail.contains("cannot find", ignoreCase = true)
            if (looksLikeConfigOrAccountError) {
                if (onRequestClassicFallback != null) {
                    onRequestClassicFallback()
                } else {
                    onAuthError(
                        if (isHindi) "Google Sign-In प्रीव्यू/डिवाइस में बाधित हुआ ($detail)। कृपया 'Classic Google Sign-In' से कोशिश करें।"
                        else "Google Sign-In was interrupted ($detail). Try Classic Google Sign-In below."
                    )
                }
            } else {
                onAuthCancelled()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialUnsupportedException) {
            Log.w("Auth", "Credential Manager unsupported, trying classic fallback", e)
            if (onRequestClassicFallback != null) onRequestClassicFallback()
            else onAuthError(
                if (isHindi) "इस डिवाइस पर वन-टैप Sign-In समर्थित नहीं है।"
                else "One-tap Google Sign-In is unsupported on this device."
            )
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.w("Auth", "Credential Manager provider unavailable, trying classic fallback", e)
            if (onRequestClassicFallback != null) onRequestClassicFallback()
            else onAuthError(
                if (isHindi) "Google Credential प्रदाता उपलब्ध नहीं है। कृपया Google Play Services अपडेट करें।"
                else "Google Credential provider unavailable. Please update Google Play Services."
            )
        } catch (e: GetCredentialUnknownException) {
            Log.w("Auth", "Credential Manager unknown error (${e.message}), trying classic fallback", e)
            if (onRequestClassicFallback != null) onRequestClassicFallback()
            else onAuthError(e.message ?: "Google Sign-In failed. Please try again.")
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credential available on device: ${e.message}", e)
            if (onRequestClassicFallback != null) {
                onRequestClassicFallback()
            } else {
                onAuthError(
                    if (isHindi) "इस डिवाइस पर कोई Google खाता नहीं मिला। कृपया फ़ोन सेटिंग्स में अपना Google खाता जोड़ें और फिर से कोशिश करें।"
                    else "No Google account found on this device. Please add a Google account in device Settings and try again."
                )
            }
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Google Credential Manager failed: ${e.type} - ${e.message}", e)
            val rawDetail = (e.errorMessage?.toString() ?: e.message.orEmpty()).trim()
            val friendlyMsg = when {
                rawDetail.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                    rawDetail.contains("28444") ||
                    rawDetail.contains("10:") -> {
                    if (isHindi) {
                        "Google Sign-In की ऐप साइन की (SHA-1) Firebase से मेल नहीं खा रही है। कृपया AI Studio से बना APK इस्तेमाल करें या Firebase में इस APK का SHA-1 जोड़ें।"
                    } else {
                        "Google Sign-In SHA-1 mismatch with Firebase. Please use the AI Studio build or register this APK's SHA-1 in Firebase Console."
                    }
                }
                rawDetail.contains("network", ignoreCase = true) ||
                    rawDetail.contains("7:") -> {
                    if (isHindi) {
                        "इंटरनेट कनेक्शन कमजोर या बंद है। कृपया नेटवर्क जांचकर दोबारा कोशिश करें।"
                    } else {
                        "Network error during Google Sign-In. Please check your internet connection and try again."
                    }
                }
                isHindi -> {
                    val suffix = if (rawDetail.isNotBlank()) "\n(${rawDetail.take(120)})" else ""
                    "Google खाते से लॉगिन पूरा नहीं हो सका। कृपया Play Services/इंटरनेट जांचें या Classic Google Sign-In आज़माएँ।$suffix"
                }
                else -> rawDetail.ifBlank { "Google Sign-In could not complete (${e.type}). Try Classic Google Sign-In below." }
            }
            onAuthError(friendlyMsg)
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(mapFriendlyGoogleAuthError(e, isHindi))
        }
    }
}

fun performSecureSignOut(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}

private fun mapFriendlyGoogleAuthError(e: Exception, isHindi: Boolean): String {
    return when (e) {
        is FirebaseNetworkException -> {
            if (isHindi) "इंटरनेट कनेक्शन नहीं है। कृपया नेटवर्क जांचें और फिर से कोशिश करें।"
            else "No internet connection. Please check your network and try again."
        }
        is FirebaseAuthException -> {
            when (e.errorCode) {
                "ERROR_TOO_MANY_REQUESTS" -> {
                    if (isHindi) "बहुत बार प्रयास हुए। कृपया थोड़ी देर बाद फिर से कोशिश करें।"
                    else "Too many sign-in attempts. Please wait a moment and try again."
                }
                else -> {
                    e.localizedMessage ?: if (isHindi) "Google लॉगिन विफल रहा, फिर से कोशिश करें।" else "Google Sign-In failed. Please try again."
                }
            }
        }
        else -> {
            e.localizedMessage ?: if (isHindi) "कुछ गलत हो गया, कृपया फिर से कोशिश करें।" else "Something went wrong. Please try again."
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    selectedConnectionMode: String,
    onConnectionModeChanged: (String) -> Unit,
    language: String,
    onLanguageToggle: () -> Unit,
    onRegistrationInProgressChanged: (Boolean) -> Unit = {},
    onEnterPreviewMode: (() -> Unit)? = null,
    onAuthSuccess: (FirebaseUser) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    val isHindi = language == "hi"

    var isGoogleLoading by remember { mutableStateOf(false) }
    var isCheckingSession by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var autoSignInJob by remember { mutableStateOf<Job?>(null) }
    var showClassicFallbackBtn by remember { mutableStateOf(false) }
    var authAttemptGen by remember { mutableStateOf(0) }

    val classicSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        handleClassicGoogleSignInResult(
            data = result.data,
            isHindi = isHindi,
            scope = scope,
            onAuthSuccess = { signedInUser ->
                isGoogleLoading = false
                onRegistrationInProgressChanged(false)
                onAuthSuccess(signedInUser)
            },
            onAuthError = { msg ->
                isGoogleLoading = false
                showClassicFallbackBtn = true
                errorMessage = msg
            },
            onAuthCancelled = {
                isGoogleLoading = false
            }
        )
    }

    fun launchClassicGoogleSignIn() {
        val intent = buildClassicGoogleSignInIntent(context)
        if (intent == null) {
            isGoogleLoading = false
            showClassicFallbackBtn = true
            errorMessage = if (isHindi) {
                "Classic Google Sign-In शुरू नहीं हो सका। कृपया इस डिवाइस पर Google खाता और Play Services जांचें।"
            } else {
                "Unable to launch Classic Google Sign-In. Please verify a Google account and Play Services on this device."
            }
            return
        }
        isGoogleLoading = true
        errorMessage = null
        runCatching {
            classicSignInLauncher.launch(intent)
        }.onFailure { err ->
            isGoogleLoading = false
            showClassicFallbackBtn = true
            errorMessage = if (isHindi) {
                "Google लॉगिन विंडो नहीं खुल सकी: ${err.localizedMessage ?: "अज्ञात त्रुटि"}"
            } else {
                "Could not launch Google Sign-In window: ${err.localizedMessage ?: "unknown error"}"
            }
        }
    }

    LaunchedEffect(Unit) {
        onRegistrationInProgressChanged(false)
        val startGen = authAttemptGen
        autoSignInJob = attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { signedInUser ->
                isCheckingSession = false
                onRegistrationInProgressChanged(false)
                onAuthSuccess(signedInUser)
            },
            onUnauthenticated = {
                if (authAttemptGen == startGen) {
                    isCheckingSession = false
                }
            },
            scope = scope
        )
        if (autoSignInJob == null) {
            isCheckingSession = false
        }
    }

    fun startGoogleSignIn() {
        authAttemptGen += 1
        val prevAutoJob = autoSignInJob
        autoSignInJob = null
        prevAutoJob?.cancel()
        isCheckingSession = false
        errorMessage = null
        isGoogleLoading = true
        onRegistrationInProgressChanged(false)
        scope.launch {
            // Wait briefly for cancelled silent request to unwind so API 36 CredentialManager doesn't collide
            withTimeoutOrNull(600L) { prevAutoJob?.join() }
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { signedInUser ->
                    isGoogleLoading = false
                    onRegistrationInProgressChanged(false)
                    onAuthSuccess(signedInUser)
                },
                onAuthError = { msg ->
                    isGoogleLoading = false
                    showClassicFallbackBtn = true
                    errorMessage = msg
                },
                scope = scope,
                isHindi = isHindi,
                onAuthCancelled = {
                    isGoogleLoading = false
                },
                onRequestClassicFallback = {
                    showClassicFallbackBtn = true
                    launchClassicGoogleSignIn()
                }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Language Toggle Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilterChip(
                    selected = isHindi,
                    onClick = onLanguageToggle,
                    label = {
                        Text(
                            text = if (isHindi) "हिंदी / EN" else "EN / हिंदी",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.testTag("auth_language_toggle")
                )
            }

            Spacer(Modifier.height(4.dp))

            // Brand Logo & Welcome Header
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_bhindla_logo),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = strings.signInTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // Primary Google Sign-In Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = if (isHindi) "अपने Google खाते से जुड़ें" else "Sign in with your Google Account",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = strings.signInSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AuthFeatureRow(
                            icon = Icons.Default.Sync,
                            text = if (isHindi) "दो फ़ोन पर रियल-टाइम सिंक और YouTube म्यूज़िक टुगेदर" else "Real-time two-phone sync & YouTube Music Together"
                        )
                        AuthFeatureRow(
                            icon = Icons.Default.CheckCircle,
                            text = if (isHindi) "दैनिक शेड्यूल, स्वास्थ्य, पोषण और सुरक्षित क्लाउड बैकअप" else "Daily routines, wellness tracking & secure cloud backup"
                        )
                        AuthFeatureRow(
                            icon = Icons.Default.Shield,
                            text = if (isHindi) "वन-टैप सुरक्षित Google लॉगिन — पासवर्ड याद रखने की ज़रूरत नहीं" else "One-tap Google Sign-In — no password needed"
                        )
                    }

                    // Error Banner
                    AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_error_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Primary Google Sign-In CTA (immediately clickable — never blocked by silent check)
                    Button(
                        onClick = { startGoogleSignIn() },
                        enabled = !isGoogleLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isGoogleLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isHindi) "Google से जुड़ रहा है..." else "Connecting with Google...",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Login,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isHindi) "Google से जारी रखें" else "Continue with Google",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Fallback button for emulators / previews where Credential Manager stalls or fails
                    AnimatedVisibility(visible = showClassicFallbackBtn && !isGoogleLoading) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = { launchClassicGoogleSignIn() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("google_classic_sign_in_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Login,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isHindi) "Classic Google Sign-In आज़माएँ" else "Try Classic Google Sign-In",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    AnimatedVisibility(visible = isCheckingSession && !isGoogleLoading) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isHindi) "पुराना सेशन चेक हो रहा है... आप सीधे बटन भी दबा सकते हैं।"
                                else "Checking saved session... or tap above to sign in.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (BuildConfig.DEBUG && onEnterPreviewMode != null) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = onEnterPreviewMode,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("preview_skip_login_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = "Skip login for preview",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isHindi) "बिना लॉगिन देखें (Preview Mode)" else "Skip Login (Preview Mode)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_login_method_note")
                    ) {
                        Text(
                            text = if (isHindi) {
                                "नोट: अभी ऐप सुरक्षित Google Sign-In से जुड़ा है। यदि वेब प्रीव्यू में Google खाता नहीं जुड़ा है तो यहाँ लॉगिन रुक सकता है — असली Android फ़ोन पर APK चलाकर अपना वही Gmail चुनें।"
                            } else {
                                "Note: This app uses secure Google Sign-In. Web preview emulators without a signed-in Google account may block sign-in — install the APK on an Android phone and pick your Gmail."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Compact Two-Phone Sync Mode Selector
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isHindi) "दो फ़ोन सिंक मोड" else "Two-Phone Sync Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    val isSameAccount = selectedConnectionMode == "same_account"
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !isSameAccount,
                            onClick = { onConnectionModeChanged("separate") },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Group,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("auth_mode_separate")
                        ) {
                            Text(
                                text = if (isHindi) "अलग खाता" else "Separate",
                                maxLines = 1,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        SegmentedButton(
                            selected = isSameAccount,
                            onClick = { onConnectionModeChanged("same_account") },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Devices,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("auth_mode_same")
                        ) {
                            Text(
                                text = if (isHindi) "एक ही खाता" else "Same Account",
                                maxLines = 1,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(
                        text = if (isSameAccount) strings.optionBDesc else strings.optionADesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    text: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
