package com.nevi.app

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nevi.app.data.AppDatabase
import com.nevi.app.data.ConversationEntity
import com.nevi.app.data.MessageEntity
import kotlinx.coroutines.Job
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

    // Variável para controlar o "ouvinte" do banco de dados e evitar bugs
    private var messagesJob: Job? = null

    init {
        viewModelScope.launch {
            convDao.getAllConversations().collectLatest { entities ->
                conversations.clear()
                conversations.addAll(entities)
                
                // Só cria ou seleciona se não houver nenhum chat selecionado
                if (conversations.isEmpty()) {
                    createNewChat()
                } else if (currentChatId.value == null) {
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
        
        // CANCELA o ouvinte anterior para não haver conflito de mensagens
        messagesJob?.cancel() 
        
        messagesJob = viewModelScope.launch {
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

        val isFirstMessage = messages.none { it.role == "user" }

        viewModelScope.launch {
            msgDao.insertMessage(MessageEntity(conversationId = chatId, role = "user", content = userText))
            if (isFirstMessage) {
                generateChatTitle(chatId, userText, apiKey)
            }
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

    private fun generateChatTitle(chatId: Long, firstMessage: String, apiKey: String) {
        viewModelScope.launch {
            try {
                val prompt = Message("system", "Gere um título curto (máximo 4 palavras) para esta conversa baseada na mensagem do usuário. Responda APENAS com o título, sem aspas, sem pontos finais.")
                val userMsg = Message("user", firstMessage)
                val request = ChatRequest("openai/gpt-oss-20b", listOf(prompt, userMsg))
                
                val response = RetrofitClient.service.chat("Bearer $apiKey", request)
                val title = response.choices.firstOrNull()?.message?.content?.trim()
                
                if (!title.isNullOrBlank()) {
                    convDao.updateTitle(chatId, title)
                }
            } catch (e: Exception) {
                // Se falhar, mantém "Novo Chat"
            }
        }
    }
}