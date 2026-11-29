package com.nevi.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class ChatViewModel : ViewModel() {
    
    val messages = mutableStateListOf(
        Message("assistant", "Olá, eu sou o Nevi. Como posso ajudar você hoje?")
    )

    var isLoading = mutableStateOf(false)
        private set

    fun sendMessage(userText: String, context: Context) {
        if (userText.isBlank()) return
        
        val apiKey = KeyManager.getApiKey(context)?.trim()
        
        if (apiKey.isNullOrBlank()) {
            messages.add(Message("assistant", "Você esqueceu de me dar a chave da API nas configurações."))
            return
        }

        messages.add(Message("user", userText))
        isLoading.value = true

        viewModelScope.launch {
            try {
                val systemPrompt = Message("system", """
                    Você é o Nevi, uma IA pessoal sarcástica, engraçada e provocadora.
                    Fale em português. Seja ácido, use ironia e trate o usuário de forma próxima e debochada.
                    Não seja subserviente, seja um amigo petulante.
                """.trimIndent())
                
                val conversation = listOf(systemPrompt) + messages.dropLast(1)
                
                // MODELO ATUALIZADO PARA UM VÁLIDO NA GROQ
                val request = ChatRequest("openai/gpt-oss-20b", conversation)
                
                val response = RetrofitClient.service.chat(
                    auth = "Bearer $apiKey",
                    request = request
                )
                
                val reply = response.choices.firstOrNull()?.message
                if (reply != null) {
                    messages.add(reply)
                } else {
                    messages.add(Message("assistant", "A nuvem me deixou no vácuo. Tenta de novo."))
                }
            } catch (e: retrofit2.HttpException) {
                val errorBody = e.response()?.errorBody()?.string()
                messages.add(Message("assistant", "Erro da API: ${e.code()} - $errorBody"))
            } catch (e: Exception) {
                messages.add(Message("assistant", "Deu erro na conexão: ${e.message}"))
            } finally {
                isLoading.value = false
            }
        }
    }
}
