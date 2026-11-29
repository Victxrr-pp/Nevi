package com.nevi.app

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nevi.app.data.AppDatabase
import com.nevi.app.data.ConversationEntity
import com.nevi.app.data.MessageEntity
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    
    private val db = AppDatabase.getDatabase(application)
    private val msgDao = db.messageDao()
    private val convDao = db.conversationDao()

    val messages = mutableStateListOf<Message>()
    val conversations = mutableStateListOf<ConversationEntity>()
    
    var currentChatId = mutableStateOf<Long?>(null)
        private set
        
    var isLoading = mutableStateOf(false)
        private set

    init {
        // Carrega a lista de conversas
        viewModelScope.launch {
            convDao.getAllConversations().collectLatest { entities ->
                conversations.clear()
                conversations.addAll(entities)
                
                // Se não tem nenhum chat, cria um novo
                if (conversations.isEmpty()) {
                    createNewChat()
                } else if (currentChatId.value == null) {
                    // Se já tem chats mas nenhum selecionado, seleciona o primeiro
                    selectChat(conversations.first().id)
                }
            }
        }
    }

    fun createNewChat() {
        viewModelScope.launch {
            val newChatId = convDao.insertConversation(ConversationEntity(title = "Novo Chat"))
            selectChat(newChatId)
        }
    }

    fun selectChat(chatId: Long) {
        currentChatId.value = chatId
        viewModelScope.launch {
            msgDao.getMessagesForConversation(chatId).collectLatest { entities ->
                messages.clear()
                if (entities.isEmpty()) {
                    messages.add(Message("assistant", "Olá, eu sou o Nevi. Como posso ajudar você hoje?"))
                } else {
                    messages.addAll(entities.map { Message(it.role, it.content) })
                }
            }
        }
    }

    fun clearAllMemory() {
        viewModelScope.launch {
            msgDao.clearAll()
            convDao.deleteAllConversations()
            currentChatId.value = null
            createNewChat()
        }
    }

    fun sendMessage(userText: String, context: android.content.Context) {
        val chatId = currentChatId.value ?: return
        if (userText.isBlank()) return
        
        val apiKey = KeyManager.getApiKey(context)?.trim()
        if (apiKey.isNullOrBlank()) {
            messages.add(Message("assistant", "Você esqueceu de me dar a chave da API nas configurações."))
            return
        }

        // Salva sua mensagem
        viewModelScope.launch {
            msgDao.insertMessage(MessageEntity(conversationId = chatId, role = "user", content = userText))
        }
        
        isLoading.value = true

        viewModelScope.launch {
            try {
                val systemPrompt = Message("system", """
                    Você é o Nevi, uma IA pessoal sarcástica, engraçada e provocadora.
                    Fale em português. Seja ácido, use ironia e trate o usuário de forma próxima e debochada.
                    Não seja subserviente, seja um amigo petulante.
                """.trimIndent())
                
                val conversation = listOf(systemPrompt) + messages + Message("user", userText)
                val request = ChatRequest("openai/gpt-oss-20b", conversation)
                
                val response = RetrofitClient.service.chat(
                    auth = "Bearer $apiKey",
                    request = request
                )
                
                val reply = response.choices.firstOrNull()?.message
                if (reply != null) {
                    // Salva a resposta da IA
                    msgDao.insertMessage(MessageEntity(conversationId = chatId, role = "assistant", content = reply.content))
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