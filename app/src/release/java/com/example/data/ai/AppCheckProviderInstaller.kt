package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

/**
 * Release-only App Check installer (zero references to DebugAppCheckProviderFactory).
 *
 * - Set env var USE_PLAY_INTEGRITY_APP_CHECK=true when building for Google Play distribution to use Play Integrity.
 * - Defaults to reCAPTCHA Enterprise for direct/sideloaded signed release APKs when `recaptcha_site_key` is present.
 */
internal fun installPlatformAppCheckProvider(context: Context, intent: Intent?): String {
    val appCtx = context.applicationContext
    if (BuildConfig.USE_PLAY_INTEGRITY_APP_CHECK) {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
        Log.d(TAG, "PlayIntegrityAppCheckProviderFactory installed for release build.")
        return "Play Integrity (إنتاج)"
    }

    val resId = appCtx.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        appCtx.packageName
    )
    if (resId != 0) {
        val siteKey = appCtx.getString(resId)
        if (siteKey.isNotBlank()) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for release build.")
            return "reCAPTCHA Enterprise (إنتاج)"
        }
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
    } else {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
    }
    return "غير مهيّأ (مفتاح reCAPTCHA مفقود)"
}

internal fun readPlatformDebugSecret(context: Context): String? = null

internal fun hasPlatformHarnessToken(context: Context): Boolean = false
