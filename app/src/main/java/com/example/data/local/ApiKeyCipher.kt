package com.example.data.local

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface ApiKeyCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(ciphertext: String): String
    fun isEncryptedPayload(value: String): Boolean = value.startsWith(CIPHER_PREFIX)

    companion object {
        const val CIPHER_PREFIX = "enc_v1:"
    }
}

/**
 * Encrypts and decrypts user API keys with AES-256-GCM backed by AndroidKeyStore.
 * Never logs key material or includes plaintext/ciphertext in thrown error messages.
 */
class AndroidKeystoreApiKeyCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : ApiKeyCipher {

    override fun encrypt(plaintext: String): String {
        val clean = plaintext.trim()
        if (clean.isEmpty()) return ""
        val key = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        if (isRobolectricRuntime()) {
            val iv = ByteArray(GCM_IV_BYTES).also { SecureRandom().nextBytes(it) }
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
            return encodePayload(iv, encrypted)
        } else {
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            require(iv != null && iv.size == GCM_IV_BYTES) { "Invalid GCM IV length." }
            val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
            return encodePayload(iv, encrypted)
        }
    }

    override fun decrypt(ciphertext: String): String {
        if (ciphertext.isBlank()) return ""
        require(isEncryptedPayload(ciphertext)) { "Unsupported cipher payload format." }
        val packed = Base64.decode(ciphertext.removePrefix(ApiKeyCipher.CIPHER_PREFIX), Base64.NO_WRAP)
        require(packed.size > GCM_IV_BYTES) { "Corrupted cipher payload." }
        val iv = packed.copyOfRange(0, GCM_IV_BYTES)
        val encrypted = packed.copyOfRange(GCM_IV_BYTES, packed.size)
        val key = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val decrypted = cipher.doFinal(encrypted)
        return String(decrypted, Charsets.UTF_8)
    }

    private fun encodePayload(iv: ByteArray, encrypted: ByteArray): String {
        val combined = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
        return ApiKeyCipher.CIPHER_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        if (isRobolectricRuntime()) {
            return RobolectricEphemeralKeyHolder.getOrCreate(keyAlias)
        }
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun isRobolectricRuntime(): Boolean =
        "robolectric".equals(Build.FINGERPRINT, ignoreCase = true)

    private object RobolectricEphemeralKeyHolder {
        private val keys = HashMap<String, SecretKey>()

        @Synchronized
        fun getOrCreate(alias: String): SecretKey {
            return keys.getOrPut(alias) {
                val gen = KeyGenerator.getInstance("AES")
                gen.init(256, SecureRandom())
                gen.generateKey()
            }
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "mulakhis_api_key_aes_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
    }
}
