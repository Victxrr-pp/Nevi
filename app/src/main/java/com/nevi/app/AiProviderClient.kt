package com.nevi.app

import android.content.Context
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Cliente multi-provedores (Etapa B).
 *
 * Um único cliente OpenAI-compatível (`POST chat/completions`)
 * serve os 6 provedores — só mudam baseUrl, chave e modelo
 * (ver docs/PROVIDERS.md). Nenhum provedor é tratado como igual:
 * baseUrl, modelo padrão, visão e ferramentas diferem por provedor
 * e estão declarados em ProviderId.
 */
object AiClientFactory {
    private val services = mutableMapOf<String, AiChatService>()

    fun getService(provider: ProviderId): AiChatService {
        return synchronized(services) {
            services.getOrPut(provider.baseUrl) { buildService(provider.baseUrl) }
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
            .baseUrl(baseUrl.ensureTrailingSlash())
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AiChatService::class.java)
    }

    private fun String.ensureTrailingSlash(): String =
        if (endsWith("/")) this else "$this/"
}

/**
 * Provedor e modelo selecionados (não são segredo: ficam em
 * SharedPreferences comum, não no cofre criptografado).
 */
object ProviderManager {
    private const val PREFS = "nevi_prefs"
    private const val KEY_PROVIDER = "selected_provider_id"
    private const val KEY_FALLBACK = "fallback_provider_ids"

    fun getSelectedProvider(context: Context): ProviderId {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return ProviderId.fromId(prefs.getString(KEY_PROVIDER, null)) ?: ProviderId.GROQ
    }

    fun setSelectedProvider(context: Context, provider: ProviderId) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROVIDER, provider.id)
            .apply()
    }

    fun getSelectedModel(context: Context, provider: ProviderId): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString("selected_model_${provider.id}", null)
            ?: provider.defaultModel
    }

    fun setSelectedModel(context: Context, provider: ProviderId, model: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("selected_model_${provider.id}", model.trim())
            .apply()
    }

    /**
     * Ordem de fallback configurada. Padrão: todos os demais
     * provedores, na ordem do enum. Só provedores com chave
     * configurada são tentados (ver ChatViewModel).
     */
    fun getFallbackOrder(context: Context, selected: ProviderId): List<ProviderId> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_FALLBACK, null)
            ?.split(",")
            ?.mapNotNull { ProviderId.fromId(it.trim()) }
            ?.filter { it != selected }
        if (!stored.isNullOrEmpty()) return stored
        return ProviderFallback.defaultOrder(selected)
    }

    fun setFallbackOrder(context: Context, order: List<ProviderId>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FALLBACK, order.joinToString(",") { it.id })
            .apply()
    }
}

/** Ordem de fallback — lógica pura, testável sem Android. */
object ProviderFallback {
    fun defaultOrder(selected: ProviderId): List<ProviderId> =
        ProviderId.values().filter { it != selected }

    /** Tentativas na ordem: primário primeiro, depois os configurados. */
    fun attempts(
        selected: ProviderId,
        configured: List<ProviderId>,
        fallbackOrder: List<ProviderId>
    ): List<ProviderId> {
        val rest = fallbackOrder.filter { it != selected && configured.contains(it) }
        return listOf(selected) + rest
    }
}
