package com.klokchat.api.core.security

import android.content.Context
import android.util.Base64
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Hardware-backed AES256-GCM encryption via Google Tink + Android Keystore.
 * Replaces deprecated EncryptedSharedPreferences.
 */
class TinkCryptoManager(private val appContext: Context) {

    @Volatile
    private var cachedAead: Aead? = null

    private fun getOrCreateAead(): Aead {
        cachedAead?.let { return it }
        synchronized(this) {
            cachedAead?.let { return it }
            AeadConfig.register()
            val keysetHandle = AndroidKeysetManager.Builder()
                .withSharedPref(appContext, KEYSET_NAME, PREF_FILE_NAME)
                .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
                .withMasterKeyUri(MASTER_KEY_URI)
                .build()
                .keysetHandle
            return keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java).also {
                cachedAead = it
            }
        }
    }

    suspend fun encrypt(plainText: String, associatedData: String): String = withContext(Dispatchers.IO) {
        val ciphertext = getOrCreateAead().encrypt(
            plainText.toByteArray(Charsets.UTF_8),
            associatedData.toByteArray(Charsets.UTF_8)
        )
        Base64.encodeToString(ciphertext, Base64.NO_WRAP)
    }

    suspend fun decrypt(encodedCiphertext: String, associatedData: String): String = withContext(Dispatchers.IO) {
        val ciphertext = Base64.decode(encodedCiphertext, Base64.NO_WRAP)
        val plaintext = getOrCreateAead().decrypt(
            ciphertext,
            associatedData.toByteArray(Charsets.UTF_8)
        )
        String(plaintext, Charsets.UTF_8)
    }

    companion object {
        private const val KEYSET_NAME = "klokchat_master_aead_keyset"
        private const val PREF_FILE_NAME = "klokchat_tink_keyset_prefs"
        private const val MASTER_KEY_URI = "android-keystore://klokchat_tink_master_key"

        private val KEY_TEMPLATE: String = "AES256_GCM"

        fun maskApiKey(rawKey: String): String {
            val trimmed = rawKey.trim()
            if (trimmed.length <= 8) return "••••••••"
            return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
        }
    }
}
