package com.nevi.app

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * SIMULAÇÃO rotulada (Etapa A.1): servidor SSE local no próprio
 * emulador (127.0.0.1), NENHUM provedor real e NENHUMA chave real.
 * Prova no aparelho/emulador que o cliente de streaming entrega os
 * tokens incrementalmente, monta o texto completo e que cancelar
 * interrompe a requisição. Conversa real com provedor continua
 * dependendo das chaves do usuário no aparelho dele.
 */
class DemoStreamingSimuladoTest {

    /** Servidor HTTP mínimo de um request: captura o corpo e responde
     *  SSE em pedaços, partindo uma linha no meio. */
    private fun serveOnce(
        capturedBody: AtomicReference<String>,
        pieces: List<ByteArray>,
        holdOpenAfterPieces: Boolean = false
    ): Pair<ServerSocket, Thread> {
        val server = ServerSocket(0)
        val worker = thread(isDaemon = true) {
            var socket: Socket? = null
            try {
                socket = server.accept()
                socket.soTimeout = 30_000
                val input = socket.getInputStream()
                // Ler a requisição em BYTES: Content-Length conta bytes
                // e o corpo tem UTF-8 multibyte (system prompt com
                // acentos), logo bytes > caracteres. Ler contentLength
                // caracteres (versão anterior) esperava dados que nunca
                // chegam: deadlock até o read timeout de 60s do cliente
                // (Demo #31: 0/2, SocketTimeoutException, 70s).
                val headerBytes = ByteArrayOutputStream()
                var matched = 0
                val terminator = "\r\n\r\n".toByteArray(Charsets.US_ASCII)
                while (matched < terminator.size) {
                    val b = input.read()
                    if (b < 0) break
                    headerBytes.write(b)
                    matched = when {
                        b == terminator[matched].toInt() -> matched + 1
                        b == '\r'.code -> 1
                        else -> 0
                    }
                }
                val headers = headerBytes.toString(Charsets.ISO_8859_1.name())
                val contentLength = headers.lineSequence()
                    .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                    ?.substringAfter(":")?.trim()?.toIntOrNull() ?: 0
                val bodyBytes = ByteArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val n = input.read(bodyBytes, read, contentLength - read)
                    if (n < 0) break
                    read += n
                }
                capturedBody.set(String(bodyBytes, 0, read, Charsets.UTF_8))
                val out = socket.getOutputStream()
                val total = pieces.sumOf { it.size }
                out.write(
                    ("HTTP/1.1 200 OK\r\n" +
                        "Content-Type: text/event-stream\r\n" +
                        "Content-Length: ${total + if (holdOpenAfterPieces) 100000 else 0}\r\n" +
                        "Connection: close\r\n\r\n").toByteArray(Charsets.UTF_8)
                )
                out.flush()
                for (piece in pieces) {
                    out.write(piece)
                    out.flush()
                    Thread.sleep(60)
                }
                if (holdOpenAfterPieces) {
                    // Segura o stream aberto até o cliente cancelar/fechar.
                    try {
                        val buffer = ByteArray(1024)
                        while (input.read(buffer) >= 0) {
                            // espera EOF do cancelamento
                        }
                    } catch (_: Exception) {
                        // socket fechado pelo cancelamento: esperado
                    }
                }
            } catch (_: Exception) {
                // Encerramento do servidor de simulação.
            } finally {
                try { socket?.close() } catch (_: Exception) { }
                try { server.close() } catch (_: Exception) { }
            }
        }
        return server to worker
    }

    @Test
    fun streamingSimuladoEntregaTokensIncrementais(): Unit = runBlocking {
        val captured = AtomicReference("")
        val sse = "data: {\"choices\":[{\"delta\":{\"content\":\"Olá\"}}]}\n\n" +
            ": OPENROUTER PROCESSING\n\n" +
            "data: {\"choices\":[{\"delta\":{\"content\":\", streaming\"}}]}\n\n" +
            "data: [DONE]\n\n"
        val bytes = sse.toByteArray(Charsets.UTF_8)
        // Parte no meio de uma linha JSON de propósito.
        val pieces = listOf(
            bytes.copyOfRange(0, 20),
            bytes.copyOfRange(20, 70),
            bytes.copyOfRange(70, bytes.size)
        )
        val (server, worker) = serveOnce(captured, pieces)
        try {
            val tokens = mutableListOf<String>()
            val full = ProviderClient.chatStream(
                "http://127.0.0.1:${server.localPort}/v1",
                ProviderId.authHeaders(ProviderId.GROQ, "chave-ficticia-simulacao"),
                ChatContext.buildRequest(
                    listOf(Message("user", "oi")),
                    ProviderId.GROQ,
                    "openai/gpt-oss-20b"
                )
            ) { tokens.add(it) }
            assertEquals(listOf("Olá", ", streaming"), tokens)
            assertEquals("Olá, streaming", full)
            worker.join(5_000)
            assertTrue(
                "corpo devia pedir stream:true: ${captured.get()}",
                captured.get().contains("\"stream\":true")
            )
        } finally {
            try { server.close() } catch (_: Exception) { }
        }
    }

    @Test
    fun streamingSimuladoCancelamentoInterrompe(): Unit = runBlocking {
        val captured = AtomicReference("")
        val first = "data: {\"choices\":[{\"delta\":{\"content\":\"começo\"}}]}\n\n"
            .toByteArray(Charsets.UTF_8)
        val (server, _) = serveOnce(captured, listOf(first), holdOpenAfterPieces = true)
        try {
            val tokens = mutableListOf<String>()
            val job = async {
                ProviderClient.chatStream(
                    "http://127.0.0.1:${server.localPort}/v1",
                    ProviderId.authHeaders(ProviderId.GROQ, "chave-ficticia-simulacao"),
                    ChatContext.buildRequest(
                        listOf(Message("user", "oi")),
                        ProviderId.GROQ,
                        "openai/gpt-oss-20b"
                    )
                ) { synchronized(tokens) { tokens.add(it) } }
            }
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
                fail("esperava cancelamento do stream simulado")
            } catch (_: kotlinx.coroutines.CancellationException) {
                // esperado
            }
            assertTrue(job.isCancelled)
        } finally {
            try { server.close() } catch (_: Exception) { }
        }
    }
}
