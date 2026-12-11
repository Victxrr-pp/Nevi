package com.nevi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderClientTest {

    @Test
    fun `todas as baseUrls terminam em v1 e modelos padrao nao sao vazios`() {
        for (provider in ProviderId.values()) {
            assertTrue(provider.baseUrl.startsWith("https://"))
            assertTrue(provider.baseUrl.endsWith("/v1"))
            assertTrue(provider.defaultModel.isNotBlank())
        }
    }

    @Test
    fun `ChatContext usa o modelo do provedor selecionado`() {
        val history = listOf(Message("user", "oi"))
        val req = ChatContext.buildRequest(history, "muse-spark-1.3")
        assertEquals("muse-spark-1.3", req.model)
        assertEquals(NeviConfig.MAX_TOKENS, req.max_tokens)
        val groqReq = ChatContext.buildRequest(history)
        assertEquals(NeviConfig.GROQ_MODEL, groqReq.model)
    }

    @Test
    fun `fallback padrao exclui o selecionado e mantem os demais`() {
        val order = ProviderFallback.defaultOrder(ProviderId.GROQ)
        assertFalse(order.contains(ProviderId.GROQ))
        assertEquals(5, order.size)
        assertEquals(ProviderId.META, order.first())
    }

    @Test
    fun `tentativas comecam pelo selecionado e so incluem configurados`() {
        val attempts = ProviderFallback.attempts(
            selected = ProviderId.GROQ,
            configured = listOf(ProviderId.GROQ, ProviderId.META, ProviderId.OPENROUTER),
            fallbackOrder = listOf(ProviderId.META, ProviderId.CEREBRAS, ProviderId.OPENROUTER)
        )
        assertEquals(
            listOf(ProviderId.GROQ, ProviderId.META, ProviderId.OPENROUTER),
            attempts
        )
    }

    @Test
    fun `tentativas sem fallback configurado tem so o selecionado`() {
        val attempts = ProviderFallback.attempts(
            selected = ProviderId.GROQ,
            configured = listOf(ProviderId.GROQ),
            fallbackOrder = emptyList()
        )
        assertEquals(listOf(ProviderId.GROQ), attempts)
    }
}
