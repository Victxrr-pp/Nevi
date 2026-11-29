package com.nevi.app

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nevi.app.data.AppDatabase
import com.nevi.app.data.MessageEntity
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    
    private val db = AppDatabase.getDatabase(application)
    private val dao = db.messageDao()

    // Lista que a tela observa
    val messages = mutableStateListOf<Message>()
    var isLoading = mutableStateOf(false)
        private set

    init {
        // Carrega o histórico do banco assim que o app abre
        viewModelScope.launch {
            dao.getAllMessages().collectLatest { entities ->
                messages.clear()
                if (entities.isEmpty()) {
                    // Se for a primeira vez, adiciona a saudação (mas não salva no banco ainda)
                    messages.add(Message("assistant", "Olá, eu sou o Nevi. Como posso ajudar você hoje?"))
                } else {
                    // Mapeia as entidades do banco para o modelo da UI
                    messages.addAll(entities.map { Message(it.role, it.content) })
                }
            }
        }
    }

    fun sendMessage(userText: String, context: android.content.Context) {
        if (userText.isBlank()) return
        
        val apiKey = KeyManager.getApiKey(context)?.trim()
        if (apiKey.isNullOrBlank()) {
            messages.add(Message("assistant", "Você esqueceu de me dar a chave da API nas configurações."))
            return
        }

        val userEntity = MessageEntity(role = "user", content = userText)
        
        // Salva a mensagem do usuário no banco
        viewModelScope.launch {
            dao.insertMessage(userEntity)
        }
        
        isLoading.value = true

        viewModelScope.launch {
            try {
                val systemPrompt = Message("system", """
                    Você é o Nevi, uma IA pessoal sarcástica, engraçada e provocadora.
                    Fale em português. Seja ácido, use ironia e trate o usuário de forma próxima e debochada.
                    Não seja subserviente, seja um amigo petulante.
                """.trimIndent())
                
                // Pega o histórico atual da memória + a nova mensagem
                val conversation = listOf(systemPrompt) + messages + Message("user", userText)
                val request = ChatRequest("openai/gpt-oss-20b", conversation)
                
                val response = RetrofitClient.service.chat(
                    auth = "Bearer $apiKey",
                    request = request
                )
                
                val reply = response.choices.firstOrNull()?.message
                if (reply != null) {
                    // Salva a resposta da IA no banco
                    dao.insertMessage(MessageEntity(role = "assistant", content = reply.content))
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
