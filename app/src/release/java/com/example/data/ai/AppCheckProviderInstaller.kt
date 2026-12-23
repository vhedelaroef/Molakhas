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

private enum class ReleaseProviderChoice {
    RECAPTCHA,
    PLAY_INTEGRITY
}

@Volatile
private var activeChoice: ReleaseProviderChoice? = null

@Volatile
private var triedFallbackInSession: Boolean = false

/**
 * Release-only App Check installer (zero references to DebugAppCheckProviderFactory).
 *
 * - Defaults to RecaptchaAppCheckProviderFactory using the provisioned `recaptcha_site_key` resource
 *   (works on sideloaded APKs without Google Play Console linkage or manual API keys).
 * - Uses PlayIntegrityAppCheckProviderFactory when built with `USE_PLAY_INTEGRITY_APP_CHECK=true`.
 * - Automatically supports one-shot runtime fallback between reCAPTCHA Enterprise <-> Play Integrity
 *   if the initial release provider fails attestation/integrity verification on a device.
 */
internal fun installPlatformAppCheckProvider(context: Context, intent: Intent?): String {
    val appCtx = context.applicationContext
    triedFallbackInSession = false

    if (BuildConfig.USE_PLAY_INTEGRITY_APP_CHECK) {
        return installPlayIntegrityProvider()
    }

    val recaptchaMode = installRecaptchaProvider(appCtx)
    if (recaptchaMode != null) {
        return recaptchaMode
    }

    Log.w(TAG, "recaptcha_site_key missing/blank; falling back to PlayIntegrityAppCheckProviderFactory.")
    return installPlayIntegrityProvider()
}

internal fun trySwitchReleaseAppCheckFallback(context: Context): String? {
    if (triedFallbackInSession) return null
    val appCtx = context.applicationContext
    val current = activeChoice ?: return null
    triedFallbackInSession = true

    return when (current) {
        ReleaseProviderChoice.RECAPTCHA -> {
            // Distributed APKs without USE_PLAY_INTEGRITY_APP_CHECK=true rely on reCAPTCHA Enterprise;
            // do not replace it mid-session with Play Integrity (which requires Play Store distribution).
            null
        }
        ReleaseProviderChoice.PLAY_INTEGRITY -> {
            val switched = installRecaptchaProvider(appCtx)
            if (switched != null) {
                Log.w(TAG, "Switching release App Check provider from Play Integrity to reCAPTCHA Enterprise...")
                switched
            } else {
                null
            }
        }
    }
}

private fun installPlayIntegrityProvider(): String {
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        PlayIntegrityAppCheckProviderFactory.getInstance()
    )
    activeChoice = ReleaseProviderChoice.PLAY_INTEGRITY
    Log.d(TAG, "PlayIntegrityAppCheckProviderFactory installed for release build.")
    return "Play Integrity (إنتاج)"
}

private fun installRecaptchaProvider(appCtx: Context): String? {
    val resId = appCtx.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        appCtx.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return null
    }
    val siteKey = appCtx.getString(resId)
    if (siteKey.isBlank()) {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
        return null
    }
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    activeChoice = ReleaseProviderChoice.RECAPTCHA
    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for release build.")
    return "reCAPTCHA Enterprise (إنتاج)"
}

internal fun readPlatformDebugSecret(context: Context): String? = null

internal fun hasPlatformHarnessToken(context: Context): Boolean = false
