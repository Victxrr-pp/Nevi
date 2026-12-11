package com.nevi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderKeyValidationTest {

    @Test
    fun `groq aceita gsk_ e nao bloqueia formato novo`() {
        assertTrue(ProviderId.isValidKeyFormat(ProviderId.GROQ, "gsk_abc123"))
        assertTrue(ProviderId.isValidKeyFormat(ProviderId.GROQ, "abc123"))
        assertFalse(ProviderId.isValidKeyFormat(ProviderId.GROQ, ""))
        assertFalse(ProviderId.isValidKeyFormat(ProviderId.GROQ, null))
        assertFalse(ProviderId.isValidKeyFormat(ProviderId.GROQ, "   "))
    }

    @Test
    fun `fireworks prefixo fw_ e aviso, nao bloqueio`() {
        assertTrue(ProviderId.isValidKeyFormat(ProviderId.FIREWORKS, "fw_abc"))
        assertTrue(ProviderId.isValidKeyFormat(ProviderId.FIREWORKS, "abc"))
        assertEquals(null, ProviderId.keyPrefixWarning(ProviderId.FIREWORKS, "fw_abc"))
        assertTrue(ProviderId.keyPrefixWarning(ProviderId.FIREWORKS, "abc") != null)
    }

    @Test
    fun `openrouter prefixo sk-or-v1- e aviso, nao bloqueio`() {
        assertTrue(ProviderId.isValidKeyFormat(ProviderId.OPENROUTER, "sk-or-v1-abc"))
        assertTrue(ProviderId.isValidKeyFormat(ProviderId.OPENROUTER, "sk-abc"))
        assertTrue(ProviderId.keyPrefixWarning(ProviderId.OPENROUTER, "sk-abc") != null)
    }

    @Test
    fun `meta nao impoe prefixo, so exige chave nao vazia`() {
        assertTrue(ProviderId.isValidKeyFormat(ProviderId.META, "qualquer-chave-valida"))
        assertFalse(ProviderId.isValidKeyFormat(ProviderId.META, ""))
        assertFalse(ProviderId.isValidKeyFormat(ProviderId.META, null))
    }

    @Test
    fun `cerebras e together nao impoem prefixo nao documentado`() {
        assertTrue(ProviderId.isValidKeyFormat(ProviderId.CEREBRAS, "minha-chave"))
        assertTrue(ProviderId.isValidKeyFormat(ProviderId.TOGETHER, "minha-chave"))
    }

    @Test
    fun `storageKey e unico por provedor`() {
        assertEquals("groq_api_key", ProviderId.storageKey(ProviderId.GROQ))
        assertEquals("meta_api_key", ProviderId.storageKey(ProviderId.META))
        assertEquals(6, ProviderId.values().map { ProviderId.storageKey(it) }.toSet().size)
    }

    @Test
    fun `maskKey nunca expoe a chave inteira`() {
        val masked = ProviderId.maskKey("gsk_abcdefgh12345678")
        assertFalse(masked.contains("abcdefgh"))
        assertTrue(masked.startsWith("gsk_"))
        assertEquals("", ProviderId.maskKey(null))
        assertEquals("", ProviderId.maskKey(""))
    }

    @Test
    fun `muse spark so existe na meta, nunca como modelo de outro provedor`() {
        assertTrue(ProviderId.META.defaultModel.contains("muse-spark"))
        assertFalse(ProviderId.GROQ.defaultModel.contains("muse-spark"))
        assertFalse(ProviderId.CEREBRAS.defaultModel.contains("muse-spark"))
        assertFalse(ProviderId.TOGETHER.defaultModel.contains("muse-spark"))
        assertFalse(ProviderId.FIREWORKS.defaultModel.contains("muse-spark"))
        assertFalse(ProviderId.OPENROUTER.defaultModel.contains("muse-spark"))
    }
}
