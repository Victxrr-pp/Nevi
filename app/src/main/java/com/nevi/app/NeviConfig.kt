package com.nevi.app

/**
 * Valores centralizados da Nevi (estabilização P0).
 *
 * Todos os limites de contexto/rede ficam aqui para poderem ser ajustados
 * num só lugar. Nenhum destes valores é segredo: a chave da Groq NÃO fica aqui.
 */
object NeviConfig {
    const val GROQ_MODEL = "openai/gpt-oss-20b"

    /** Janela de contexto: no máximo estas mensagens (sem contar o system prompt). */
    const val MAX_CONTEXT_MESSAGES = 20

    /** Teto de tokens da resposta da Groq. */
    const val MAX_TOKENS = 1024

    /** Teto de tokens para a geração do título do chat. */
    const val TITLE_MAX_TOKENS = 32

    const val CONNECT_TIMEOUT_SECONDS = 10L
    const val READ_TIMEOUT_SECONDS = 60L
    const val WRITE_TIMEOUT_SECONDS = 10L

    /** Retries apenas para 429/5xx, com backoff e respeito a Retry-After. */
    const val MAX_RETRIES = 2

    /** Saudação persistida uma única vez por conversa; NUNCA vai para a Groq. */
    const val GREETING_TEXT = "Olá, eu sou o Nevi. Como posso ajudar você hoje?"

    const val SYSTEM_PROMPT = """Você é o Nevi, uma IA pessoal sarcástica, engraçada e provocadora.
Fale em português. Seja ácido, use ironia e trate o usuário de forma próxima e debochada.
Não seja subserviente, seja um amigo petulante."""
}
