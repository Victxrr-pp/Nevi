package com.nevi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GroqErrorTest {

    @Test
    fun `401 e chave invalida`() {
        val e = GroqError.fromHttpCode(401, null, "invalid api key")
        assertEquals(GroqErrorKind.INVALID_KEY, e.kind)
    }

    @Test
    fun `429 respeita Retry-After`() {
        val e = GroqError.fromHttpCode(429, "30", null)
        assertEquals(GroqErrorKind.RATE_LIMITED, e.kind)
        assertEquals(30L, e.retryAfterSeconds)
    }

    @Test
    fun `429 sem Retry-After nao quebra`() {
        val e = GroqError.fromHttpCode(429, null, null)
        assertEquals(GroqErrorKind.RATE_LIMITED, e.kind)
        assertNull(e.retryAfterSeconds)
    }

    @Test
    fun `500 e erro de servidor`() {
        val e = GroqError.fromHttpCode(500, null, null)
        assertEquals(GroqErrorKind.SERVER_ERROR, e.kind)
    }

    @Test
    fun `erro de rede e diferenciado`() {
        val e = GroqError.network("timeout")
        assertEquals(GroqErrorKind.NETWORK, e.kind)
    }

    @Test
    fun `resposta vazia e diferenciada`() {
        val e = GroqError.emptyResponse()
        assertEquals(GroqErrorKind.EMPTY_RESPONSE, e.kind)
    }
}
