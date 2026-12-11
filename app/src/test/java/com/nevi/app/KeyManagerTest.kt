package com.nevi.app

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fake em memória do ApiKeyStore — testa a lógica do KeyManager sem Keystore. */
private class FakeApiKeyStore : ApiKeyStore {
    private val map = mutableMapOf<ProviderId, String>()
    override suspend fun get(provider: ProviderId): String? = map[provider]
    override suspend fun put(provider: ProviderId, key: String) {
        map[provider] = key
    }
    override suspend fun delete(provider: ProviderId) {
        map.remove(provider)
    }
    override suspend fun has(provider: ProviderId): Boolean = map.containsKey(provider)
}

class KeyManagerTest {

    @Test
    fun `save e get por provedor, sem misturar chaves`() = runTest {
        val store = FakeApiKeyStore()
        assertTrue(KeyManager.saveApiKey(store, ProviderId.GROQ, "gsk_groq123"))
        assertTrue(KeyManager.saveApiKey(store, ProviderId.META, "meta-chave"))
        assertEquals("gsk_groq123", KeyManager.getApiKey(store, ProviderId.GROQ))
        assertEquals("meta-chave", KeyManager.getApiKey(store, ProviderId.META))
        assertNull(KeyManager.getApiKey(store, ProviderId.CEREBRAS))
    }

    @Test
    fun `save rejeita chave vazia ou com espacos, prefixo nao bloqueia`() = runTest {
        val store = FakeApiKeyStore()
        assertFalse(KeyManager.saveApiKey(store, ProviderId.GROQ, "   "))
        assertFalse(KeyManager.saveApiKey(store, ProviderId.GROQ, "chave com espaco"))
        // Prefixo é dica, não bloqueio (formatos giram).
        assertTrue(KeyManager.saveApiKey(store, ProviderId.GROQ, "formato-novo-123"))
        assertEquals("formato-novo-123", KeyManager.getApiKey(store, ProviderId.GROQ))
    }

    @Test
    fun `readKey distingue cofre corrompido de sem chave`() = runTest {
        val corrupt = object : ApiKeyStore {
            override suspend fun get(provider: ProviderId): String? =
                throw SecureStoreException("corrupt", corrupt = true)
            override suspend fun put(provider: ProviderId, key: String) {}
            override suspend fun delete(provider: ProviderId) {}
            override suspend fun has(provider: ProviderId) = false
        }
        assertEquals(KeyReadResult.VaultCorrupt, KeyManager.readKey(corrupt, ProviderId.GROQ))
        assertEquals(KeyReadResult.Missing, KeyManager.readKey(FakeApiKeyStore(), ProviderId.GROQ))
    }

    @Test
    fun `delete remove so o provedor pedido`() = runTest {
        val store = FakeApiKeyStore()
        KeyManager.saveApiKey(store, ProviderId.GROQ, "gsk_groq123")
        KeyManager.saveApiKey(store, ProviderId.META, "meta-chave")
        assertTrue(KeyManager.deleteApiKey(store, ProviderId.GROQ))
        assertNull(KeyManager.getApiKey(store, ProviderId.GROQ))
        assertEquals("meta-chave", KeyManager.getApiKey(store, ProviderId.META))
    }

    @Test
    fun `migracao valida so quando a leitura criptografada e identica a antiga`() {
        assertTrue(KeyManager.isMigrationValid("gsk_abc", "gsk_abc"))
        assertFalse(KeyManager.isMigrationValid("gsk_abc", "gsk_outra"))
        assertFalse(KeyManager.isMigrationValid("gsk_abc", null))
        assertFalse(KeyManager.isMigrationValid(null, "gsk_abc"))
        assertFalse(KeyManager.isMigrationValid("", ""))
    }
}
