package com.nevi.app

import android.content.Context
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Cliente multi-provedores. Um cliente OpenAI-compatível serve os 6
 * provedores; as particularidades (baseUrl, headers, campo de teto,
 * reasoning, orçamento de contexto, listagem) vivem em [ProviderId]
 * e [ChatContext]. A chave de um provedor só é enviada ao endpoint
 * dele mesmo — inclusive no fallback e no título (P1).
 */
object AiClientFactory {
    private val services = mutableMapOf<String, AiChatService>()

    fun getService(provider: ProviderId): AiChatService =
        getService(provider.baseUrl)

    fun getService(baseUrl: String): AiChatService {
        return synchronized(services) {
            services.getOrPut(baseUrl) { buildService(baseUrl) }
        }
    }

    private fun buildService(baseUrl: String): AiChatService {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(NeviConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(NeviConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(NeviConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(RetryInterceptor())
            .build()
        return Retrofit.Builder()
            .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
            .client(okHttpClient)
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

    suspend fun chat(provider: ProviderId, apiKey: String, request: ChatRequest): ChatResponse =
        AiClientFactory.getService(provider)
            .chat(ProviderId.authHeaders(provider, apiKey), request)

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
