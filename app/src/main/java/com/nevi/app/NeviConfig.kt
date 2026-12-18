package com.nevi.app

/**
 * Valores centralizados da Nevi (estabilização P0).
 *
 * Todos os limites de contexto/rede ficam aqui para poderem ser ajustados
 * num só lugar. Nenhum destes valores é segredo: nenhuma chave de API fica aqui.
 */
object NeviConfig {
    /** Janela de contexto: no máximo estas mensagens (sem contar o system prompt). */
    const val MAX_CONTEXT_MESSAGES = 20

    /** Teto de tokens da resposta (inclui reasoning onde aplicável). */
    const val MAX_TOKENS = 1024

    /** Teto de tokens para a geração do título do chat. */
    const val TITLE_MAX_TOKENS = 32

    const val CONNECT_TIMEOUT_SECONDS = 10L
    const val READ_TIMEOUT_SECONDS = 60L
    const val WRITE_TIMEOUT_SECONDS = 10L

    /** Retry por provedor (429/5xx). Conservador: POST não é idempotente. */
    const val MAX_RETRIES = 1

    /** Espera máxima de um retry; Retry-After maior que isso não dorme. */
    const val MAX_RETRY_WAIT_SECONDS = 5L

    /** Orçamento total de provedores tentados por envio (com consentimento). */
    const val MAX_PROVIDER_ATTEMPTS = 3

    /** Prazo total de um envio somando tentativas, em segundos. */
    const val SEND_DEADLINE_SECONDS = 90L

    /** Título provisório de conversa nova; a geração automática só o substitui. */
    const val DEFAULT_CHAT_TITLE = "Novo Chat"

    /** Saudação persistida uma única vez por conversa; NUNCA vai para nenhum provedor. */
    const val GREETING_TEXT =
        "Oi, eu sou a Nevi! Que bom te ver por aqui. Me conta: o que você quer conversar, resolver ou inventar hoje?"

    /** Saudação antiga, já persistida em conversas existentes; também nunca vai ao provedor. */
    const val LEGACY_GREETING_TEXT = "Olá, eu sou o Nevi. Como posso ajudar você hoje?"
}
