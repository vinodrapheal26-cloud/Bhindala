package com.example.data.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG_APPCHECK = "BhindlaAppCheck"

/**
 * Configures Firebase App Check before any Firebase AI Logic / Firestore calls.
 * - Debug builds use DebugAppCheckProviderFactory (supporting FIREBASE_APPCHECK_DEBUG_TOKEN intent extra).
 * - Release builds use RecaptchaAppCheckProviderFactory with the provisioned recaptcha_site_key string resource.
 */
fun configureAppCheck(context: Context, intent: Intent? = null) {
    val appCtx = context.applicationContext
    val app = if (FirebaseApp.getApps(appCtx).isEmpty()) {
        FirebaseApp.initializeApp(appCtx)
    } else {
        FirebaseApp.getInstance()
    }
    if (app == null) {
        Log.w(TAG_APPCHECK, "FirebaseApp unavailable; skipping App Check setup")
        return
    }

    if (BuildConfig.DEBUG) {
        val debugToken = intent?.getStringExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")
        if (!debugToken.isNullOrBlank()) {
            // Synchronous commit() ensures DebugAppCheckProviderFactory reads the injected token immediately.
            appCtx.getSharedPreferences(
                "com.google.firebase.appcheck.debug.store.${app.persistenceKey}",
                Context.MODE_PRIVATE
            )
                .edit()
                .putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", debugToken)
                .commit()
        }
        Firebase.appCheck.installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
    } else {
        val siteKeyResId = appCtx.resources.getIdentifier(
            "recaptcha_site_key",
            "string",
            appCtx.packageName
        )
        val siteKey = if (siteKeyResId != 0) appCtx.getString(siteKeyResId).trim() else ""
        if (siteKey.isNotEmpty()) {
            Firebase.appCheck.installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
        } else {
            Log.w(TAG_APPCHECK, "recaptcha_site_key resource missing; App Check reCAPTCHA skipped")
        }
    }
}
