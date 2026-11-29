package com.nevi.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class ChatViewModel : ViewModel() {
    // Histórico de mensagens na tela
    val messages = mutableStateListOf(
        Message("assistant", "Olá, eu sou o Nevi. Como posso te provocar hoje?")
    )

    var isLoading = mutableStateOf(false)
        private set

    fun sendMessage(userText: String, context: Context) {
        if (userText.isBlank()) return
        
        // Verifica se o usuário já configurou a chave
        val apiKey = KeyManager.getApiKey(context)
        if (apiKey.isNullOrBlank()) {
            messages.add(Message("assistant", "Você esqueceu de me dar a chave da API nas configurações (a engrenagem no topo). Sem ela, eu sou só uma esfera brilhante e muda."))
            return
        }

        messages.add(Message("user", userText))
        isLoading.value = true

        viewModelScope.launch {
            try {
                // Prompt de Sistema: A alma sarcástica do Nevi
                val systemPrompt = Message("system", """
                    Você é o Nevi, uma IA pessoal sarcástica, engraçada e provocadora.
                    Fale em português. Seja ácido, use ironia e trate o usuário de forma próxima e debochada.
                    Não seja subserviente, seja um amigo petulante e zoeiro.
                """.trimIndent())
                
                // Monta o histórico da conversa
                val conversation = listOf(systemPrompt) + messages.dropLast(1)
                val request = ChatRequest("llama3-70b-8192", conversation)
                
                // Faz a chamada na API da Groq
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
            } catch (e: Exception) {
                messages.add(Message("assistant", "Deu erro na conexão: ${e.message}"))
            } finally {
                isLoading.value = false
            }
        }
    }
}