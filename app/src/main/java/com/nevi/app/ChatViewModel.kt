package com.nevi.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class ChatViewModel : ViewModel() {
    
    // Histórico de mensagens (a mensagem inicial agora é amigável)
    val messages = mutableStateListOf(
        Message("assistant", "Olá, eu sou o Nevi. Como posso ajudar você hoje?")
    )

    var isLoading = mutableStateOf(false)
        private set

    fun sendMessage(userText: String, context: Context) {
        if (userText.isBlank()) return
        
        // Pega a chave e remove espaços em branco acidentais
        val apiKey = KeyManager.getApiKey(context)?.trim()
        
        if (apiKey.isNullOrBlank()) {
            messages.add(Message("assistant", "Você esqueceu de me dar a chave da API nas configurações (engrenagem no topo). Sem ela, eu sou só uma esfera brilhante e muda."))
            return
        }

        messages.add(Message("user", userText))
        isLoading.value = true

        viewModelScope.launch {
            try {
                // A personalidade continua sarcástica por trás das cenas
                val systemPrompt = Message("system", """
                    Você é o Nevi, uma IA pessoal sarcástica, engraçada e provocadora.
                    Fale em português. Seja ácido, use ironia e trate o usuário de forma próxima e debochada.
                    Não seja subserviente, seja um amigo petulante.
                """.trimIndent())
                
                val conversation = listOf(systemPrompt) + messages.dropLast(1)
                
                // MODELO ATUALIZADO E VÁLIDO NA GROQ
                val request = ChatRequest("llama-3.1-8b-instant", conversation)
                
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
                // Captura o erro exato da API (vai aparecer no chat)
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
