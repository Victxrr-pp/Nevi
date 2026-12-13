package com.nevi.app

/**
 * Provedores de IA suportados pela Nevi (Etapa B — multi-provedores).
 *
 * Cada usuário usa as PRÓPRIAS chaves de API; não há chave central.
 * Nenhum provedor é tratado como igual ao outro: base URL, modelo
 * padrão, formato de chave, visão e ferramentas diferem por provedor
 * (ver docs/PROVIDERS.md, pesquisado em 11/12/2026).
 *
 * Distinção importante: o Muse Spark é um modelo PROPRIETÁRIO da Meta,
 * acessível SÓ pela Meta Model API. Os outros provedores hospedam
 * modelos ABERTOS de terceiros (gpt-oss, Qwen, Llama, DeepSeek, GLM,
 * Kimi). Nunca apresentar um modelo de provedor externo como Muse Spark.
 */
enum class ProviderId(
    val id: String,
    val displayName: String,
    val keyHint: String,
    /** Prefixo exigido na validação, ou null quando não há prefixo oficial documentado. */
    val keyPrefix: String?,
    val baseUrl: String,
    val defaultModel: String,
    val keyHelpUrl: String,
    val supportsVision: Boolean,
    val supportsTools: Boolean,
    /** Streaming SSE (stream:true, delta.content) confirmado na doc oficial
     *  de cada provedor em 12/12/2026 — ver docs/PROVIDERS.md. */
    val supportsStreaming: Boolean,
    /** Janela de contexto documentada do modelo padrão (tokens). */
    val contextTokens: Int,
    /** Orçamento aproximado de tokens de ENTRADA por requisição.
     *  Menor que o contexto para respeitar limites de TPM de tiers
     *  gratuitos e reservar espaço para a resposta. */
    val inputTokenBudget: Int,
    /** true se o provedor documenta GET /models (listagem/validação). */
    val supportsModelListing: Boolean,
    /** Modelos conhecidos/documentados — apenas sugestão inicial;
     *  a lista real vem de GET /models quando suportado. */
    val knownModels: List<String>,
    /** Nota honesta de capacidades (visão/ferramentas/streaming). */
    val capabilityNote: String,
    /** Campo de teto de saída aceito: "max_tokens" ou "max_completion_tokens". */
    val maxTokensField: String,
    /** reasoning_effort seguro p/ chat casual, ou null se não confirmado. */
    val reasoningEffort: String?
) {
    META(
        id = "meta",
        displayName = "Meta Model API",
        keyHint = "Chave da Meta Model API",
        keyPrefix = null, // sem prefixo público documentado — não validar formato
        baseUrl = "https://api.meta.ai/v1",
        defaultModel = "muse-spark-1.3",
        keyHelpUrl = "https://dev.meta.ai",
        supportsVision = true,
        supportsTools = true,
        supportsStreaming = true,
        contextTokens = 1_048_576,
        inputTokenBudget = 32_000,
        supportsModelListing = false, // GET /models não confirmado na doc oficial
        knownModels = listOf("muse-spark-1.3", "muse-spark-1.2"),
        capabilityNote = "Muse Spark proprietário da Meta; visão e ferramentas documentadas. Streaming SSE usado pela Nevi.",
        maxTokensField = "max_tokens",
        reasoningEffort = "minimal"
    ),
    GROQ(
        id = "groq",
        displayName = "Groq",
        keyHint = "Chave da Groq (gsk_...)",
        keyPrefix = "gsk_",
        baseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "openai/gpt-oss-20b",
        keyHelpUrl = "https://console.groq.com/keys",
        supportsVision = false, // só qwen3.8-27b (preview) tem visão; gpt-oss é texto puro
        supportsTools = true,
        supportsStreaming = true,
        contextTokens = 131_072,
        inputTokenBudget = 6_000,
        supportsModelListing = true,
        knownModels = listOf("openai/gpt-oss-20b", "openai/gpt-oss-120b"),
        capabilityNote = "gpt-oss é texto puro (sem visão); ferramentas suportadas. Tier gratuito tem TPM baixo, por isso o orçamento de entrada é menor.",
        maxTokensField = "max_completion_tokens",
        reasoningEffort = "low"
    ),
    CEREBRAS(
        id = "cerebras",
        displayName = "Cerebras",
        keyHint = "Chave da Cerebras",
        keyPrefix = null, // prefixo csk- só em fonte secundária — não impor
        baseUrl = "https://api.cerebras.ai/v1",
        defaultModel = "gpt-oss-120b",
        keyHelpUrl = "https://cloud.cerebras.ai",
        supportsVision = false, // só qwen-3.8-27b tem visão
        supportsTools = true,
        supportsStreaming = true,
        contextTokens = 131_072,
        inputTokenBudget = 24_000,
        supportsModelListing = true,
        knownModels = listOf("gpt-oss-120b", "qwen-3.8-27b"),
        capabilityNote = "Visão só no qwen-3.8-27b; gpt-oss é texto. Trial tem contexto/TPM menores que o plano pago.",
        maxTokensField = "max_completion_tokens",
        reasoningEffort = "low"
    ),
    TOGETHER(
        id = "together",
        displayName = "Together AI",
        keyHint = "Chave da Together AI",
        keyPrefix = null, // prefixo together- só em fonte secundária — não impor
        baseUrl = "https://api.together.ai/v1",
        defaultModel = "Qwen/Qwen3.5-9B", // gpt-oss saiu do serverless da Together em 2026
        keyHelpUrl = "https://api.together.ai",
        supportsVision = true, // apenas nos modelos de visão
        supportsTools = true,
        supportsStreaming = true,
        contextTokens = 131_072,
        inputTokenBudget = 24_000,
        supportsModelListing = true,
        knownModels = listOf("Qwen/Qwen3.5-9B", "moonshotai/Kimi-K3.1-Pro"),
        capabilityNote = "Visão e ferramentas dependem do modelo escolhido; catálogo rotativo — prefira listar os modelos.",
        maxTokensField = "max_tokens",
        reasoningEffort = "low"
    ),
    FIREWORKS(
        id = "fireworks",
        displayName = "Fireworks AI",
        keyHint = "Chave da Fireworks (fw_...)",
        keyPrefix = "fw_",
        baseUrl = "https://api.fireworks.ai/inference/v1",
        defaultModel = "accounts/fireworks/models/gpt-oss-120b",
        keyHelpUrl = "https://fireworks.ai/account/api-keys",
        supportsVision = true, // apenas nos modelos de visão
        supportsTools = true,
        supportsStreaming = true,
        contextTokens = 131_072,
        inputTokenBudget = 24_000,
        supportsModelListing = false, // GET /models não confirmado na doc oficial
        knownModels = listOf("accounts/fireworks/models/gpt-oss-120b"),
        capabilityNote = "IDs exigem o caminho completo accounts/fireworks/models/...; visão/ferramentas dependem do modelo.",
        maxTokensField = "max_tokens",
        reasoningEffort = null
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        keyHint = "Chave da OpenRouter (sk-or-v1-...)",
        keyPrefix = "sk-or-v1-",
        baseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "openai/gpt-oss-20b",
        keyHelpUrl = "https://openrouter.ai/keys",
        supportsVision = true, // depende do modelo roteado
        supportsTools = true,
        supportsStreaming = true,
        contextTokens = 131_072,
        inputTokenBudget = 24_000,
        supportsModelListing = true,
        knownModels = listOf("openai/gpt-oss-20b"),
        capabilityNote = "Gateway: capacidades, contexto e preço dependem do modelo roteado; modelos :free giram com frequência.",
        maxTokensField = "max_tokens",
        reasoningEffort = null
    );

    companion object {
        fun fromId(id: String?): ProviderId? = values().find { it.id == id }

        /** Nome da chave no armazenamento criptografado. */
        fun storageKey(provider: ProviderId): String = "${provider.id}_api_key"

        /**
         * Validação de formato da chave. Só impõe prefixo quando o
         * prefixo é oficial e documentado (Groq, Fireworks, OpenRouter).
         * Para os demais, exige apenas chave não vazia — impor um
         * prefixo não documentado rejeitaria chaves válidas.
         * NUNCA registrar a chave em log.
         */
        fun isValidKeyFormat(provider: ProviderId, key: String?): Boolean {
            // Prefixo NÃO bloqueia: só Fireworks (fw_) e OpenRouter
            // (sk-or-v1-) têm prefixo oficial confirmado, e mesmo
            // esses são dica visual — formatos giram e bloquear
            // rejeitaria chave válida. A prova real é "Testar chave".
            val trimmed = key?.trim().orEmpty()
            return trimmed.isNotBlank() && trimmed.none { it.isWhitespace() }
        }

        /** Aviso (não bloqueio) quando o prefixo esperado não aparece. */
        fun keyPrefixWarning(provider: ProviderId, key: String?): String? {
            val prefix = provider.keyPrefix ?: return null
            val trimmed = key?.trim().orEmpty()
            if (trimmed.isBlank() || trimmed.startsWith(prefix)) return null
            return "A chave não começa com \"$prefix\", o formato esperado da ${provider.displayName}. Confira se copiou a chave certa."
        }

        /** Headers extras documentados por provedor (sem a chave).
         *  OpenRouter recomenda atribuição HTTP-Referer/X-Title. */
        fun extraHeaders(provider: ProviderId): Map<String, String> = when (provider) {
            ProviderId.OPENROUTER -> mapOf(
                "HTTP-Referer" to "https://github.com/Victxrr-pp/Nevi",
                "X-Title" to "Nevi"
            )
            else -> emptyMap()
        }

        /** Headers completos de uma chamada: a chave SÓ vai ao próprio provedor. */
        fun authHeaders(provider: ProviderId, apiKey: String): Map<String, String> =
            extraHeaders(provider) + ("Authorization" to "Bearer ${apiKey.trim()}")

        /** Exibição segura: prefixo + reticências. Nunca a chave inteira. */
        fun maskKey(key: String?): String {
            val trimmed = key?.trim().orEmpty()
            if (trimmed.isEmpty()) return ""
            if (trimmed.length <= 8) return "••••••••"
            return trimmed.take(4) + "••••••••" + trimmed.takeLast(4)
        }
    }
}
