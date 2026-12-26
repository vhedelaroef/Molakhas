package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.auth.FirebaseUser

data class SavedAuthProfile(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val lastSignInAtMillis: Long = 0L,
    val explicitlySignedOut: Boolean = false
) {
    val hasRestorableSession: Boolean
        get() = !explicitlySignedOut && uid.isNotBlank()
}

/**
 * Durable local login session marker backed by SharedPreferences (asynchronous `.apply()` writes).
 * Stores non-secret user display metadata and explicit sign-out intent so returning users
 * stay seamlessly signed in across app launches, restarts, and updates without re-logging in.
 */
class AuthSessionStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): SavedAuthProfile = SavedAuthProfile(
        uid = prefs.getString(KEY_UID, "").orEmpty(),
        email = prefs.getString(KEY_EMAIL, "").orEmpty(),
        displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty(),
        photoUrl = prefs.getString(KEY_PHOTO_URL, "").orEmpty(),
        lastSignInAtMillis = prefs.getLong(KEY_LAST_SIGN_IN_AT, 0L),
        explicitlySignedOut = prefs.getBoolean(KEY_EXPLICIT_SIGN_OUT, false)
    )

    fun hasRestorableSession(): Boolean = load().hasRestorableSession

    fun wasExplicitlySignedOut(): Boolean = prefs.getBoolean(KEY_EXPLICIT_SIGN_OUT, false)

    fun saveSignedInUser(user: FirebaseUser) {
        val prevUid = prefs.getString(KEY_UID, "").orEmpty()
        val prevExplicit = prefs.getBoolean(KEY_EXPLICIT_SIGN_OUT, false)
        if (prevUid == user.uid && !prevExplicit) {
            // Update metadata silently if changed without forcing blocking I/O
            val newEmail = user.email?.trim().orEmpty()
            val newName = user.displayName?.trim().orEmpty()
            if (newEmail == prefs.getString(KEY_EMAIL, "").orEmpty() &&
                newName == prefs.getString(KEY_DISPLAY_NAME, "").orEmpty()
            ) {
                return
            }
        }
        prefs.edit()
            .putString(KEY_UID, user.uid)
            .putString(KEY_EMAIL, user.email?.trim().orEmpty())
            .putString(KEY_DISPLAY_NAME, user.displayName?.trim().orEmpty())
            .putString(KEY_PHOTO_URL, user.photoUrl?.toString().orEmpty())
            .putLong(KEY_LAST_SIGN_IN_AT, System.currentTimeMillis())
            .putBoolean(KEY_EXPLICIT_SIGN_OUT, false)
            .apply()
    }

    fun markExplicitSignOut() {
        prefs.edit()
            .remove(KEY_UID)
            .remove(KEY_EMAIL)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_PHOTO_URL)
            .remove(KEY_LAST_SIGN_IN_AT)
            .putBoolean(KEY_EXPLICIT_SIGN_OUT, true)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "mulakhis_auth_session"
        private const val KEY_UID = "uid"
        private const val KEY_EMAIL = "email"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_PHOTO_URL = "photo_url"
        private const val KEY_LAST_SIGN_IN_AT = "last_sign_in_at"
        private const val KEY_EXPLICIT_SIGN_OUT = "explicitly_signed_out"
    }
}
