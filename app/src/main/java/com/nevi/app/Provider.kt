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
    val supportsTools: Boolean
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
        supportsTools = true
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
        supportsTools = true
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
        supportsTools = true
    ),
    TOGETHER(
        id = "together",
        displayName = "Together AI",
        keyHint = "Chave da Together AI",
        keyPrefix = null, // prefixo together- só em fonte secundária — não impor
        baseUrl = "https://api.together.ai/v1",
        defaultModel = "openai/gpt-oss-120b",
        keyHelpUrl = "https://api.together.ai",
        supportsVision = true, // apenas nos modelos de visão
        supportsTools = true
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
        supportsTools = true
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        keyHint = "Chave da OpenRouter (sk-or-v1-...)",
        keyPrefix = "sk-or-v1-",
        baseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "openai/gpt-oss-120b",
        keyHelpUrl = "https://openrouter.ai/keys",
        supportsVision = true, // depende do modelo roteado
        supportsTools = true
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
            val trimmed = key?.trim().orEmpty()
            if (trimmed.isBlank()) return false
            val prefix = provider.keyPrefix ?: return true
            return trimmed.startsWith(prefix)
        }

        /** Exibição segura: prefixo + reticências. Nunca a chave inteira. */
        fun maskKey(key: String?): String {
            val trimmed = key?.trim().orEmpty()
            if (trimmed.isEmpty()) return ""
            if (trimmed.length <= 8) return "••••••••"
            return trimmed.take(4) + "••••••••" + trimmed.takeLast(4)
        }
    }
}
