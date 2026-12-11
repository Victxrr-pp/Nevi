package com.nevi.app

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

data class Message(val role: String, val content: String)
data class ChatRequest(val model: String, val messages: List<Message>, val max_tokens: Int? = null)
data class Choice(val message: Message)
data class ChatResponse(val choices: List<Choice>)

interface GroqService {
    @POST("openai/v1/chat/completions")
    suspend fun chat(
        @Header("Authorization") auth: String,
        @Body request: ChatRequest
    ): ChatResponse
}

/**
 * Retry apenas para 429/5xx, com backoff e respeito ao Retry-After.
 * Não faz retry de erros de rede nem de 4xx (exceto 429).
 * O sleep é limitado: Retry-After é limitado a 30s aqui, backoff a 2s/4s.
 */
private class RetryInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var attempt = 0
        var lastResponse: Response? = null
        while (true) {
            val response = chain.proceed(chain.request())
            val code = response.code
            val retryable = code == 429 || code in 500..599
            if (!retryable || attempt >= NeviConfig.MAX_RETRIES) {
                return response
            }
            lastResponse?.close()
            lastResponse = response
            attempt++
            val retryAfter = response.header("Retry-After")?.toLongOrNull()
                ?.coerceIn(0L, 30L)
            val backoffMs = retryAfter?.let { it * 1000L }
                ?: (1000L shl (attempt - 1)).coerceAtMost(4000L)
            // Fecha o corpo antes de esperar, para liberar a conexão.
            response.close()
            Thread.sleep(backoffMs)
        }
    }
}

object RetrofitClient {
    val service: GroqService by lazy {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(NeviConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(NeviConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(NeviConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(RetryInterceptor())
            .build()
        Retrofit.Builder()
            .baseUrl("https://api.groq.com/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GroqService::class.java)
    }
}
