package com.nevi.app

import okhttp3.Interceptor
import okhttp3.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HeaderMap
import retrofit2.http.POST
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class Message(val role: String, val content: String)

/**
 * Requisição OpenAI-compatível. `max_tokens` é o parâmetro aceito
 * pelos seis provedores para os modelos de chat usados aqui;
 * `max_completion_tokens` fica disponível para modelos que o exijam
 * (nunca os dois ao mesmo tempo — ver ChatContext.buildRequest).
 * Campos nulos são omitidos pelo Gson.
 */
data class ChatRequest(
    val model: String,
    val messages: List<Message>,
    val max_tokens: Int? = null,
    val max_completion_tokens: Int? = null,
    val reasoning_effort: String? = null,
    /** true = SSE token a token (Etapa A.1); nulo é omitido pelo Gson. */
    val stream: Boolean? = null
)

/** Resposta pode vir com choices/message/content nulos (modelos de
 *  raciocínio, erros mascarados) — Gson não respeita nulidade do
 *  Kotlin, por isso tudo aqui é anulável e validado antes de gravar. */
data class Choice(val message: Message?)
data class ChatResponse(val choices: List<Choice>?)

data class ModelInfo(val id: String?)
data class ModelListResponse(val data: List<ModelInfo>?)

/**
 * Serviço OpenAI-compatível — o MESMO contrato serve os 6 provedores
 * (Meta, Groq, Cerebras, Together, Fireworks, OpenRouter):
 * `POST chat/completions` e `GET models`, com baseUrl, headers e
 * modelo por provedor. Ver docs/PROVIDERS.md e AiProviderClient.kt.
 * A chave vai no header Authorization montado por
 * [ProviderId.authHeaders] — sempre a chave do próprio provedor.
 */
interface AiChatService {
    @POST("chat/completions")
    suspend fun chat(
        @HeaderMap headers: Map<String, String>,
        @Body request: ChatRequest
    ): ChatResponse

    @GET("models")
    suspend fun listModels(
        @HeaderMap headers: Map<String, String>
    ): ModelListResponse
}

/** Compatibilidade de nome com o código P0. */
typealias GroqService = AiChatService

/**
 * Retry conservador (P14): no máximo [NeviConfig.MAX_RETRIES] retry
 * por provedor, só em 429/5xx, espera limitada a
 * [NeviConfig.MAX_RETRY_WAIT_SECONDS]s. Se o Retry-After pedir uma
 * espera maior, NÃO dorme: devolve a resposta para o erro/fallback
 * (com consentimento) decidir. Cancelável: verifica isCanceled
 * durante a espera. POST não é idempotente — retry em 5xx pode, em
 * tese, duplicar cobrança se o servidor processou e falhou depois;
 * por isso o orçamento total de tentativas é pequeno e centralizado.
 */
internal class RetryInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var attempt = 0
        while (true) {
            val response = chain.proceed(chain.request())
            val code = response.code
            val retryable = code == 429 || code in 500..599
            if (!retryable || attempt >= NeviConfig.MAX_RETRIES || chain.call().isCanceled()) {
                return response
            }
            val waitSeconds = retryAfterSeconds(response.header("Retry-After"))
            if (waitSeconds != null && waitSeconds > NeviConfig.MAX_RETRY_WAIT_SECONDS) {
                return response
            }
            attempt++
            val backoffMs = waitSeconds?.let { it * 1000L }
                ?: (1000L shl (attempt - 1)).coerceAtMost(4000L)
            response.close()
            if (!sleepCancellable(chain, backoffMs)) {
                return chain.proceed(chain.request())
            }
        }
    }

    private fun sleepCancellable(chain: Interceptor.Chain, totalMs: Long): Boolean {
        var slept = 0L
        while (slept < totalMs) {
            if (chain.call().isCanceled()) return false
            val step = minOf(100L, totalMs - slept)
            Thread.sleep(step)
            slept += step
        }
        return !chain.call().isCanceled()
    }

    companion object {
        /** Retry-After em segundos ou data HTTP (RFC 9110). */
        fun retryAfterSeconds(
            header: String?,
            nowEpochSeconds: Long = System.currentTimeMillis() / 1000
        ): Long? {
            val value = header?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            value.toLongOrNull()?.let { return it.coerceAtLeast(0L) }
            return try {
                val when_ = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME)
                (when_.toEpochSecond() - nowEpochSeconds).coerceAtLeast(0L)
            } catch (_: Exception) {
                null
            }
        }
    }
}
