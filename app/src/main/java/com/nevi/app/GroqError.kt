package com.nevi.app

/**
 * Erros da Groq/rede, separados das mensagens normais da Nevi.
 *
 * Decisão aprovada: erros NÃO são salvos como mensagens no banco e NÃO
 * vão como contexto para a Groq. Eles vivem apenas no estado
 * `errorState` do ViewModel e são mostrados na UI de forma diferenciada.
 * `technicalDetail` nunca deve conter a chave da API.
 */
enum class GroqErrorKind {
    MISSING_KEY,
    INVALID_KEY,
    RATE_LIMITED,
    SERVER_ERROR,
    NETWORK,
    EMPTY_RESPONSE,
    UNKNOWN
}

data class GroqError(
    val kind: GroqErrorKind,
    val userMessage: String,
    val retryAfterSeconds: Long? = null,
    val technicalDetail: String? = null
) {
    companion object {
        fun missingKey() = GroqError(
            kind = GroqErrorKind.MISSING_KEY,
            userMessage = "Você esqueceu de me dar a chave da API nas configurações."
        )

        fun fromHttpCode(code: Int, retryAfterHeader: String?, detail: String?): GroqError {
            val detailShort = detail?.take(200)
            return when (code) {
                401 -> GroqError(
                    kind = GroqErrorKind.INVALID_KEY,
                    userMessage = "Chave da Groq inválida. Confira a chave nas configurações.",
                    technicalDetail = detailShort
                )
                429 -> {
                    val retryAfter = retryAfterHeader?.toLongOrNull()?.coerceIn(0L, 120L)
                    GroqError(
                        kind = GroqErrorKind.RATE_LIMITED,
                        userMessage = if (retryAfter != null) {
                            "Limite de requisições da Groq atingido. Tente de novo em $retryAfter segundos."
                        } else {
                            "Limite de requisições da Groq atingido. Espere um pouco e tente de novo."
                        },
                        retryAfterSeconds = retryAfter,
                        technicalDetail = detailShort
                    )
                }
                in 500..599 -> GroqError(
                    kind = GroqErrorKind.SERVER_ERROR,
                    userMessage = "A nuvem me deixou no vácuo. Tenta de novo mais tarde.",
                    technicalDetail = detailShort
                )
                else -> GroqError(
                    kind = GroqErrorKind.UNKNOWN,
                    userMessage = "Erro da API: $code. Tenta de novo.",
                    technicalDetail = detailShort
                )
            }
        }

        fun network(detail: String?) = GroqError(
            kind = GroqErrorKind.NETWORK,
            userMessage = "Deu erro na conexão. A internet decidiu tirar um cochilo.",
            technicalDetail = detail?.take(200)
        )

        fun emptyResponse() = GroqError(
            kind = GroqErrorKind.EMPTY_RESPONSE,
            userMessage = "A nuvem me deixou no vácuo. Tenta de novo."
        )

        fun unknown(detail: String?) = GroqError(
            kind = GroqErrorKind.UNKNOWN,
            userMessage = "Deu erro na conexão. Tenta de novo.",
            technicalDetail = detail?.take(200)
        )
    }
}
