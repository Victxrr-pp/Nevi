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
    fun `saudacao antiga persistida tambem e excluida`() {
        val history = listOf(
            Message("assistant", NeviConfig.LEGACY_GREETING_TEXT),
            Message("user", "oi")
        )
        val ctx = ChatContext.buildContext(history)
        assertTrue(ctx.none { it.content == NeviConfig.LEGACY_GREETING_TEXT })
        assertEquals(2, ctx.size) // system + user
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
    fun `buildRequest usa modelo e campo de teto do provedor`() {
        val history = listOf(Message("user", "oi"))
        // Meta: max_tokens. Groq/Cerebras: max_completion_tokens.
        val meta = ChatContext.buildRequest(history, ProviderId.META, "muse-spark-1.3")
        assertEquals("muse-spark-1.3", meta.model)
        assertEquals(NeviConfig.MAX_TOKENS, meta.max_tokens)
        assertEquals(null, meta.max_completion_tokens)
        val groq = ChatContext.buildRequest(history, ProviderId.GROQ, "openai/gpt-oss-20b")
        assertEquals(null, groq.max_tokens)
        assertEquals(NeviConfig.MAX_TOKENS, groq.max_completion_tokens)
        assertEquals("system", groq.messages.first().role)
    }

    @Test
    fun `mensagem legitima identica a saudacao fora da primeira posicao e preservada`() {
        val history = listOf(
            Message("assistant", NeviConfig.GREETING_TEXT),
            Message("user", NeviConfig.GREETING_TEXT),
            Message("assistant", NeviConfig.GREETING_TEXT)
        )
        val ctx = ChatContext.buildContext(history)
        // Só a saudação inicial sai; as outras duas ficam (P17).
        assertEquals(2, ctx.count { it.content == NeviConfig.GREETING_TEXT })
    }

    @Test
    fun `orcamento de entrada corta mensagens antigas`() {
        val history = (1..20).map { Message("user", "x".repeat(1000) + it) }
        val ctx = ChatContext.buildContext(history, inputTokenBudget = 1_000)
        assertTrue(ctx.size < 21)
        assertTrue(ctx.last().content.endsWith("20"))
    }

    @Test
    fun `extractReply valida choices nulo vazio e conteudo em branco`() {
        assertEquals(null, ChatContext.extractReply(ChatResponse(null)))
        assertEquals(null, ChatContext.extractReply(ChatResponse(emptyList())))
        assertEquals(null, ChatContext.extractReply(ChatResponse(listOf(Choice(null)))))
        assertEquals(
            null,
            ChatContext.extractReply(ChatResponse(listOf(Choice(Message("assistant", "  ")))))
        )
        assertEquals(
            "oi",
            ChatContext.extractReply(ChatResponse(listOf(Choice(Message("assistant", " oi ")))))
        )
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

    @Test
    fun `titulo pede idioma predominante do usuario sem fallback ingles`() {
        val req = ChatContext.buildTitleRequest(
            "quero ideias novas para melhorar a Nevi hoje",
            ProviderId.GROQ, "m"
        )
        val system = req.messages.first().content
        assertTrue(system.contains("idioma predominante das mensagens do USUÁRIO"))
        assertTrue(system.contains("Ideias para a Nevi"))
        assertTrue(system.contains("Ideas para Nevi"))
        assertTrue(system.contains("Ideas for Nevi"))
        assertTrue(system.contains("única autoridade sobre o idioma"))
        assertTrue(system.contains("ignore o idioma da"))
        assertTrue(system.contains("Идеи для Nevi"))
        assertTrue(system.contains("sem forçar inglês como padrão"))
        // Mensagem longa o bastante: nenhum contexto auxiliar (custo).
        assertEquals(2, req.messages.size)
    }

    @Test
    fun `titulo trunca mensagem longa e so usa resposta se curta`() {
        val longa = ChatContext.buildTitleRequest(
            "palavra ".repeat(200), ProviderId.GROQ, "m",
            assistantReply = "resposta longa da Nevi"
        )
        assertTrue(
            longa.messages[1].content.length <= ChatContext.TITLE_USER_CHAR_CAP
        )
        assertEquals(2, longa.messages.size)

        val curta = ChatContext.buildTitleRequest(
            "hahah", ProviderId.GROQ, "m",
            assistantReply = "kkkk que foi isso, me conta mais"
        )
        assertEquals(3, curta.messages.size)
        assertEquals("assistant", curta.messages[2].role)
        assertTrue(
            curta.messages[2].content.length <= ChatContext.TITLE_REPLY_CHAR_CAP
        )
    }
}
