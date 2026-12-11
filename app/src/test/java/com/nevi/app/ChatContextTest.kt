package com.nevi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatContextTest {

    @Test
    fun `system prompt vem primeiro e saudacao e excluida`() {
        val history = listOf(
            Message("assistant", NeviConfig.GREETING_TEXT),
            Message("user", "oi"),
            Message("assistant", "olá!")
        )
        val ctx = ChatContext.buildContext(history)
        assertEquals("system", ctx.first().role)
        assertTrue(ctx.none { it.content == NeviConfig.GREETING_TEXT })
        assertEquals(3, ctx.size) // system + user + assistant
    }

    @Test
    fun `janela limita a 20 mensagens alem do system prompt`() {
        val history = (1..50).map { i ->
            Message(if (i % 2 == 0) "assistant" else "user", "msg $i")
        }
        val ctx = ChatContext.buildContext(history)
        assertEquals(1 + NeviConfig.MAX_CONTEXT_MESSAGES, ctx.size)
        assertEquals("msg 50", ctx.last().content)
        assertEquals("msg 31", ctx[1].content)
    }

    @Test
    fun `buildRequest usa modelo e max_tokens centralizados`() {
        val history = listOf(Message("user", "oi"))
        val req = ChatContext.buildRequest(history)
        assertEquals(NeviConfig.GROQ_MODEL, req.model)
        assertEquals(NeviConfig.MAX_TOKENS, req.max_tokens)
        assertEquals("system", req.messages.first().role)
    }

    @Test
    fun `historico ja inclui a mensagem do usuario, sem duplicar`() {
        // Snapshot do banco após o insert: a mensagem já está lá.
        val history = listOf(
            Message("user", "qual é o clima?"),
            Message("assistant", "não sei")
        )
        val ctx = ChatContext.buildContext(history)
        assertEquals(1, ctx.count { it.content == "qual é o clima?" })
    }
}
