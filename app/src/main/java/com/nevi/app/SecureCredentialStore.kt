package com.nevi.app

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplate
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException

/**
 * Armazenamento criptografado de credenciais — DataStore Preferences 1.1.1
 * + Tink 1.24.0. O artefato datastore-tink só existe no DataStore 1.3.0,
 * que exige metadata Kotlin 2.2.0 e é incompatível com o Kotlin 2.0.0
 * do projeto (CI run #86); por isso o serializer AEAD abaixo é próprio,
 * com a mesma construção (AES-256-GCM, associatedData por arquivo).
 *
 * - Chave mestra: AES no Android Keystore, gerida pelo AndroidKeysetManager
 *   (alias "nevi_master_key"). Só a chave mestra fica no Keystore.
 * - Keyset Tink: cifrado num SharedPreferences ("nevi_keyset_prefs").
 * - Dados: AES-256-GCM via NeviAeadSerializer, arquivo novo "nevi_secure"
 *   (nevi_secure.preferences_pb), com associatedData único por arquivo.
 * - Nenhuma chave de API em texto puro, em disco ou em log.
 * - Corrupção: handler próprio que relança — falha de descriptografia vira
 *   CorruptionException e NUNCA apaga a chave silenciosamente.
 * - Backup: o arquivo do DataStore e o keyset NÃO podem ir para backup
 *   (a chave mestra do Keystore não migra) — ver backup_rules.xml.
 */
enum class SecureStoreStatus {
    READY,
    /** Keystore indisponível / transitório — não apagar nada, tentar depois. */
    UNAVAILABLE,
    /** Descriptografia falhou — segredos podem estar perdidos, pedir a chave de novo. */
    CORRUPT
}

class SecureStoreException(
    message: String,
    cause: Throwable? = null,
    val corrupt: Boolean = false
) : Exception(message, cause)

/** Contrato de armazenamento de chaves — permite fake em testes unitários. */
interface ApiKeyStore {
    suspend fun get(provider: ProviderId): String?
    suspend fun put(provider: ProviderId, key: String)
    suspend fun delete(provider: ProviderId)
    suspend fun has(provider: ProviderId): Boolean

    /** Todas as chaves numa leitura só do cofre (P15). */
    suspend fun getAll(): Map<ProviderId, String> =
        ProviderId.values().mapNotNull { p -> get(p)?.let { p to it } }.toMap()
}

class SecureCredentialStore(context: Context) : ApiKeyStore {

    private val appContext = context.applicationContext

    private val aead: Aead by lazy {
        try {
            AeadConfig.register()
            AndroidKeysetManager.Builder()
                .withSharedPref(appContext, KEYSET_NAME, KEYSET_PREFS_NAME)
                .withKeyTemplate(KeyTemplate.createFrom(PredefinedAeadParameters.AES256_GCM))
                .withMasterKeyUri(MASTER_KEY_URI)
                .build()
                .keysetHandle
                .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        } catch (e: Exception) {
            // Nunca vazar detalhes da chave; a causa fica só na exceção interna.
            throw SecureStoreException("Secure store unavailable", e)
        }
    }

    private val storeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val dataStore: DataStore<Preferences> by lazy {
        val serializer = NeviAeadSerializer(
            aead = aead,
            associatedData = DATASTORE_FILE_NAME.encodeToByteArray()
        )
        DataStoreFactory.create(
            serializer = serializer,
            // corruptionHandler omitido: o padrão do DataStore relança
            // CorruptionException (nunca apaga nem retorna vazio).
            produceFile = { appContext.preferencesDataStoreFile(DATASTORE_FILE_NAME) },
            scope = storeScope
        )
    }

    /** Encerra o escopo do DataStore (antes de resetar o cofre). */
    fun close() {
        storeScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    }

    private fun keyFor(provider: ProviderId) =
        stringPreferencesKey(ProviderId.storageKey(provider))

    override suspend fun get(provider: ProviderId): String? {
        return try {
            dataStore.data.map { it[keyFor(provider)] }.first()
        } catch (e: CorruptionException) {
            throw SecureStoreException("Secure store corrupt", e, corrupt = true)
        } catch (e: IOException) {
            throw SecureStoreException("Secure store unavailable", e)
        }
    }

    override suspend fun put(provider: ProviderId, key: String) {
        try {
            dataStore.edit { prefs -> prefs[keyFor(provider)] = key }
        } catch (e: CorruptionException) {
            throw SecureStoreException("Secure store corrupt", e, corrupt = true)
        } catch (e: IOException) {
            throw SecureStoreException("Secure store unavailable", e)
        }
    }

    override suspend fun delete(provider: ProviderId) {
        try {
            dataStore.edit { prefs -> prefs.remove(keyFor(provider)) }
        } catch (e: CorruptionException) {
            throw SecureStoreException("Secure store corrupt", e, corrupt = true)
        } catch (e: IOException) {
            throw SecureStoreException("Secure store unavailable", e)
        }
    }

    override suspend fun has(provider: ProviderId): Boolean = get(provider)?.isNotBlank() == true

    override suspend fun getAll(): Map<ProviderId, String> {
        return try {
            val prefs = dataStore.data.first()
            ProviderId.values().mapNotNull { provider ->
                prefs[keyFor(provider)]?.trim()?.takeIf { it.isNotBlank() }
                    ?.let { provider to it }
            }.toMap()
        } catch (e: CorruptionException) {
            throw SecureStoreException("Secure store corrupt", e, corrupt = true)
        } catch (e: IOException) {
            throw SecureStoreException("Secure store unavailable", e)
        }
    }

    /** Sonda o estado sem apagar nada. */
    suspend fun status(): SecureStoreStatus {
        return try {
            // Força a criação do Aead/DataStore e uma leitura.
            dataStore.data.first()
            SecureStoreStatus.READY
        } catch (e: CorruptionException) {
            SecureStoreStatus.CORRUPT
        } catch (e: SecureStoreException) {
            if (e.cause is CorruptionException) SecureStoreStatus.CORRUPT
            else SecureStoreStatus.UNAVAILABLE
        } catch (e: Exception) {
            SecureStoreStatus.UNAVAILABLE
        }
    }

    companion object {
        /**
         * Recuperação de cofre corrompido (P5): apaga SOMENTE o cofre
         * (arquivo do DataStore, keyset e chave mestra do Keystore),
         * nunca conversas/banco. Só deve ser chamado após confirmação
         * explícita do usuário — as chaves guardadas se perdem e
         * precisam ser digitadas de novo.
         */
        fun resetVaultFiles(context: Context) {
            val app = context.applicationContext
            try {
                app.preferencesDataStoreFile(DATASTORE_FILE_NAME).delete()
            } catch (_: Exception) { }
            try {
                app.getSharedPreferences(KEYSET_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().clear().commit()
            } catch (_: Exception) { }
            try {
                val ks = java.security.KeyStore.getInstance("AndroidKeyStore")
                ks.load(null)
                ks.deleteEntry("nevi_master_key")
            } catch (_: Exception) { }
        }

        const val KEYSET_NAME = "nevi_keyset"
        const val KEYSET_PREFS_NAME = "nevi_keyset_prefs"
        const val MASTER_KEY_URI = "android-keystore://nevi_master_key"
        const val DATASTORE_FILE_NAME = "nevi_secure"
    }
}

/**
 * Serializer AEAD próprio: codifica as Preferences (somente valores
 * String — é tudo que o cofre guarda, uma chave por provedor) num
 * formato binário versionado e determinístico, cifra os bytes com
 * o Aead do Tink (AES-256-GCM, chave mestra no Android Keystore)
 * usando associatedData único por arquivo, e decifra na leitura.
 * Falha de descriptografia ou de parsing vira CorruptionException.
 * Arquivo vazio (primeira criação) retorna o valor padrão.
 * O arquivo é novo nesta estabilização, sem formato anterior em
 * produção para migrar.
 */
class NeviAeadSerializer(
    private val aead: Aead,
    private val associatedData: ByteArray
) : Serializer<Preferences> {

    override val defaultValue: Preferences = emptyPreferences()

    override suspend fun readFrom(input: InputStream): Preferences {
        val ciphertext = input.readBytes()
        if (ciphertext.isEmpty()) return defaultValue
        val plaintext = try {
            aead.decrypt(ciphertext, associatedData)
        } catch (e: GeneralSecurityException) {
            throw CorruptionException("Secure store decryption failed", e)
        }
        return try {
            val data = DataInputStream(ByteArrayInputStream(plaintext))
            val version = data.readInt()
            if (version != FORMAT_VERSION) {
                throw CorruptionException("Secure store format version unsupported")
            }
            val count = data.readInt()
            if (count < 0 || count > MAX_ENTRIES) {
                throw CorruptionException("Secure store entry count invalid")
            }
            val prefs = mutablePreferencesOf()
            repeat(count) {
                val name = data.readUTF()
                val value = data.readUTF()
                prefs[stringPreferencesKey(name)] = value
            }
            if (data.available() != 0) {
                throw CorruptionException("Secure store trailing data")
            }
            prefs.toPreferences()
        } catch (e: CorruptionException) {
            throw e
        } catch (e: IOException) {
            throw CorruptionException("Secure store data corrupt", e)
        }
    }

    override suspend fun writeTo(t: Preferences, output: OutputStream) {
        val entries = t.asMap().entries.sortedBy { it.key.name }
        val buffer = ByteArrayOutputStream()
        val data = DataOutputStream(buffer)
        data.writeInt(FORMAT_VERSION)
        data.writeInt(entries.size)
        for ((key, value) in entries) {
            if (value !is String) {
                throw IOException("Secure store only supports String values")
            }
            data.writeUTF(key.name)
            data.writeUTF(value)
        }
        data.flush()
        val ciphertext = try {
            aead.encrypt(buffer.toByteArray(), associatedData)
        } catch (e: GeneralSecurityException) {
            throw IOException("Secure store encryption failed", e)
        }
        output.write(ciphertext)
    }

    companion object {
        private const val FORMAT_VERSION = 1
        private const val MAX_ENTRIES = 1000
    }
}
