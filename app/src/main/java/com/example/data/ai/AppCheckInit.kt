package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"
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
    val hasPersistedHarnessToken: Boolean,
    val debugSecret: String? = null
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

    return AppCheckDiagnostics(
        isFirebaseInitialized = initialized,
        projectId = options?.projectId.orEmpty().ifBlank { "غير متاح" },
        appId = options?.applicationId.orEmpty().ifBlank { "غير متاح" },
        packageName = appCtx.packageName,
        hasRecaptchaKey = hasRecaptchaKey,
        providerMode = activeProviderMode,
        hasPersistedHarnessToken = hasPlatformHarnessToken(appCtx),
        debugSecret = readPlatformDebugSecret(appCtx)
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

        activeProviderMode = installPlatformAppCheckProvider(appCtx, intent)
    } catch (e: Exception) {
        activeProviderMode = "خطأ تهيئة: ${e.localizedMessage.orEmpty()}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

fun trySwitchAppCheckFallbackProvider(context: Context): Boolean {
    return runCatching {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) return false
        val newMode = trySwitchReleaseAppCheckFallback(appCtx) ?: return false
        activeProviderMode = newMode
        true
    }.getOrDefault(false)
}
