package com.nevi.app

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Cliente multi-provedores. Um cliente OpenAI-compatível serve os 6
 * provedores; as particularidades (baseUrl, headers, campo de teto,
 * reasoning, orçamento de contexto, listagem) vivem em [ProviderId]
 * e [ChatContext]. A chave de um provedor só é enviada ao endpoint
 * dele mesmo — inclusive no fallback e no título (P1).
 */
object AiClientFactory {
    private val services = mutableMapOf<String, AiChatService>()
    private val clients = mutableMapOf<String, OkHttpClient>()

    /** Cliente OkHttp compartilhado (Retrofit e streaming SSE usam o mesmo,
     *  inclusive o RetryInterceptor — retry só antes do corpo do stream). */
    fun getOkHttpClient(baseUrl: String): OkHttpClient {
        val key = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return synchronized(clients) {
            clients.getOrPut(key) {
                OkHttpClient.Builder()
                    .connectTimeout(NeviConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .readTimeout(NeviConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .writeTimeout(NeviConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .addInterceptor(RetryInterceptor())
                    .build()
            }
        }
    }

    fun getService(provider: ProviderId): AiChatService =
        getService(provider.baseUrl)

    fun getService(baseUrl: String): AiChatService {
        return synchronized(services) {
            services.getOrPut(baseUrl) { buildService(baseUrl) }
        }
    }

    private fun buildService(baseUrl: String): AiChatService {
        return Retrofit.Builder()
            .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
            .client(getOkHttpClient(baseUrl))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AiChatService::class.java)
    }
}

/** Configuração de fallback com consentimento explícito (P2).
 *  Padrão: DESLIGADO e nenhum provedor autorizado. */
data class FallbackSettings(
    val enabled: Boolean = false,
    /** Provedores autorizados a receber conversas, na ordem de tentativa. */
    val allowedOrder: List<ProviderId> = emptyList()
)

/**
 * Preferências não-secretas (SharedPreferences comum): provedor e
 * modelo selecionados e o consentimento de fallback. Chaves ficam
 * só no cofre criptografado.
 */
object ProviderManager {
    private const val PREFS = "nevi_prefs"
    private const val KEY_PROVIDER = "selected_provider_id"
    private const val KEY_FALLBACK_ENABLED = "fallback_enabled"
    private const val KEY_FALLBACK_ALLOWED = "fallback_allowed_provider_ids"
    private const val KEY_FALLBACK_LEGACY = "fallback_provider_ids"

    fun getSelectedProvider(context: Context): ProviderId {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return ProviderId.fromId(prefs.getString(KEY_PROVIDER, null)) ?: ProviderId.GROQ
    }

    fun setSelectedProvider(context: Context, provider: ProviderId) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PROVIDER, provider.id).apply()
    }

    fun getSelectedModel(context: Context, provider: ProviderId): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString("selected_model_${provider.id}", null)
            ?.trim()?.takeIf { it.isNotBlank() }
            ?: provider.defaultModel
    }

    fun setSelectedModel(context: Context, provider: ProviderId, model: String) {
        val clean = model.trim()
        if (clean.isBlank()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("selected_model_${provider.id}", clean).apply()
    }

    fun getFallbackSettings(context: Context): FallbackSettings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Consentimento nunca é herdado da configuração antiga sem UI:
        // sem a chave nova, o fallback fica desligado.
        val enabled = prefs.getBoolean(KEY_FALLBACK_ENABLED, false)
        val allowed = prefs.getString(KEY_FALLBACK_ALLOWED, null)
            ?.split(",")
            ?.mapNotNull { ProviderId.fromId(it.trim()) }
            ?.distinct()
            .orEmpty()
        return FallbackSettings(enabled = enabled, allowedOrder = allowed)
    }

    fun setFallbackSettings(context: Context, settings: FallbackSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_FALLBACK_ENABLED, settings.enabled)
            .putString(
                KEY_FALLBACK_ALLOWED,
                settings.allowedOrder.distinct().joinToString(",") { it.id }
            )
            .remove(KEY_FALLBACK_LEGACY)
            .apply()
    }
}

/** Ordem de tentativas — lógica pura, testável sem Android. */
object ProviderFallback {
    /**
     * Tentativas respeitando consentimento (P2/P7):
     * - o selecionado vai primeiro, se tiver chave;
     * - fallback só se [FallbackSettings.enabled] e só provedores
     *   autorizados explicitamente, com chave, sem duplicar;
     * - sem chave do selecionado, os autorizados ainda são tentados;
     * - orçamento total de [NeviConfig.MAX_PROVIDER_ATTEMPTS].
     */
    fun attempts(
        selected: ProviderId,
        configured: List<ProviderId>,
        settings: FallbackSettings
    ): List<ProviderId> {
        val result = mutableListOf<ProviderId>()
        if (selected in configured) result.add(selected)
        if (settings.enabled) {
            for (provider in settings.allowedOrder.distinct()) {
                if (provider != selected && provider in configured && provider !in result) {
                    result.add(provider)
                }
            }
        }
        return result.take(NeviConfig.MAX_PROVIDER_ATTEMPTS)
    }
}

sealed class KeyValidationResult {
    object Valid : KeyValidationResult()
    data class Invalid(val error: ProviderError) : KeyValidationResult()
}

/** Chamadas reais aos provedores (chat, listagem, validação). */
object ProviderClient {

    /** Resposta inteira (sem streaming). Remove stream:true se presente. */
    suspend fun chat(provider: ProviderId, apiKey: String, request: ChatRequest): ChatResponse =
        AiClientFactory.getService(provider)
            .chat(ProviderId.authHeaders(provider, apiKey), request.copy(stream = null))

    /**
     * Streaming SSE (Etapa A.1): envia stream:true e entrega cada token
     * em [onToken] assim que chega. Cancelar a coroutine cancela a
     * chamada OkHttp de verdade: a leitura bloqueante roda dentro de
     * suspendCancellableCoroutine e o invokeOnCancellation (API pública
     * de CancellableContinuation) é invocado sincronamente no
     * cancelamento, chamando call.cancel() e interrompendo a leitura
     * do socket — não é só a UI parando de exibir tokens.
     * (invokeOnCancellation não existe em Job e
     * invokeOnCompletion(onCancelling = true) é API interna sem opt-in
     * — erros de compilação dos Builds #119–#129; o invokeOnCompletion
     * público, sem onCancelling, só dispararia quando o Job
     * completasse, o que não acontece com a thread bloqueada em
     * readUtf8Line().)
     * Erro HTTP antes do stream vira [StreamHttpException]; erro no meio
     * ou EOF sem [DONE] vira [StreamFailedException] — quem chama decide
     * pelo parcial já entregue. Retorna o texto completo acumulado.
     */
    suspend fun chatStream(
        provider: ProviderId,
        apiKey: String,
        request: ChatRequest,
        onToken: (String) -> Unit
    ): String = chatStream(
        provider.baseUrl,
        ProviderId.authHeaders(provider, apiKey),
        request,
        onToken
    )

    /** Variante por baseUrl/headers — usada nos testes com servidor
     *  simulado local (MockWebServer/emulador), nunca com chave real. */
    suspend fun chatStream(
        baseUrl: String,
        headers: Map<String, String>,
        request: ChatRequest,
        onToken: (String) -> Unit
    ): String {
        val url = (if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/") + "chat/completions"
        val json = Gson().toJson(request.copy(stream = true))
        val httpRequest = Request.Builder()
            .url(url)
            .header("Accept", "text/event-stream")
            .apply { headers.forEach { (name, value) -> header(name, value) } }
            .post(json.toRequestBody("application/json".toMediaType()))
            .build()
        val call = AiClientFactory.getOkHttpClient(baseUrl).newCall(httpRequest)
        return withContext(Dispatchers.IO) {
            // A leitura bloqueante (execute/readUtf8Line) roda nesta
            // thread de IO dentro do bloco; registrar o handler ANTES
            // dela garante que o cancelamento sempre o encontra.
            // invokeOnCancellation é invocado sincronamente, na thread
            // que cancela, e call.cancel() encerra a requisição
            // HTTP/SSE interrompendo a leitura bloqueada com IOException.
            suspendCancellableCoroutine { continuation ->
                continuation.invokeOnCancellation { call.cancel() }
                try {
                    val result = call.execute().use { response ->
                        if (!response.isSuccessful) {
                            throw StreamHttpException(
                                response.code,
                                try { response.body?.string()?.take(500) } catch (_: Exception) { null },
                                response.header("Retry-After")
                            )
                        }
                        val body = response.body
                            ?: throw StreamFailedException("resposta sem corpo do provedor")
                        val parser = SseParser()
                        val accumulated = StringBuilder()
                        fun handle(events: List<StreamEvent>) {
                            for (event in events) {
                                when (event) {
                                    is StreamEvent.Token -> {
                                        accumulated.append(event.text)
                                        // Sem entregar token após o cancelamento:
                                        // quem chama já está tratando o parcial.
                                        if (continuation.isActive) onToken(event.text)
                                    }
                                    is StreamEvent.Failed ->
                                        throw StreamFailedException(event.message)
                                    StreamEvent.Done -> Unit
                                }
                            }
                        }
                        val source = body.source()
                        while (true) {
                            // ensureActive é extensão de CoroutineContext/
                            // Job/CoroutineScope — não existe em
                            // CancellableContinuation (erro do Build #130).
                            // continuation.context é a forma pública.
                            continuation.context.ensureActive()
                            val line = source.readUtf8Line() ?: break
                            handle(parser.feed(line + "\n"))
                            if (parser.sawDone) break
                        }
                        if (!parser.sawDone) {
                            handle(parser.finish())
                        }
                        if (!parser.sawDone) {
                            throw StreamFailedException(
                                "o stream encerrou sem concluir ([DONE] não recebido)"
                            )
                        }
                        accumulated.toString()
                    }
                    // Se já cancelada, resume/resumeWithException são
                    // ignorados e o cancelamento é o que quem chama vê.
                    continuation.resume(result)
                } catch (e: CancellationException) {
                    // ensureActive após cancelamento: nada a retomar,
                    // a suspensão já foi cancelada.
                } catch (e: Exception) {
                    // Inclui o IOException de call.cancel() interrompendo
                    // a leitura: se foi cancelamento, esta retomada é
                    // ignorada; senão, é o erro real do stream.
                    continuation.resumeWithException(e)
                }
            }
        }
    }

    /** Lista modelos via GET /models onde documentado; ids limpos e únicos. */
    suspend fun listModels(provider: ProviderId, apiKey: String): List<String> {
        val response = AiClientFactory.getService(provider)
            .listModels(ProviderId.authHeaders(provider, apiKey))
        return parseModelIds(response)
    }

    fun parseModelIds(response: ModelListResponse): List<String> =
        response.data.orEmpty()
            .mapNotNull { it.id?.trim()?.takeIf { id -> id.isNotBlank() } }
            .distinct()
            .sorted()

    /**
     * Valida a credencial contra a API real, a pedido explícito do
     * usuário. Onde a listagem autenticada é documentada (Cerebras),
     * usa GET /models; nos demais, um chat mínimo com o modelo
     * selecionado (consome uma quantidade mínima de quota). Nunca
     * expõe a chave no resultado.
     */
    suspend fun validateKey(
        provider: ProviderId,
        apiKey: String,
        model: String
    ): KeyValidationResult {
        return try {
            if (provider == ProviderId.CEREBRAS) {
                listModels(provider, apiKey)
            } else {
                val useCompletion = provider.maxTokensField == "max_completion_tokens"
                val cap = 64
                chat(
                    provider, apiKey,
                    ChatRequest(
                        model = model,
                        messages = listOf(Message("user", "ping")),
                        max_tokens = if (useCompletion) null else cap,
                        max_completion_tokens = if (useCompletion) cap else null,
                        reasoning_effort = provider.reasoningEffort
                    )
                )
            }
            KeyValidationResult.Valid
        } catch (e: HttpException) {
            val body = try { e.response()?.errorBody()?.string() } catch (_: Exception) { null }
            KeyValidationResult.Invalid(
                ProviderError.fromHttpCode(
                    provider, e.code(),
                    e.response()?.headers()?.get("Retry-After"), body
                )
            )
        } catch (e: IOException) {
            KeyValidationResult.Invalid(ProviderError.network(provider, e.message))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            KeyValidationResult.Invalid(ProviderError.unknown(provider, e.message))
        }
    }
}
