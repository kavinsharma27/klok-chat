package com.klokchat.api.core.security

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.klokchat.api.domain.model.StoredKeyMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.keyVaultDataStore by preferencesDataStore(name = "klokchat_key_vault")

@Serializable
private data class EncryptedKeyEntry(
    val keyId: String,
    val label: String,
    val maskedPreview: String,
    val encryptedSecret: String
)

data class DecryptedKey(
    val keyId: String,
    val label: String,
    val secret: String
)

/**
 * Off-main-thread encrypted API key vault built on Jetpack DataStore + Google Tink (AES256-GCM).
 * Provider keys stay exclusively inside this device's Android Keystore.
 */
class ApiKeyVault(
    private val context: Context,
    private val crypto: TinkCryptoManager,
    private val json: Json
) {
    private fun profileKey(profileId: String) = stringPreferencesKey("keys_$profileId")

    suspend fun setKey(profileId: String, label: String, rawSecret: String): StoredKeyMeta =
        withContext(Dispatchers.IO) {
            val cleaned = rawSecret.trim()
            val keyId = UUID.randomUUID().toString()
            val encrypted = crypto.encrypt(cleaned, associatedData = "$profileId:$keyId")
            val entry = EncryptedKeyEntry(
                keyId = keyId,
                label = label.ifBlank { "Primary Key" },
                maskedPreview = TinkCryptoManager.maskApiKey(cleaned),
                encryptedSecret = encrypted
            )
            context.keyVaultDataStore.edit { prefs ->
                prefs[profileKey(profileId)] = json.encodeToString(listOf(entry))
            }
            StoredKeyMeta(entry.keyId, entry.label, entry.maskedPreview)
        }

    suspend fun getKeyMetas(profileId: String): List<StoredKeyMeta> = withContext(Dispatchers.IO) {
        val raw = context.keyVaultDataStore.data.first()[profileKey(profileId)]
        decodeEntries(raw).map { StoredKeyMeta(it.keyId, it.label, it.maskedPreview) }
    }

    suspend fun getPrimaryKey(profileId: String): DecryptedKey? = withContext(Dispatchers.IO) {
        val raw = context.keyVaultDataStore.data.first()[profileKey(profileId)]
        val first = decodeEntries(raw).firstOrNull() ?: return@withContext null
        runCatching {
            val secret = crypto.decrypt(first.encryptedSecret, associatedData = "$profileId:${first.keyId}")
            DecryptedKey(first.keyId, first.label, secret)
        }.getOrNull()
    }

    suspend fun getDecryptedKeys(profileId: String): List<DecryptedKey> =
        listOfNotNull(getPrimaryKey(profileId))

    suspend fun deleteKey(profileId: String, keyId: String) = withContext(Dispatchers.IO) {
        context.keyVaultDataStore.edit { prefs ->
            val updated = decodeEntries(prefs[profileKey(profileId)]).filterNot { it.keyId == keyId }
            prefs[profileKey(profileId)] = json.encodeToString(updated)
        }
    }

    suspend fun clearAllKeys() = withContext(Dispatchers.IO) {
        context.keyVaultDataStore.edit { it.clear() }
    }

    private fun decodeEntries(raw: String?): List<EncryptedKeyEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<EncryptedKeyEntry>>(raw) }.getOrDefault(emptyList())
    }
}
