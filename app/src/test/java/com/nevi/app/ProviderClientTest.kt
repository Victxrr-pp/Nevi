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
            assertTrue(provider.knownModels.isNotEmpty())
        }
    }

    @Test
    fun `modelos padrao atuais por provedor`() {
        assertEquals("muse-spark-1.3", ProviderId.META.defaultModel)
        assertEquals("openai/gpt-oss-20b", ProviderId.GROQ.defaultModel)
        assertEquals("gpt-oss-120b", ProviderId.CEREBRAS.defaultModel)
        // gpt-oss saiu do serverless da Together em 2026.
        assertEquals("Qwen/Qwen3.5-9B", ProviderId.TOGETHER.defaultModel)
        assertEquals("accounts/fireworks/models/gpt-oss-120b", ProviderId.FIREWORKS.defaultModel)
        assertEquals("openai/gpt-oss-20b", ProviderId.OPENROUTER.defaultModel)
    }

    @Test
    fun `sem consentimento nao ha fallback, mesmo com chaves configuradas`() {
        val attempts = ProviderFallback.attempts(
            selected = ProviderId.GROQ,
            configured = listOf(ProviderId.GROQ, ProviderId.META, ProviderId.OPENROUTER),
            settings = FallbackSettings(enabled = false, allowedOrder = listOf(ProviderId.META))
        )
        assertEquals(listOf(ProviderId.GROQ), attempts)
    }

    @Test
    fun `fallback consentido respeita ordem, autorizados e configurados`() {
        val attempts = ProviderFallback.attempts(
            selected = ProviderId.GROQ,
            configured = listOf(ProviderId.GROQ, ProviderId.META, ProviderId.OPENROUTER),
            settings = FallbackSettings(
                enabled = true,
                allowedOrder = listOf(ProviderId.OPENROUTER, ProviderId.CEREBRAS, ProviderId.META)
            )
        )
        assertEquals(
            listOf(ProviderId.GROQ, ProviderId.OPENROUTER, ProviderId.META),
            attempts
        )
    }

    @Test
    fun `sem chave do selecionado tenta autorizados consentidos`() {
        val attempts = ProviderFallback.attempts(
            selected = ProviderId.GROQ,
            configured = listOf(ProviderId.META),
            settings = FallbackSettings(enabled = true, allowedOrder = listOf(ProviderId.META))
        )
        assertEquals(listOf(ProviderId.META), attempts)
        val semConsentimento = ProviderFallback.attempts(
            selected = ProviderId.GROQ,
            configured = listOf(ProviderId.META),
            settings = FallbackSettings(enabled = false, allowedOrder = listOf(ProviderId.META))
        )
        assertTrue(semConsentimento.isEmpty())
    }

    @Test
    fun `fallback deduplica e respeita orcamento de tentativas`() {
        val attempts = ProviderFallback.attempts(
            selected = ProviderId.GROQ,
            configured = ProviderId.values().toList(),
            settings = FallbackSettings(
                enabled = true,
                allowedOrder = listOf(
                    ProviderId.META, ProviderId.META, ProviderId.CEREBRAS,
                    ProviderId.TOGETHER, ProviderId.FIREWORKS
                )
            )
        )
        assertEquals(NeviConfig.MAX_PROVIDER_ATTEMPTS, attempts.size)
        assertEquals(attempts.distinct(), attempts)
    }

    @Test
    fun `headers levam a chave do proprio provedor e atribuicao so na OpenRouter`() {
        val meta = ProviderId.authHeaders(ProviderId.META, "chave-meta")
        assertEquals("Bearer chave-meta", meta["Authorization"])
        assertFalse(meta.containsKey("HTTP-Referer"))
        val or = ProviderId.authHeaders(ProviderId.OPENROUTER, "sk-or-v1-x")
        assertEquals("Bearer sk-or-v1-x", or["Authorization"])
        assertEquals("Nevi", or["X-Title"])
    }

    @Test
    fun `parse de modelos limpa nulos duplicados e ordena`() {
        val ids = ProviderClient.parseModelIds(
            ModelListResponse(
                listOf(ModelInfo("b-model"), ModelInfo(null), ModelInfo("a-model"),
                       ModelInfo("b-model"), ModelInfo("  "))
            )
        )
        assertEquals(listOf("a-model", "b-model"), ids)
        assertTrue(ProviderClient.parseModelIds(ModelListResponse(null)).isEmpty())
    }
}
