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

    fun buildTitleRequest(firstMessage: String, provider: ProviderId, model: String): ChatRequest {
        val prompt = Message(
            "system",
            "Gere um título curto (máximo 4 palavras) para esta conversa baseada na mensagem do usuário. Responda APENAS com o título, sem aspas, sem pontos finais."
        )
        val useCompletion = provider.maxTokensField == "max_completion_tokens"
        // Teto folgado: modelos de raciocínio gastam tokens pensando.
        val cap = 256
        return ChatRequest(
            model = model,
            messages = listOf(prompt, Message("user", firstMessage)),
            max_tokens = if (useCompletion) null else cap,
            max_completion_tokens = if (useCompletion) cap else null,
            reasoning_effort = provider.reasoningEffort
        )
    }

    /** Validação da resposta antes de gravar (P8). */
    fun extractReply(response: ChatResponse): String? =
        response.choices?.firstOrNull()?.message?.content?.trim()?.takeIf { it.isNotBlank() }
}
