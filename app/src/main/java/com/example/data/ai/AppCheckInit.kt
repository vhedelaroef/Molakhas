package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val HARNESS_PREFS_NAME = "mulakhis_appcheck_meta"
private const val HARNESS_TOKEN_FLAG = "has_harness_debug_token"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var activeProviderMode: String = "غير مهيّأ"

data class AppCheckDiagnostics(
    val isFirebaseInitialized: Boolean,
    val projectId: String,
    val appId: String,
    val packageName: String,
    val hasRecaptchaKey: Boolean,
    val providerMode: String,
    val hasPersistedHarnessToken: Boolean
)

fun hasFirebaseConfigResources(context: Context): Boolean {
    return runCatching {
        FirebaseOptions.fromResource(context.applicationContext) != null
    }.getOrDefault(false)
}

fun isFirebaseInitialized(context: Context): Boolean {
    val appCtx = context.applicationContext
    if (FirebaseApp.getApps(appCtx).isNotEmpty()) return true
    if (!hasFirebaseConfigResources(appCtx)) return false
    return runCatching {
        FirebaseApp.initializeApp(appCtx) != null
    }.getOrDefault(false)
}

fun getAppCheckDiagnostics(context: Context): AppCheckDiagnostics {
    val appCtx = context.applicationContext
    val initialized = isFirebaseInitialized(appCtx)
    val options = runCatching {
        if (initialized) FirebaseApp.getInstance().options else FirebaseOptions.fromResource(appCtx)
    }.getOrNull()
    val resId = appCtx.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", appCtx.packageName)
    val hasRecaptchaKey = resId != 0 && runCatching { appCtx.getString(resId).isNotBlank() }.getOrDefault(false)
    val harnessMeta = appCtx.getSharedPreferences(HARNESS_PREFS_NAME, Context.MODE_PRIVATE)
    val hasHarness = harnessMeta.getBoolean(HARNESS_TOKEN_FLAG, false)

    return AppCheckDiagnostics(
        isFirebaseInitialized = initialized,
        projectId = options?.projectId.orEmpty().ifBlank { "غير متاح" },
        appId = options?.applicationId.orEmpty().ifBlank { "غير متاح" },
        packageName = appCtx.packageName,
        hasRecaptchaKey = hasRecaptchaKey,
        providerMode = activeProviderMode,
        hasPersistedHarnessToken = hasHarness
    )
}

suspend fun probeAppCheckToken(forceRefresh: Boolean = false, timeoutMs: Long = 12_000L): Result<String> {
    return try {
        val token = withTimeout(timeoutMs) {
            suspendCancellableCoroutine<String> { cont ->
                val appCheck = FirebaseAppCheck.getInstance()
                appCheck.getAppCheckToken(forceRefresh)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) {
                            cont.resume(result.token)
                        }
                    }
                    .addOnFailureListener { error ->
                        if (cont.isActive) {
                            cont.resumeWith(Result.failure(error))
                        }
                    }
            }
        }
        Result.success(token)
    } catch (e: TimeoutCancellationException) {
        Result.failure(Exception("انتهت مهلة الحصول على رمز App Check (${timeoutMs / 1000} ث).", e))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            val initialized = FirebaseApp.initializeApp(appCtx)
            if (initialized == null) {
                activeProviderMode = "غير مهيّأ (google-services.json مفقود)"
                Log.e(
                    TAG,
                    "FirebaseApp.initializeApp returned null. app/google-services.json was likely missing when this APK was built."
                )
                return
            }
        }

        val harnessMeta = appCtx.getSharedPreferences(HARNESS_PREFS_NAME, Context.MODE_PRIVATE)
        val debugToken = if (BuildConfig.DEBUG) intent?.getStringExtra(DEBUG_TOKEN_EXTRA) else null

        if (BuildConfig.DEBUG && !debugToken.isNullOrEmpty()) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = appCtx.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            // Synchronous commit() avoids race conditions with DebugAppCheckProviderFactory.
            prefs.edit()
                .putString(DEBUG_SECRET_KEY, debugToken)
                .commit()
            harnessMeta.edit()
                .putBoolean(HARNESS_TOKEN_FLAG, true)
                .commit()
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            activeProviderMode = "Debug Token (بيئة الاختبار)"
            Log.d(TAG, "DebugAppCheckProviderFactory installed with harness token.")
            return
        }

        if (BuildConfig.DEBUG && harnessMeta.getBoolean(HARNESS_TOKEN_FLAG, false)) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            activeProviderMode = "Debug Token (محفوظ)"
            Log.d(TAG, "DebugAppCheckProviderFactory installed using persisted harness token.")
            return
        }

        // Standalone real-device installs (both release and GitHub-built debug APKs) use reCAPTCHA Enterprise.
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
                activeProviderMode = "reCAPTCHA Enterprise"
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                return
            } else {
                Log.e(TAG, "recaptcha_site_key resource string is blank.")
            }
        } else {
            Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        }

        if (BuildConfig.DEBUG) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            activeProviderMode = "Debug Fallback (بدون مفتاح reCAPTCHA)"
            Log.w(TAG, "Fell back to DebugAppCheckProviderFactory (no recaptcha_site_key found).")
        } else {
            activeProviderMode = "غير مهيّأ (مفتاح reCAPTCHA مفقود)"
        }
    } catch (e: Exception) {
        activeProviderMode = "خطأ تهيئة: ${e.localizedMessage.orEmpty()}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
