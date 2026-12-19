package com.example.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores opaque Flask session tokens encrypted at rest via Android Keystore (AES-256-GCM).
 * Passwords and admin credentials are NEVER stored on device.
 */
class SecureTokenStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveToken(token: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        prefs.edit().putString(KEY_TOKEN, encoded).apply()
    }

    fun getToken(): String? {
        val raw = prefs.getString(KEY_TOKEN, null) ?: return null
        return runCatching {
            val parts = raw.split(":")
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrElse {
            clearToken()
            null
        }
    }

    fun clearToken() {
        prefs.edit().remove(KEY_TOKEN).apply()
    }

    fun saveServerBaseUrl(url: String) {
        prefs.edit().putString(KEY_BASE_URL, url.trim().trimEnd('/')).apply()
    }

    fun getServerBaseUrl(): String =
        prefs.getString(KEY_BASE_URL, "")?.trim()?.trimEnd('/').orEmpty()

    fun saveLastCatalogSyncMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC_MS, timestampMs).apply()
    }

    fun getLastCatalogSyncMs(): Long = prefs.getLong(KEY_LAST_SYNC_MS, 0L)

    fun isValidServerUrl(raw: String): Boolean {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return true // Empty explicitly selects Demo Preview mode
        val lower = trimmed.lowercase()
        val isHttps = lower.startsWith("https://")
        val isLoopbackHttp = lower.startsWith("http://10.0.2.2") ||
            lower.startsWith("http://localhost") ||
            lower.startsWith("http://127.0.0.1")
        return (isHttps || isLoopbackHttp) && !trimmed.contains(" ")
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "skillgrah_secure_state"
        private const val KEY_TOKEN = "encrypted_session_token"
        private const val KEY_BASE_URL = "flask_base_url"
        private const val KEY_LAST_SYNC_MS = "last_catalog_sync_ms"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "skillgrah_session_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
