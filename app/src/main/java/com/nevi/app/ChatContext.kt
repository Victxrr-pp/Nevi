package com.nevi.app

/**
 * Montagem do contexto enviado à Groq — lógica pura, testável sem Android.
 *
 * Arquitetura preparada para sumarização/memória futura: quando houver
 * resumo, ele entra aqui como uma mensagem de sistema adicional, sem
 * mudar o resto do código. Sumarização NÃO está implementada nesta etapa.
 *
 * Regras (decisões aprovadas por Victor):
 * - O histórico recebido já inclui a mensagem do usuário recém-inserida
 *   no banco; por isso NÃO se acrescenta a mensagem de novo aqui — era
 *   essa duplicação que causava o bug de envio.
 * - A saudação inicial é filtrada: ela existe no banco/UI, mas nunca
 *   vai como contexto para a IA.
 * - Apenas as últimas [NeviConfig.MAX_CONTEXT_MESSAGES] mensagens.
 */
object ChatContext {

    fun buildContext(history: List<Message>): List<Message> {
        val system = Message("system", NeviConfig.SYSTEM_PROMPT)
        val filtered = history
            .filter { it.content != NeviConfig.GREETING_TEXT }
            .filter { it.role == "user" || it.role == "assistant" }
            .takeLast(NeviConfig.MAX_CONTEXT_MESSAGES)
        return listOf(system) + filtered
    }

    fun buildRequest(history: List<Message>): ChatRequest =
        buildRequest(history, NeviConfig.GROQ_MODEL)

    /** Multi-provedores: o modelo é do provedor selecionado. */
    fun buildRequest(history: List<Message>, model: String): ChatRequest {
        return ChatRequest(
            model = model,
            messages = buildContext(history),
            max_tokens = NeviConfig.MAX_TOKENS
        )
    }

    fun buildTitleRequest(firstMessage: String): ChatRequest =
        buildTitleRequest(firstMessage, NeviConfig.GROQ_MODEL)

    fun buildTitleRequest(firstMessage: String, model: String): ChatRequest {
        val prompt = Message(
            "system",
            "Gere um título curto (máximo 4 palavras) para esta conversa baseada na mensagem do usuário. Responda APENAS com o título, sem aspas, sem pontos finais."
        )
        return ChatRequest(
            model = model,
            messages = listOf(prompt, Message("user", firstMessage)),
            max_tokens = NeviConfig.TITLE_MAX_TOKENS
        )
    }
}