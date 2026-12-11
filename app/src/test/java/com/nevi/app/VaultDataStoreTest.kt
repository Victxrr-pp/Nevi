package com.nevi.app

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Cofre em disco de verdade (JVM): DataStore real + Tink real
 * (AES-256-GCM). O que NÃO é provado aqui: Android Keystore, que só
 * existe em aparelho/emulador (teste instrumentado).
 */
class VaultDataStoreTest {

    private fun realAead(): Aead {
        AeadConfig.register()
        val handle = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
        return handle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private fun openStore(file: File, aead: Aead): Pair<androidx.datastore.core.DataStore<Preferences>, CoroutineScope> {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val store = DataStoreFactory.create(
            serializer = NeviAeadSerializer(aead, "nevi_secure".encodeToByteArray()),
            produceFile = { file },
            scope = scope
        )
        return store to scope
    }

    @Test
    fun `persiste entre instancias e nao guarda texto puro`() = runBlocking {
        val dir = Files.createTempDirectory("nevi-vault").toFile()
        val file = File(dir, "nevi_secure.preferences_pb")
        val aead = realAead()
        val key = stringPreferencesKey("groq_api_key")

        val (store1, scope1) = openStore(file, aead)
        store1.edit { it[key] = "gsk_segredo-real-123" }
        scope1.cancel()
        scope1.coroutineContext[Job]?.join()

        assertFalse(String(file.readBytes(), Charsets.ISO_8859_1).contains("gsk_segredo-real-123"))

        val (store2, scope2) = openStore(file, aead)
        assertEquals("gsk_segredo-real-123", store2.data.first()[key])
        scope2.cancel()
    }

    @Test
    fun `arquivo corrompido falha sem apagar e reset permite recriar`() = runBlocking {
        val dir = Files.createTempDirectory("nevi-vault-corrupt").toFile()
        val file = File(dir, "nevi_secure.preferences_pb")
        val aead = realAead()
        val key = stringPreferencesKey("meta_api_key")

        val (store1, scope1) = openStore(file, aead)
        store1.edit { it[key] = "chave-meta" }
        scope1.cancel()
        scope1.coroutineContext[Job]?.join()

        // Corrompe o arquivo em disco.
        val bytes = file.readBytes()
        bytes[bytes.size / 2] = (bytes[bytes.size / 2].toInt() xor 0xFF).toByte()
        file.writeBytes(bytes)

        val (store2, scope2) = openStore(file, aead)
        try {
            store2.data.first()
            fail("esperava CorruptionException")
        } catch (expected: CorruptionException) {
            // esperado: nunca retorna vazio silenciosamente
        }
        scope2.cancel()
        scope2.coroutineContext[Job]?.join()

        // Reset (P5): apagar o arquivo do cofre permite recriar.
        assertTrue(file.delete())
        val (store3, scope3) = openStore(file, aead)
        store3.edit { it[key] = "chave-nova" }
        assertEquals("chave-nova", store3.data.first()[key])
        scope3.cancel()
    }

    private fun assertTrue(value: Boolean) = org.junit.Assert.assertTrue(value)
}
