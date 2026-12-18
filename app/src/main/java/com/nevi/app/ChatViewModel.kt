package com.nevi.app

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.nevi.app.data.AppDatabase
import com.nevi.app.data.ConversationEntity
import com.nevi.app.data.MessageEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import retrofit2.HttpException
import java.io.IOException

/** Mensagem da UI, com id estável do banco (usado como key no LazyColumn). */
data class UiMessage(val id: Long, val role: String, val content: String, val incomplete: Boolean = false)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val msgDao = db.messageDao()
    private val convDao = db.conversationDao()

    val messages = mutableStateListOf<UiMessage>()
    val conversations = mutableStateListOf<ConversationEntity>()

    /** Resultados da busca no histórico (A.3); vazio = sem busca ativa. */
    val searchResults = mutableStateListOf<ConversationEntity>()
    var searchQuery = mutableStateOf("")
        private set
    private var searchJob: Job? = null

    var currentChatId = mutableStateOf<Long?>(null)
        private set

    var isLoading = mutableStateOf(false)
        private set

    /** Erro separado das mensagens: não é persistido, não vai ao provedor. */
    var errorState = mutableStateOf<ProviderError?>(null)
        private set

    /** Aviso quando outro provedor respondeu via fallback consentido (P2). */
    var fallbackNotice = mutableStateOf<String?>(null)
        private set

    /** Texto parcial do streaming em andamento (bolha cresce token a
     *  token); null quando não há stream. Persistência: completa ao
     *  concluir; parcial marcada incomplete=true em erro/cancelamento
     *  depois do 1º token; nada salvo em erro antes do 1º token. */
    var streamingText = mutableStateOf<String?>(null)
        private set

    /** Quem está respondendo agora (identificação preservada no stream). */
    var streamingProvider = mutableStateOf<ProviderId?>(null)
        private set

    /**
     * Status dinâmico: true só logo após uma resposta concluída com
     * sucesso (nunca em erro/cancelamento); a UI exibe "Prontinho!"
     * por instantes e limpa via [clearJustCompleted].
     */
    var justCompleted = mutableStateOf(false)
        private set

    fun clearJustCompleted() { justCompleted.value = false }

    fun dismissError() { errorState.value = null }
    fun dismissFallbackNotice() { fallbackNotice.value = null }

    private var messagesJob: Job? = null
    private var sendJob: Job? = null

    /** Trava de envio (P9): um envio por vez, sem intercalar. */
    private val sendMutex = Mutex()

    /** Criação da conversa inicial atômica (P9). */
    private val initMutex = Mutex()
    @Volatile private var initialChatEnsured = false

    init {
        viewModelScope.launch { KeyManager.ensureMigrated(application) }
        viewModelScope.launch {
            convDao.getAllConversations().collectLatest { entities ->
                conversations.clear()
                conversations.addAll(entities)
                if (entities.isEmpty()) {
                    ensureInitialChat()
                } else if (currentChatId.value == null) {
                    selectChat(entities.first().id)
                }
            }
        }
    }

    private suspend fun ensureInitialChat() {
        initMutex.withLock {
            if (initialChatEnsured) return
            initialChatEnsured = true
            if (conversations.isEmpty() && currentChatId.value == null) {
                selectChat(createChatWithGreeting())
            }
        }
    }

    private suspend fun createChatWithGreeting(): Long {
        val newChatId = convDao.insertConversation(ConversationEntity(title = NeviConfig.DEFAULT_CHAT_TITLE))
        msgDao.insertMessage(
            MessageEntity(
                conversationId = newChatId,
                role = "assistant",
                content = NeviConfig.GREETING_TEXT
            )
        )
        return newChatId
    }

    fun createNewChat() {
        viewModelScope.launch { selectChat(createChatWithGreeting()) }
    }

    fun selectChat(chatId: Long) {
        if (currentChatId.value == chatId && messagesJob?.isActive == true) return
        if (currentChatId.value != null && currentChatId.value != chatId) cancelSending()
        currentChatId.value = chatId
        errorState.value = null
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            msgDao.getMessagesForConversation(chatId).collectLatest { entities ->
                if (currentChatId.value != chatId) return@collectLatest
                messages.clear()
                messages.addAll(entities.map { UiMessage(it.id, it.role, it.content, it.incomplete) })
                if (entities.isEmpty() && convDao.countConversation(chatId) > 0) {
                    // Conversa legada sem mensagens: saudação 1x, persistida.
                    // A checagem de existência evita violar a FK (P9).
                    msgDao.insertMessage(
                        MessageEntity(
                            conversationId = chatId,
                            role = "assistant",
                            content = NeviConfig.GREETING_TEXT
                        )
                    )
                }
            }
        }
    }

    /** Busca no histórico com debounce; query vazia limpa o resultado. */
    fun searchConversations(query: String) {
        searchQuery.value = query
        searchJob?.cancel()
        if (query.isBlank()) {
            searchResults.clear()
            return
        }
        searchJob = viewModelScope.launch {
            delay(250)
            val results = convDao.searchConversations(HistorySearch.likePattern(query))
            if (searchQuery.value == query) {
                searchResults.clear()
                searchResults.addAll(results)
            }
        }
    }

    /** Renomeia uma conversa (A.3); título vazio é ignorado. */
    fun renameConversation(chatId: Long, rawTitle: String) {
        val title = HistorySearch.cleanTitle(rawTitle) ?: return
        viewModelScope.launch { convDao.updateTitle(chatId, title) }
    }

    /** Cancela o envio em andamento (botão na UI / troca de conversa). */
    fun cancelSending() {
        sendJob?.cancel()
    }

    fun clearAllMemory() {
        cancelSending()
        viewModelScope.launch {
            db.withTransaction {
                msgDao.clearAll()
                convDao.deleteAllConversations()
            }
            errorState.value = null
            fallbackNotice.value = null
            currentChatId.value = null
            initialChatEnsured = true
            selectChat(createChatWithGreeting())
        }
    }

    /** Apaga uma conversa (UI no drawer); mensagens vão junto (FK CASCADE). */
    fun deleteConversation(chatId: Long) {
        if (currentChatId.value == chatId) cancelSending()
        viewModelScope.launch {
            val wasCurrent = currentChatId.value == chatId
            convDao.deleteConversationById(chatId)
            if (wasCurrent) {
                currentChatId.value = null
                messages.clear()
                // Lista fresca do banco, não a memória possivelmente velha (P9).
                val remaining = conversations.firstOrNull { it.id != chatId }
                if (remaining != null) selectChat(remaining.id)
                else selectChat(createChatWithGreeting())
            }
        }
    }

    /**
     * Envio sequencial com trava (P9), consentimento de fallback (P2)
     * e pareamento chave↔provedor em todas as chamadas (P1):
     * cada tentativa usa a chave do próprio provedor, inclusive o
     * título, que é gerado no provedor que respondeu com a chave dele.
     */
    fun sendMessage(userText: String, context: android.content.Context) {
        val chatId = currentChatId.value ?: return
        if (userText.isBlank()) return
        if (sendJob?.isActive == true) return

        sendJob = viewModelScope.launch {
            sendMutex.withLock {
                isLoading.value = true
                justCompleted.value = false
                try {
                    sendMessageLocked(chatId, userText, context)
                } catch (e: CancellationException) {
                    // Cancelamento do usuário: sem banner de erro.
                    throw e
                } catch (e: Exception) {
                    errorState.value = ProviderError.unknown(null, e.message)
                } finally {
                    isLoading.value = false
                }
            }
        }
    }

    private suspend fun sendMessageLocked(
        chatId: Long,
        userText: String,
        context: android.content.Context
    ) {
        val selectedProvider = ProviderManager.getSelectedProvider(context)
        val (keys, vaultStatus) = KeyManager.readAllKeys(context)
        when (vaultStatus) {
            SecureStoreStatus.CORRUPT -> {
                errorState.value = ProviderError.vaultCorrupt(); return
            }
            SecureStoreStatus.UNAVAILABLE -> {
                errorState.value = ProviderError.vaultUnavailable(); return
            }
            SecureStoreStatus.READY -> Unit
        }
        val settings = ProviderManager.getFallbackSettings(context)
        val attempts = ProviderFallback.attempts(selectedProvider, keys.keys.toList(), settings)
        if (attempts.isEmpty()) {
            errorState.value = ProviderError.missingKey(selectedProvider)
            return
        }
        errorState.value = null
        fallbackNotice.value = null

        msgDao.insertMessage(
            MessageEntity(conversationId = chatId, role = "user", content = userText)
        )
        val snapshotEntities = msgDao.getMessagesOnce(chatId)
        val snapshot = snapshotEntities.map { Message(it.role, it.content) }
        val isFirstUserMessage = snapshot.count { it.role == "user" } == 1

        var lastError: ProviderError? = null
        var reply: String? = null
        var usedProvider: ProviderId = attempts.first()
        // Parcial de stream interrompido (depois do 1º token): salvo
        // marcado incomplete, sem fallback e sem trocar de provedor.
        var partialReply: String? = null
        var partialProvider: ProviderId? = null
        var partialSaved = false

        suspend fun savePartialIfAny() {
            val partial = partialReply?.takeIf { it.isNotBlank() } ?: return
            if (partialSaved) return
            partialSaved = true
            withContext(NonCancellable) {
                if (convDao.countConversation(chatId) > 0) {
                    msgDao.insertMessage(
                        MessageEntity(
                            conversationId = chatId,
                            role = "assistant",
                            content = partial.trim(),
                            incomplete = true
                        )
                    )
                }
            }
        }

        try {
            withTimeout(NeviConfig.SEND_DEADLINE_SECONDS * 1000L) {
                for (provider in attempts) {
                    val providerKey = keys[provider]?.trim()
                    if (providerKey.isNullOrBlank()) continue
                    val model = ProviderManager.getSelectedModel(context, provider)
                    val request = ChatContext.buildRequest(
                        snapshot, provider, model, PersonalityManager.get(context)
                    )
                    streamingText.value = null
                    streamingProvider.value = provider
                    try {
                        val content: String? = if (provider.supportsStreaming) {
                            val streamed = ProviderClient.chatStream(
                                provider, providerKey, request
                            ) { token ->
                                streamingText.value = (streamingText.value ?: "") + token
                            }
                            streamed.trim().takeIf { it.isNotBlank() }
                        } else {
                            // Sem streaming confirmado: resposta inteira, como antes.
                            ChatContext.extractReply(
                                ProviderClient.chat(provider, providerKey, request)
                            )
                        }
                        if (content == null) {
                            // P8: resposta vazia/nula é falha do provedor.
                            lastError = ProviderError.emptyResponse(provider)
                            continue
                        }
                        reply = content
                        usedProvider = provider
                        break
                    } catch (e: CancellationException) {
                        // Cancelamento/prazo: preserva o parcial já recebido.
                        val partial = streamingText.value
                        if (!partial.isNullOrBlank()) {
                            partialReply = partial
                            partialProvider = provider
                        }
                        throw e
                    } catch (e: StreamHttpException) {
                        // Erro antes do 1º token: banner, nada salvo,
                        // fallback só com consentimento (attempts já filtra).
                        lastError = ProviderError.fromHttpCode(
                            provider, e.code, e.retryAfter, e.body
                        )
                        if (lastError?.allowsFallback != true) break
                    } catch (e: StreamFailedException) {
                        val partial = streamingText.value
                        if (!partial.isNullOrBlank()) {
                            partialReply = partial
                            partialProvider = provider
                            lastError = ProviderError.interrupted(provider, e.message)
                            break // sem trocar de provedor no meio do stream
                        }
                        lastError = ProviderError.network(provider, e.message)
                    } catch (e: HttpException) {
                        val errorBody = try {
                            e.response()?.errorBody()?.string()
                        } catch (_: Exception) { null }
                        lastError = ProviderError.fromHttpCode(
                            provider, e.code(),
                            e.response()?.headers()?.get("Retry-After"), errorBody
                        )
                        if (lastError?.allowsFallback != true) break
                    } catch (e: IOException) {
                        val partial = streamingText.value
                        if (!partial.isNullOrBlank()) {
                            partialReply = partial
                            partialProvider = provider
                            lastError = ProviderError.interrupted(provider, e.message)
                            break
                        }
                        lastError = ProviderError.network(provider, e.message)
                    } catch (e: Exception) {
                        val partial = streamingText.value
                        if (!partial.isNullOrBlank()) {
                            partialReply = partial
                            partialProvider = provider
                            lastError = ProviderError.interrupted(provider, e.message)
                            break
                        }
                        lastError = ProviderError.unknown(provider, e.message)
                        break
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            if (partialReply.isNullOrBlank() && reply == null) {
                lastError = ProviderError.network(
                    attempts.first(), "prazo total de envio excedido"
                )
            } else if (reply == null) {
                lastError = ProviderError.interrupted(
                    partialProvider ?: attempts.first(), "prazo total de envio excedido"
                )
            }
        } catch (e: CancellationException) {
            // Cancelamento do usuário: salva o parcial marcado e propaga
            // (sem banner de erro, como antes).
            savePartialIfAny()
            streamingText.value = null
            streamingProvider.value = null
            throw e
        }

        if (reply != null) {
            msgDao.insertMessage(
                MessageEntity(conversationId = chatId, role = "assistant", content = reply)
            )
            streamingText.value = null
            streamingProvider.value = null
            justCompleted.value = true
            if (usedProvider != selectedProvider) {
                fallbackNotice.value =
                    "A ${selectedProvider.displayName} falhou e quem respondeu foi a " +
                    "${usedProvider.displayName} (fallback autorizado por você)."
            }
            if (isFirstUserMessage) {
                // P1/P17: título no provedor que respondeu, com a chave DELE.
                val titleKey = keys[usedProvider]
                if (!titleKey.isNullOrBlank()) {
                    generateChatTitle(chatId, userText, reply, titleKey, usedProvider)
                }
            }
        } else if (!partialReply.isNullOrBlank()) {
            savePartialIfAny()
            streamingText.value = null
            streamingProvider.value = null
            val who = partialProvider
            if (who != null && who != selectedProvider) {
                fallbackNotice.value =
                    "A ${selectedProvider.displayName} falhou e quem estava respondendo era a " +
                    "${who.displayName} (fallback autorizado por você)."
            }
            errorState.value = lastError
                ?: ProviderError.interrupted(who ?: selectedProvider, null)
        } else {
            streamingText.value = null
            streamingProvider.value = null
            errorState.value = lastError ?: ProviderError.emptyResponse(selectedProvider)
        }
    }

    private fun generateChatTitle(
        chatId: Long,
        firstMessage: String,
        assistantReply: String,
        apiKey: String,
        provider: ProviderId
    ) {
        viewModelScope.launch {
            try {
                val model = ProviderManager.getSelectedModel(getApplication(), provider)
                val request = ChatContext.buildTitleRequest(firstMessage, provider, model, assistantReply)
                val response = ProviderClient.chat(provider, apiKey, request)
                val title = ChatContext.extractReply(response)
                    ?.lineSequence()?.firstOrNull()?.trim()?.take(60)
                if (!title.isNullOrBlank()) {
                    // Condicional: nunca sobrescreve renomeação manual
                    // nem título já definido (conversas antigas intactas).
                    convDao.updateTitleIfAutomatic(
                        chatId, title, NeviConfig.DEFAULT_CHAT_TITLE
                    )
                }
            } catch (_: Exception) {
                // Se falhar, mantém "Novo Chat".
            }
        }
    }
}
