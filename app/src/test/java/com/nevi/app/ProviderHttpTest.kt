package com.nevi.app

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException

/**
 * HTTP simulado com MockWebServer — NENHUM provedor real é chamado.
 * Prova pareamento chave↔endpoint, listagem e orçamento de retry.
 */
class ProviderHttpTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() { server = MockWebServer(); server.start() }
    @After fun tearDown() { server.shutdown() }

    private fun service() = AiClientFactory.getService(server.url("/v1").toString())

    @Test
    fun `chat envia a chave do provedor no header e parseia resposta`() = runBlocking {
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json")
                .setBody("""{"choices":[{"message":{"role":"assistant","content":"olá"}}]}""")
        )
        val response = service().chat(
            ProviderId.authHeaders(ProviderId.META, "chave-meta-teste"),
            ChatContext.buildRequest(listOf(Message("user", "oi")), ProviderId.META, "muse-spark-1.3")
        )
        assertEquals("olá", ChatContext.extractReply(response))
        val recorded = server.takeRequest()
        assertEquals("Bearer chave-meta-teste", recorded.getHeader("Authorization"))
        assertTrue(recorded.path!!.endsWith("/chat/completions"))
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("muse-spark-1.3"))
        assertTrue(body.contains("\"max_tokens\""))
    }

    @Test
    fun `groq usa max_completion_tokens e nao max_tokens`() = runBlocking {
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json")
                .setBody("""{"choices":[{"message":{"role":"assistant","content":"ok"}}]}""")
        )
        service().chat(
            ProviderId.authHeaders(ProviderId.GROQ, "gsk_teste"),
            ChatContext.buildRequest(listOf(Message("user", "oi")), ProviderId.GROQ, "openai/gpt-oss-20b")
        )
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("\"max_completion_tokens\""))
        assertTrue(!body.contains("\"max_tokens\""))
    }

    @Test
    fun `listagem de modelos parseia data id`() = runBlocking {
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json")
                .setBody("""{"data":[{"id":"gpt-oss-120b"},{"id":"qwen-3.8-27b"}]}""")
        )
        val response = service().listModels(
            ProviderId.authHeaders(ProviderId.CEREBRAS, "chave-cerebras")
        )
        assertEquals(
            listOf("gpt-oss-120b", "qwen-3.8-27b"),
            ProviderClient.parseModelIds(response)
        )
        assertTrue(server.takeRequest().path!!.endsWith("/models"))
    }

    @Test
    fun `retry-after longo nao dorme nem repete a chamada`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(429).setHeader("Retry-After", "60")
                .setBody("""{"error":{"message":"rate"}}""")
        )
        try {
            service().chat(
                ProviderId.authHeaders(ProviderId.GROQ, "gsk_teste"),
                ChatContext.buildRequest(listOf(Message("user", "oi")), ProviderId.GROQ, "openai/gpt-oss-20b")
            )
            throw AssertionError("esperava HttpException")
        } catch (e: HttpException) {
            assertEquals(429, e.code())
        }
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `500 repete uma vez e depois sucede`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500).setBody("erro"))
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json")
                .setBody("""{"choices":[{"message":{"role":"assistant","content":"voltou"}}]}""")
        )
        val response = service().chat(
            ProviderId.authHeaders(ProviderId.GROQ, "gsk_teste"),
            ChatContext.buildRequest(listOf(Message("user", "oi")), ProviderId.GROQ, "openai/gpt-oss-20b")
        )
        assertEquals("voltou", ChatContext.extractReply(response))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `retry-after em data HTTP e parseado`() {
        // Wed, 21 Oct 2015 07:28:00 GMT = 1445412480
        val seconds = RetryInterceptor.retryAfterSeconds(
            "Wed, 21 Oct 2015 07:28:00 GMT", nowEpochSeconds = 1445412450
        )
        assertEquals(30L, seconds)
        assertEquals(45L, RetryInterceptor.retryAfterSeconds("45"))
        assertEquals(null, RetryInterceptor.retryAfterSeconds("lixo"))
        assertEquals(null, RetryInterceptor.retryAfterSeconds(null))
    }
}
