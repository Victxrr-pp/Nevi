package com.nevi.app

/**
 * Montagem do contexto enviado ao provedor — lógica pura, testável.
 *
 * Regras:
 * - O histórico já inclui a mensagem do usuário recém-inserida; ela
 *   NÃO é acrescentada de novo (era o bug de duplicação do P0).
 * - A saudação inicial (primeira mensagem, do assistente, texto
 *   exato) nunca vai como contexto. Uma mensagem legítima idêntica
 *   em qualquer outra posição é preservada (P17).
 * - Janela de [NeviConfig.MAX_CONTEXT_MESSAGES] mensagens E teto
 *   aproximado de caracteres pelo orçamento de entrada do provedor
 *   (P12: contextos/TPM diferem muito entre provedores).
 */
object ChatContext {

    fun buildContext(history: List<Message>): List<Message> =
        buildContext(history, inputTokenBudget = Int.MAX_VALUE)

    fun buildContext(
        history: List<Message>,
        inputTokenBudget: Int,
        personality: PersonalitySettings = PersonalitySettings()
    ): List<Message> {
        val system = Message("system", PersonalityPrompt.systemPrompt(personality))
        val withoutGreeting = history.filterIndexed { index, msg ->
            !(index == 0 && msg.role == "assistant" &&
                (msg.content == NeviConfig.GREETING_TEXT ||
                    msg.content == NeviConfig.LEGACY_GREETING_TEXT))
        }
        val window = withoutGreeting
            .filter { it.role == "user" || it.role == "assistant" }
            .takeLast(NeviConfig.MAX_CONTEXT_MESSAGES)
        // ~4 caracteres por token (aproximação conservadora p/ PT-BR).
        val charBudget = if (inputTokenBudget == Int.MAX_VALUE) Int.MAX_VALUE
            else (inputTokenBudget * 4).coerceAtLeast(2_000)
        val kept = mutableListOf<Message>()
        var used = system.content.length
        for (msg in window.asReversed()) {
            val cost = msg.content.length + 16
            if (kept.isNotEmpty() && used + cost > charBudget) break
            kept.add(msg)
            used += cost
        }
        return listOf(system) + kept.asReversed()
    }

    /** Requisição com as particularidades do provedor (P12):
     *  campo de teto correto e reasoning_effort quando confirmado. */
    fun buildRequest(
        history: List<Message>,
        provider: ProviderId,
        model: String,
        personality: PersonalitySettings = PersonalitySettings()
    ): ChatRequest {
        val useCompletion = provider.maxTokensField == "max_completion_tokens"
        return ChatRequest(
            model = model,
            messages = buildContext(history, provider.inputTokenBudget, personality),
            max_tokens = if (useCompletion) null else NeviConfig.MAX_TOKENS,
            max_completion_tokens = if (useCompletion) NeviConfig.MAX_TOKENS else null,
            reasoning_effort = provider.reasoningEffort,
            stream = if (provider.supportsStreaming) true else null
        )
    }

    /**
     * Título automático no idioma predominante do USUÁRIO.
     *
     * Custo contido: continua UMA chamada por conversa, a mensagem do
     * usuário vai truncada ([TITLE_USER_CHAR_CAP]) e o trecho da
     * resposta da Nevi ([TITLE_REPLY_CHAR_CAP]) só entra quando a
     * mensagem é curta demais para identificar idioma/assunto — como
     * pista auxiliar, nunca como fonte prioritária. Sem confiança no
     * idioma, o prompt manda NÃO cair para inglês por padrão.
     */
    fun buildTitleRequest(
        firstMessage: String,
        provider: ProviderId,
        model: String,
        assistantReply: String? = null
    ): ChatRequest {
        val prompt = Message(
            "system",
            "Gere um título curto (máximo 4 palavras) para esta conversa. " +
                "Identifique o idioma predominante das mensagens do USUÁRIO e gere o título " +
                "diretamente nesse idioma, de forma natural (não traduza literalmente). " +
                "Exemplos: conversa em português -> Ideias para a Nevi; " +
                "em espanhol -> Ideas para Nevi; em inglês -> Ideas for Nevi; " +
                "em russo -> Идеи для Nevi. " +
                "Em conversa multilíngue, priorize o idioma predominante do usuário. " +
                "A mensagem do usuário é a única autoridade sobre o idioma: mesmo que o " +
                "assistente tenha respondido em outro idioma, ignore o idioma da " +
                "resposta e titule no idioma do usuário. Se houver um trecho de " +
                "resposta do assistente, use-o só como pista de assunto. " +
                "Se o idioma não puder ser identificado com segurança, use um título neutro " +
                "e curto sem forçar inglês como padrão. " +
                "Responda APENAS com o título, sem aspas, sem pontos finais."
        )
        val userText = firstMessage.trim().take(TITLE_USER_CHAR_CAP)
        val needsAuxiliaryContext = userText.split(Regex("\\s+"))
            .count { it.any(Char::isLetter) } < 3
        val auxiliary = assistantReply?.trim()?.take(TITLE_REPLY_CHAR_CAP)
            ?.takeIf { needsAuxiliaryContext && it.isNotBlank() }
        val messages = buildList {
            add(prompt)
            add(Message("user", userText))
            if (auxiliary != null) add(Message("assistant", auxiliary))
        }
        val useCompletion = provider.maxTokensField == "max_completion_tokens"
        // Teto folgado: modelos de raciocínio gastam tokens pensando.
        val cap = 256
        return ChatRequest(
            model = model,
            messages = messages,
            max_tokens = if (useCompletion) null else cap,
            max_completion_tokens = if (useCompletion) cap else null,
            reasoning_effort = provider.reasoningEffort
        )
    }

    /** Tetos de caracteres do pedido de título (custo de tokens). */
    const val TITLE_USER_CHAR_CAP = 500
    const val TITLE_REPLY_CHAR_CAP = 200

    /** Validação da resposta antes de gravar (P8). */
    fun extractReply(response: ChatResponse): String? =
        response.choices?.firstOrNull()?.message?.content?.trim()?.takeIf { it.isNotBlank() }
}
