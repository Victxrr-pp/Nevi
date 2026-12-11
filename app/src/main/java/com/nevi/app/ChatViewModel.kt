package com.nevi.app

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nevi.app.data.AppDatabase
import com.nevi.app.data.ConversationEntity
import com.nevi.app.data.MessageEntity
import androidx.room.withTransaction
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

/** Mensagem da UI, com id estável do banco (usado como key no LazyColumn). */
data class UiMessage(val id: Long, val role: String, val content: String)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val msgDao = db.messageDao()
    private val convDao = db.conversationDao()

    val messages = mutableStateListOf<UiMessage>()
    val conversations = mutableStateListOf<ConversationEntity>()

    var currentChatId = mutableStateOf<Long?>(null)
        private set

    var isLoading = mutableStateOf(false)
        private set

    /** Erro separado das mensagens: não é persistido, não vai para a Groq. */
    var errorState = mutableStateOf<GroqError?>(null)
        private set

    fun dismissError() {
        errorState.value = null
    }

    // Variável para controlar o "ouvinte" do banco de dados e evitar bugs
    private var messagesJob: Job? = null

    /** Chats que já receberam a saudação nesta sessão (evita duplicar). */
    private val greetingSeeded = mutableSetOf<Long>()

    init {
        // Migração da chave Groq antiga (texto puro) para o cofre
        // criptografado — valida antes de apagar a antiga, nunca
        // apaga o histórico. Idempotente e sem bloquear o chat.
        viewModelScope.launch {
            KeyManager.ensureMigrated(application)
        }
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

    private suspend fun createChatWithGreeting(): Long {
        val newChatId = convDao.insertConversation(ConversationEntity(title = "Novo Chat"))
        msgDao.insertMessage(
            MessageEntity(
                conversationId = newChatId,
                role = "assistant",
                content = NeviConfig.GREETING_TEXT
            )
        )
        greetingSeeded.add(newChatId)
        return newChatId
    }

    fun createNewChat() {
        viewModelScope.launch {
            val newChatId = createChatWithGreeting()
            selectChat(newChatId)
        }
    }

    fun selectChat(chatId: Long) {
        currentChatId.value = chatId
        errorState.value = null

        // CANCELA o ouvinte anterior para não haver conflito de mensagens
        messagesJob?.cancel()

        messagesJob = viewModelScope.launch {
            msgDao.getMessagesForConversation(chatId).collectLatest { entities ->
                messages.clear()
                if (entities.isEmpty()) {
                    // Conversa legada sem mensagens: persiste a saudação 1x.
                    // A saudação nunca é apenas em memória.
                    if (greetingSeeded.add(chatId)) {
                        msgDao.insertMessage(
                            MessageEntity(
                                conversationId = chatId,
                                role = "assistant",
                                content = NeviConfig.GREETING_TEXT
                            )
                        )
                    }
                } else {
                    messages.addAll(entities.map { UiMessage(it.id, it.role, it.content) })
                }
            }
        }
    }

    fun clearAllMemory() {
        viewModelScope.launch {
            // Limpeza numa única transação: ou apaga tudo, ou nada.
            db.withTransaction {
                msgDao.clearAll()
                convDao.deleteAllConversations()
            }
            greetingSeeded.clear()
            errorState.value = null
            currentChatId.value = null
            val newChatId = createChatWithGreeting()
            selectChat(newChatId)
        }
    }

    /** Apaga uma conversa; as mensagens vão junto (FK CASCADE, v3). */
    fun deleteConversation(chatId: Long) {
        viewModelScope.launch {
            val wasCurrent = currentChatId.value == chatId
            convDao.deleteConversationById(chatId)
            greetingSeeded.remove(chatId)
            if (wasCurrent) {
                currentChatId.value = null
                val remaining = conversations.firstOrNull()
                if (remaining != null) selectChat(remaining.id)
                else createNewChat()
            }
        }
    }

    /**
     * Envio em UMA única corrotina sequencial (item 1):
     * 1) valida a chave, 2) insere a mensagem do usuário e AGUARDA,
     * 3) lê um snapshot determinístico do banco, 4) monta o contexto
     * a partir desse snapshot (sem acrescentar a mensagem de novo),
     * 5) chama a Groq, 6) insere a resposta.
     * Erros vão para errorState, nunca para `messages` e nunca para a Groq.
     */
    fun sendMessage(userText: String, context: android.content.Context) {
        val chatId = currentChatId.value ?: return
        if (userText.isBlank()) return

        viewModelScope.launch {
            isLoading.value = true
            try {
                // Provedor selecionado (padrão: Groq). A chave vem do
                // cofre criptografado (DataStore+Tink); suspend.
                val selectedProvider = ProviderManager.getSelectedProvider(context)
                val apiKey = KeyManager.getApiKey(context, selectedProvider)?.trim()
                if (apiKey.isNullOrBlank()) {
                    errorState.value = GroqError.missingKey()
                    return@launch
                }
                errorState.value = null

                // 1) Insere e aguarda — nada de launch concorrente.
                msgDao.insertMessage(
                    MessageEntity(conversationId = chatId, role = "user", content = userText)
                )

                // 2) Snapshot determinístico do banco (inclui a mensagem acima).
                val snapshotEntities = msgDao.getMessagesOnce(chatId)
                val snapshot = snapshotEntities.map { Message(it.role, it.content) }
                val isFirstUserMessage = snapshot.count { it.role == "user" } == 1

                // 3) Contexto: system + últimas 20, sem saudação, sem duplicar.
                // 4) Tentativas: provedor selecionado, depois fallback
                //    configurável (só provedores com chave). Trocar de
                //    provedor NUNCA apaga a conversa.
                val configured = KeyManager.getConfiguredProviders(context)
                val attempts = ProviderFallback.attempts(
                    selectedProvider,
                    configured,
                    ProviderManager.getFallbackOrder(context, selectedProvider)
                )
                var lastError: GroqError? = null
                var reply: Message? = null
                var usedProvider = selectedProvider
                for (provider in attempts) {
                    val providerKey = if (provider == selectedProvider) apiKey
                    else KeyManager.getApiKey(context, provider)?.trim()
                    if (providerKey.isNullOrBlank()) continue
                    val model = ProviderManager.getSelectedModel(context, provider)
                    val request = ChatContext.buildRequest(snapshot, model)
                    try {
                        val response = AiClientFactory.getService(provider).chat(
                            auth = "Bearer $providerKey",
                            request = request
                        )
                        reply = response.choices.firstOrNull()?.message
                        usedProvider = provider
                        break
                    } catch (e: HttpException) {
                        val errorBody = try {
                            e.response()?.errorBody()?.string()
                        } catch (_: Exception) {
                            null
                        }
                        lastError = GroqError.fromHttpCode(
                            e.code(),
                            e.response()?.headers()?.get("Retry-After"),
                            errorBody
                        )
                        // 401 (chave inválida) não adianta tentar outro
                        // provedor com a mesma falha de autenticação do
                        // primário? Na verdade cada provedor tem sua
                        // chave — continua o fallback, exceto se for o
                        // único provedor configurado.
                        if (e.code() == 401 && attempts.size == 1) break
                    } catch (e: IOException) {
                        lastError = GroqError.network(e.message)
                    } catch (e: Exception) {
                        lastError = GroqError.unknown(e.message)
                        break
                    }
                }

                if (reply != null) {
                    msgDao.insertMessage(
                        MessageEntity(conversationId = chatId, role = "assistant", content = reply.content)
                    )
                } else {
                    errorState.value = lastError ?: GroqError.emptyResponse()
                }

                if (isFirstUserMessage && reply != null) {
                    generateChatTitle(chatId, userText, apiKey, usedProvider)
                }
            } catch (e: HttpException) {
                val errorBody = try {
                    e.response()?.errorBody()?.string()
                } catch (_: Exception) {
                    null
                }
                errorState.value = GroqError.fromHttpCode(
                    e.code(),
                    e.response()?.headers()?.get("Retry-After"),
                    errorBody
                )
            } catch (e: IOException) {
                errorState.value = GroqError.network(e.message)
            } catch (e: Exception) {
                errorState.value = GroqError.unknown(e.message)
            } finally {
                isLoading.value = false
            }
        }
    }

    private fun generateChatTitle(
        chatId: Long,
        firstMessage: String,
        apiKey: String,
        provider: ProviderId = ProviderId.GROQ
    ) {
        viewModelScope.launch {
            try {
                val model = ProviderManager.getSelectedModel(getApplication(), provider)
                val request = ChatContext.buildTitleRequest(firstMessage, model)
                val response = AiClientFactory.getService(provider).chat("Bearer $apiKey", request)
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