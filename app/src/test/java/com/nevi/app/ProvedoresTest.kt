package com.nevi.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Rótulos e base URLs dos seis provedores, com igualdade EXATA.
 *
 * O nome documentado do provedor da Meta é "Meta Model API"
 * (docs/PROVIDERS.md, docs/SETUP_KEYS.md e ProviderId.META.displayName)
 * — nem "Meta AI" nem "Meta". A Demo #32 falhou em suite2-provedores
 * esperando "Meta AI" e obtendo "Meta"; este teste trava o nome
 * correto documentado para teste, produção e documentação não
 * divergirem de novo. Os demais rótulos foram varridos contra
 * docs/PROVIDERS.md e conferem um a um.
 */
class ProvedoresTest {

    @Test
    fun `metaRotuloEBaseUrl`() {
        assertEquals("Meta Model API", ProviderId.META.displayName)
        assertEquals("https://api.meta.ai/v1", ProviderId.META.baseUrl)
    }

    @Test
    fun `rotulos e baseUrls dos seis provedores conferem com a documentacao`() {
        assertEquals("Groq", ProviderId.GROQ.displayName)
        assertEquals("https://api.groq.com/openai/v1", ProviderId.GROQ.baseUrl)
        assertEquals("Cerebras", ProviderId.CEREBRAS.displayName)
        assertEquals("https://api.cerebras.ai/v1", ProviderId.CEREBRAS.baseUrl)
        assertEquals("Together AI", ProviderId.TOGETHER.displayName)
        assertEquals("https://api.together.ai/v1", ProviderId.TOGETHER.baseUrl)
        assertEquals("Fireworks AI", ProviderId.FIREWORKS.displayName)
        assertEquals("https://api.fireworks.ai/inference/v1", ProviderId.FIREWORKS.baseUrl)
        assertEquals("OpenRouter", ProviderId.OPENROUTER.displayName)
        assertEquals("https://openrouter.ai/api/v1", ProviderId.OPENROUTER.baseUrl)
    }
}
