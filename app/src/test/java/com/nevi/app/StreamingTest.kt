package com.nevi.app

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * Streaming SSE (Etapa A.1) — servidor SIMULADO local (MockWebServer),
 * nenhum provedor real e nenhuma chave real. Prova parsing com chunks
 * partidos, [DONE], comentários keepalive, erro no meio, erro HTTP
 * antes do 1º token e cancelamento da requisição.
 */
class StreamingTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() { server = MockWebServer(); server.start() }
    @After fun tearDown() { server.shutdown() }

    private fun baseUrl() = server.url("/v1").toString()
    private fun request() = ChatContext.buildRequest(
        listOf(Message("user", "oi")), ProviderId.GROQ, "openai/gpt-oss-20b"
    )

    @Test
    fun `parser aceita chunks partidos no meio da linha e do JSON`() {
        val parser = SseParser()
        val events = mutableListOf<StreamEvent>()
        val payload = "data: {\"choices\":[{\"delta\":{\"content\":\"Olá\"}}]}\n\n" +
            "data: {\"choices\":[{\"delta\":{\"content\":\", mundo\"}}]}\n\n" +
            "data: [DONE]\n\n"
        // Alimenta 3 caracteres por vez: corta linhas e JSON em qualquer ponto.
        payload.chunked(3).forEach { events += parser.feed(it) }
        events += parser.finish()
        assertEquals(
            listOf(
                StreamEvent.Token("Olá"),
                StreamEvent.Token(", mundo"),
                StreamEvent.Done
            ),
            events
        )
        assertTrue(parser.sawDone)
    }

    @Test
    fun `parser ignora comentario keepalive e chunk so de usage`() {
        val parser = SseParser()
        val events = parser.feed(
            ": OPENROUTER PROCESSING\n\n" +
                "data: {\"choices\":[],\"usage\":{\"total_tokens\":3}}\n\n" +
                "data: {\"choices\":[{\"delta\":{\"role\":\"assistant\"}}]}\n\n" +
                "data: {\"choices\":[{\"delta\":{\"content\":\"oi\"},\"finish_reason\":\"stop\"}]}\n\n" +
                "data: [DONE]\n\n"
        )
        assertEquals(listOf(StreamEvent.Token("oi"), StreamEvent.Done), events)
    }

    @Test
    fun `parser reporta erro no meio do stream`() {
        val parser = SseParser()
        val events = parser.feed(
            "data: {\"choices\":[{\"delta\":{\"content\":\"par\"}}]}\n\n" +
                "data: {\"error\":{\"message\":\"upstream caiu\"}}\n\n"
        )
        assertEquals(StreamEvent.Token("par"), events[0])
        assertTrue(events[1] is StreamEvent.Failed)
        assertEquals("upstream caiu", (events[1] as StreamEvent.Failed).message)
    }

    @Test
    fun `parser aceita resposta inteira sem SSE como completa`() {
        val parser = SseParser()
        val events = parser.feed(
            "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"inteira\"}}]}"
        ) + parser.finish()
        assertEquals(
            listOf(StreamEvent.Token("inteira"), StreamEvent.Done),
            events
        )
    }

    @Test
    fun `chatStream entrega tokens e envia stream true com a chave do provedor`(): Unit = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(
                    "data: {\"choices\":[{\"delta\":{\"content\":\"Olá\"}}]}\n\n" +
                        ": OPENROUTER PROCESSING\n\n" +
                        "data: {\"choices\":[{\"delta\":{\"content\":\"!\"}}]}\n\n" +
                        "data: [DONE]\n\n"
                )
        )
        val tokens = mutableListOf<String>()
        val full = ProviderClient.chatStream(
            baseUrl(),
            ProviderId.authHeaders(ProviderId.GROQ, "gsk_teste"),
            request()
        ) { tokens.add(it) }
        assertEquals(listOf("Olá", "!"), tokens)
        assertEquals("Olá!", full)
        val recorded = server.takeRequest()
        assertEquals("Bearer <redacted>", recorded.getHeader("Authorization"))
        assertTrue(recorded.body.readUtf8().contains("\"stream\":true"))
    }

    @Test
    fun `erro HTTP antes do primeiro token vira StreamHttpException`(): Unit = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(401)
                .setBody("{\"error\":{\"message\":\"invalid key\"}}")
        )
        try {
            ProviderClient.chatStream(
                baseUrl(),
                ProviderId.authHeaders(ProviderId.GROQ, "gsk_ficticia"),
                request()
            ) { fail("não devia entregar token") }
            fail("esperava StreamHttpException")
        } catch (e: StreamHttpException) {
            assertEquals(401, e.code)
        }
    }

    @Test
    fun `erro no meio preserva tokens ja entregues e falha`(): Unit = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(
                    "data: {\"choices\":[{\"delta\":{\"content\":\"parcial\"}}]}\n\n" +
                        "data: {\"error\":{\"message\":\"caiu no meio\"}}\n\n"
                )
        )
        val tokens = mutableListOf<String>()
        try {
            ProviderClient.chatStream(
                baseUrl(),
                ProviderId.authHeaders(ProviderId.OPENROUTER, "sk-or-v1-teste"),
                request()
            ) { tokens.add(it) }
            fail("esperava StreamFailedException")
        } catch (e: StreamFailedException) {
            assertEquals("caiu no meio", e.message)
        }
        assertEquals(listOf("parcial"), tokens)
    }

    @Test
    fun `EOF sem DONE e stream incompleto, nao completo`(): Unit = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody("data: {\"choices\":[{\"delta\":{\"content\":\"cortado\"}}]}\n\n")
        )
        val tokens = mutableListOf<String>()
        try {
            ProviderClient.chatStream(
                baseUrl(),
                ProviderId.authHeaders(ProviderId.GROQ, "gsk_teste"),
                request()
            ) { tokens.add(it) }
            fail("esperava StreamFailedException")
        } catch (_: StreamFailedException) {
            // esperado: sem [DONE] não é resposta completa
        }
        assertEquals(listOf("cortado"), tokens)
    }

    @Test
    fun `cancelar interrompe a requisicao de verdade`(): Unit = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(
                    "data: {\"choices\":[{\"delta\":{\"content\":\"começo\"}}]}\n\n" +
                        "data: {\"choices\":[{\"delta\":{\"content\":\"${"x".repeat(4000)}\"}}]}\n\n" +
                        "data: [DONE]\n\n"
                )
                // Corpo lento: o stream continua aberto quando cancelamos.
                .throttleBody(16, 100, TimeUnit.MILLISECONDS)
        )
        val tokens = mutableListOf<String>()
        val job = async {
            ProviderClient.chatStream(
                baseUrl(),
                ProviderId.authHeaders(ProviderId.GROQ, "gsk_teste"),
                request()
            ) { synchronized(tokens) { tokens.add(it) } }
        }
        // Espera o 1º token chegar, depois cancela.
        val deadline = System.currentTimeMillis() + 10_000
        while (synchronized(tokens) { tokens.isEmpty() } &&
            System.currentTimeMillis() < deadline
        ) {
            delay(50)
        }
        assertEquals(listOf("começo"), synchronized(tokens) { tokens.toList() })
        job.cancel()
        try {
            job.await()
            fail("esperava cancelamento")
        } catch (_: kotlinx.coroutines.CancellationException) {
            // esperado
        }
        assertTrue(job.isCancelled)
        // A requisição chegou ao servidor simulado uma única vez.
        assertEquals(1, server.requestCount)
        server.takeRequest(1, TimeUnit.SECONDS)
    }

    @Test
    fun `buildRequest pede streaming nos seis provedores`() {
        for (provider in ProviderId.values()) {
            assertTrue(provider.displayName, provider.supportsStreaming)
            val req = ChatContext.buildRequest(
                listOf(Message("user", "oi")), provider, provider.defaultModel
            )
            assertEquals(provider.displayName, true, req.stream)
        }
    }
}
