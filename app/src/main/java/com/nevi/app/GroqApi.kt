package com.nevi.app

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

data class Message(val role: String, val content: String)
data class ChatRequest(val model: String, val messages: List<Message>)
data class Choice(val message: Message)
data class ChatResponse(val choices: List<Choice>)

interface GroqService {
    @POST("openai/v1/chat/completions")
    suspend fun chat(
        @Header("Authorization") auth: String,
        @Body request: ChatRequest
    ): ChatResponse
}

object RetrofitClient {
    val service: GroqService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.groq.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GroqService::class.java)
    }
}