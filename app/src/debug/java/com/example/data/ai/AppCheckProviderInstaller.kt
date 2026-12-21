package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val HARNESS_PREFS_NAME = "mulakhis_appcheck_meta"
private const val HARNESS_TOKEN_FLAG = "has_harness_debug_token"

/**
 * Debug-only App Check installer (physically excluded from release APKs via `src/debug` + `debugImplementation`).
 *
 * - Inside Google AI Studio: consumes `FIREBASE_APPCHECK_DEBUG_TOKEN` from launch Intent extra and persists it
 *   synchronously with `.commit()` so DebugAppCheckProviderFactory uses the pre-registered harness token.
 * - On GitHub Actions / local debug APKs installed on a real phone: always installs DebugAppCheckProviderFactory
 *   instead of falling through to reCAPTCHA Enterprise (which rejects sideloaded debug APKs with HTTP 403).
 *   The SDK generates a per-device UUID secret stored in SharedPreferences and prints it to Logcat so the
 *   developer can register it once in Firebase Console -> App Check -> Manage debug tokens.
 */
internal fun installPlatformAppCheckProvider(context: Context, intent: Intent?): String {
    val appCtx = context.applicationContext
    val persistenceKey = FirebaseApp.getInstance().persistenceKey
    val debugPrefs = appCtx.getSharedPreferences(
        "$DEBUG_STORE_PREFIX$persistenceKey",
        Context.MODE_PRIVATE
    )
    val harnessMeta = appCtx.getSharedPreferences(HARNESS_PREFS_NAME, Context.MODE_PRIVATE)
    val intentToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

    if (!intentToken.isNullOrEmpty()) {
        // CRITICAL: MUST use synchronous .commit() before installing DebugAppCheckProviderFactory.
        debugPrefs.edit()
            .putString(DEBUG_SECRET_KEY, intentToken)
            .commit()
        harnessMeta.edit()
            .putBoolean(HARNESS_TOKEN_FLAG, true)
            .commit()
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
        Log.d(TAG, "DebugAppCheckProviderFactory installed with AI Studio harness token.")
        return "Debug Provider (AI Studio)"
    }

    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        DebugAppCheckProviderFactory.getInstance()
    )
    val hasHarness = harnessMeta.getBoolean(HARNESS_TOKEN_FLAG, false)
    val existingSecret = debugPrefs.getString(DEBUG_SECRET_KEY, null)
    if (!existingSecret.isNullOrBlank()) {
        Log.d(
            TAG,
            "DebugAppCheckProviderFactory installed (existing debug secret found; see Firebase Console allowlist)."
        )
    } else {
        Log.w(
            TAG,
            "DebugAppCheckProviderFactory installed without Intent token. " +
                "First App Check request will generate a local debug secret in SharedPreferences & Logcat."
        )
    }
    return if (hasHarness) "Debug Provider (محفوظ)" else "Debug Provider (اختبار محلي/APK)"
}

/**
 * Returns the local App Check debug secret generated/persisted on this debug install, or null if not yet created.
 * Never compiled into release builds.
 */
internal fun readPlatformDebugSecret(context: Context): String? {
    return runCatching {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) return null
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val debugPrefs = appCtx.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        debugPrefs.getString(DEBUG_SECRET_KEY, null)?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

internal fun hasPlatformHarnessToken(context: Context): Boolean {
    return runCatching {
        context.applicationContext
            .getSharedPreferences(HARNESS_PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(HARNESS_TOKEN_FLAG, false)
    }.getOrDefault(false)
}

internal fun trySwitchReleaseAppCheckFallback(context: Context): String? = null

