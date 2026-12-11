package com.nevi.app

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReThrowCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesFileSerializer
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.preferencesDataStoreFile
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
 * - Corrupção: ReThrowCorruptionHandler — falha de descriptografia vira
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

class SecureStoreException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Contrato de armazenamento de chaves — permite fake em testes unitários. */
interface ApiKeyStore {
    suspend fun get(provider: ProviderId): String?
    suspend fun put(provider: ProviderId, key: String)
    suspend fun delete(provider: ProviderId)
    suspend fun has(provider: ProviderId): Boolean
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

    private val dataStore: DataStore<Preferences> by lazy {
        val serializer = NeviAeadSerializer(
            aead = aead,
            wrappedSerializer = PreferencesFileSerializer,
            associatedData = DATASTORE_FILE_NAME.encodeToByteArray()
        )
        DataStoreFactory.create(
            serializer = serializer,
            corruptionHandler = ReThrowCorruptionHandler(),
            produceFile = { appContext.preferencesDataStoreFile(DATASTORE_FILE_NAME) },
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        )
    }

    private fun keyFor(provider: ProviderId) =
        stringPreferencesKey(ProviderId.storageKey(provider))

    override suspend fun get(provider: ProviderId): String? {
        return try {
            dataStore.data.map { it[keyFor(provider)] }.first()
        } catch (e: CorruptionException) {
            throw SecureStoreException("Secure store corrupt", e)
        } catch (e: IOException) {
            throw SecureStoreException("Secure store unavailable", e)
        }
    }

    override suspend fun put(provider: ProviderId, key: String) {
        try {
            dataStore.edit { prefs -> prefs[keyFor(provider)] = key }
        } catch (e: CorruptionException) {
            throw SecureStoreException("Secure store corrupt", e)
        } catch (e: IOException) {
            throw SecureStoreException("Secure store unavailable", e)
        }
    }

    override suspend fun delete(provider: ProviderId) {
        try {
            dataStore.edit { prefs -> prefs.remove(keyFor(provider)) }
        } catch (e: CorruptionException) {
            throw SecureStoreException("Secure store corrupt", e)
        } catch (e: IOException) {
            throw SecureStoreException("Secure store unavailable", e)
        }
    }

    override suspend fun has(provider: ProviderId): Boolean = get(provider)?.isNotBlank() == true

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
        const val KEYSET_NAME = "nevi_keyset"
        const val KEYSET_PREFS_NAME = "nevi_keyset_prefs"
        const val MASTER_KEY_URI = "android-keystore://nevi_master_key"
        const val DATASTORE_FILE_NAME = "nevi_secure"
    }
}

/**
 * Serializer AEAD próprio (equivalente ao AeadSerializer do
 * datastore-tink 1.3.0, incompatível com Kotlin 2.0.0): serializa as
 * Preferences com o serializer oficial, cifra os bytes com o Aead do
 * Tink (AES-256-GCM, chave mestra no Android Keystore) usando
 * associatedData único por arquivo, e decifra na leitura.
 * Falha de descriptografia vira CorruptionException — nunca retorna
 * vazio silenciosamente nem apaga segredos. Arquivo vazio (primeira
 * criação) retorna o valor padrão.
 */
class NeviAeadSerializer(
    private val aead: Aead,
    private val wrappedSerializer: Serializer<Preferences>,
    private val associatedData: ByteArray
) : Serializer<Preferences> {

    override val defaultValue: Preferences = wrappedSerializer.defaultValue

    override suspend fun readFrom(input: InputStream): Preferences {
        val ciphertext = input.readBytes()
        if (ciphertext.isEmpty()) return defaultValue
        val plaintext = try {
            aead.decrypt(ciphertext, associatedData)
        } catch (e: GeneralSecurityException) {
            throw CorruptionException("Secure store decryption failed", e)
        }
        return wrappedSerializer.readFrom(ByteArrayInputStream(plaintext))
    }

    override suspend fun writeTo(t: Preferences, output: OutputStream) {
        val buffer = ByteArrayOutputStream()
        wrappedSerializer.writeTo(t, buffer)
        val ciphertext = try {
            aead.encrypt(buffer.toByteArray(), associatedData)
        } catch (e: GeneralSecurityException) {
            throw IOException("Secure store encryption failed", e)
        }
        output.write(ciphertext)
    }
}
