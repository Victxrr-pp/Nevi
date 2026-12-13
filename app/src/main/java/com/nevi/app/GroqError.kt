package com.nevi.app

/**
 * Erros de provedor/rede, separados das mensagens normais da Nevi.
 * Erros NÃO são salvos como mensagens e NÃO vão como contexto.
 * `technicalDetail` nunca contém a chave; é exibido só como detalhe
 * opcional na UI (P13). Mensagens nomeiam o provedor certo.
 */
enum class ProviderErrorKind {
    MISSING_KEY,
    VAULT_CORRUPT,
    VAULT_UNAVAILABLE,
    INVALID_KEY,
    RATE_LIMITED,
    SERVER_ERROR,
    NETWORK,
    EMPTY_RESPONSE,
    MODEL_ERROR,
    UNKNOWN
}

data class ProviderError(
    val kind: ProviderErrorKind,
    val userMessage: String,
    val provider: ProviderId? = null,
    val retryAfterSeconds: Long? = null,
    val technicalDetail: String? = null
) {
    /** Fallback (com consentimento) só faz sentido em falha transitória
     *  ou de credencial daquele provedor — não em erro de requisição. */
    val allowsFallback: Boolean
        get() = kind in setOf(
            ProviderErrorKind.INVALID_KEY,
            ProviderErrorKind.RATE_LIMITED,
            ProviderErrorKind.SERVER_ERROR,
            ProviderErrorKind.NETWORK,
            ProviderErrorKind.EMPTY_RESPONSE,
            ProviderErrorKind.MISSING_KEY
        )

    companion object {
        fun missingKey(provider: ProviderId) = ProviderError(
            kind = ProviderErrorKind.MISSING_KEY,
            provider = provider,
            userMessage = "Você esqueceu de me dar a chave da ${provider.displayName} nas configurações."
        )

        fun vaultCorrupt() = ProviderError(
            kind = ProviderErrorKind.VAULT_CORRUPT,
            userMessage = "O cofre de chaves está corrompido e não pôde ser aberto. Vá em Configurações para recriá-lo — suas conversas não são apagadas."
        )

        fun vaultUnavailable() = ProviderError(
            kind = ProviderErrorKind.VAULT_UNAVAILABLE,
            userMessage = "O cofre de chaves está indisponível agora (aparelho bloqueado ou Keystore indisponível). Desbloqueie o aparelho e tente de novo."
        )

        fun fromHttpCode(
            provider: ProviderId,
            code: Int,
            retryAfterHeader: String?,
            detail: String?
        ): ProviderError {
            val detailShort = detail?.take(200)
            val name = provider.displayName
            return when (code) {
                401, 403 -> ProviderError(
                    kind = ProviderErrorKind.INVALID_KEY,
                    provider = provider,
                    userMessage = "Chave da $name recusada (HTTP $code). Confira a chave nas configurações.",
                    technicalDetail = detailShort
                )
                402 -> ProviderError(
                    kind = ProviderErrorKind.INVALID_KEY,
                    provider = provider,
                    userMessage = "A $name recusou por créditos/pagamento (HTTP 402). Confira seu saldo na conta do provedor.",
                    technicalDetail = detailShort
                )
                404 -> ProviderError(
                    kind = ProviderErrorKind.MODEL_ERROR,
                    provider = provider,
                    userMessage = "Modelo não encontrado na $name (HTTP 404). Ele pode ter sido aposentado — liste os modelos em Configurações e escolha outro.",
                    technicalDetail = detailShort
                )
                429 -> {
                    val retryAfter = RetryInterceptor.retryAfterSeconds(retryAfterHeader)
                        ?.coerceIn(0L, 3600L)
                    ProviderError(
                        kind = ProviderErrorKind.RATE_LIMITED,
                        provider = provider,
                        userMessage = if (retryAfter != null) {
                            "Limite de requisições da $name atingido. Tente de novo em $retryAfter segundos."
                        } else {
                            "Limite de requisições da $name atingido. Espere um pouco e tente de novo."
                        },
                        retryAfterSeconds = retryAfter,
                        technicalDetail = detailShort
                    )
                }
                in 500..599 -> ProviderError(
                    kind = ProviderErrorKind.SERVER_ERROR,
                    provider = provider,
                    userMessage = "A $name deixou a gente no vácuo (HTTP $code). Tenta de novo mais tarde.",
                    technicalDetail = detailShort
                )
                else -> ProviderError(
                    kind = ProviderErrorKind.UNKNOWN,
                    provider = provider,
                    userMessage = "Erro da $name: HTTP $code. Tenta de novo.",
                    technicalDetail = detailShort
                )
            }
        }

        fun network(provider: ProviderId, detail: String?) = ProviderError(
            kind = ProviderErrorKind.NETWORK,
            provider = provider,
            userMessage = "Deu erro na conexão com a ${provider.displayName}. A internet decidiu tirar um cochilo.",
            technicalDetail = detail?.take(200)
        )

        fun emptyResponse(provider: ProviderId) = ProviderError(
            kind = ProviderErrorKind.EMPTY_RESPONSE,
            provider = provider,
            userMessage = "A ${provider.displayName} respondeu vazio (pode ser o teto de tokens gasto no raciocínio). Tenta de novo."
        )

        /** Stream interrompido depois do 1º token: o parcial é salvo
         *  marcado como incompleto, nunca fingido como completo. */
        fun interrupted(provider: ProviderId, detail: String?) = ProviderError(
            kind = ProviderErrorKind.NETWORK,
            provider = provider,
            userMessage = "A resposta da ${provider.displayName} foi interrompida no meio. " +
                "O trecho recebido foi salvo como parcial.",
            technicalDetail = detail?.take(200)
        )

        fun unknown(provider: ProviderId?, detail: String?) = ProviderError(
            kind = ProviderErrorKind.UNKNOWN,
            provider = provider,
            userMessage = "Deu erro inesperado. Tenta de novo.",
            technicalDetail = detail?.take(200)
        )
    }
}

/** Compatibilidade de nome com testes/código P0. */
typealias GroqError = ProviderError
typealias GroqErrorKind = ProviderErrorKind
