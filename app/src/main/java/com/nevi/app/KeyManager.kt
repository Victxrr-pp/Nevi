package com.nevi.app

import android.content.Context

/**
 * Gerenciador genérico de chaves de API — uma chave por provedor,
 * todas criptografadas (DataStore + Tink + Keystore). Reutilizável
 * para Groq, Meta, Cerebras, Together, Fireworks e OpenRouter.
 *
 * Quebra intencional da API antiga (estabilização P0): as funções
 * antigas eram síncronas e liam SharedPreferences em texto puro.
 * DataStore é assíncrono, por isso todas as funções agora são
 * `suspend` — os call sites (ChatViewModel, SettingsScreen) foram
 * atualizados. Não existe mais leitura/escrita síncrona de chave.
 *
 * Migração da chave Groq antiga:
 * 1) lê a chave antiga de "nevi_prefs" (texto puro);
 * 2) grava no armazenamento criptografado;
 * 3) LÊ DE VOLTA e compara — só se for idêntica;
 * 4) aí sim apaga a entrada antiga (só a chave, nunca o arquivo
 *    inteiro: "theme_mode" continua em "nevi_prefs").
 * Se a validação falhar, a chave antiga é PRESERVADA e a migração
 * é tentada de novo na próxima inicialização. Nunca registrar
 * credenciais em log.
 */
sealed class LegacyMigrationResult {
    object NoLegacyKey : LegacyMigrationResult()
    object Migrated : LegacyMigrationResult()
    data class Failed(val reason: String) : LegacyMigrationResult()
}

object KeyManager {
    private const val LEGACY_PREF_NAME = "nevi_prefs"
    private const val LEGACY_GROQ_KEY = "groq_api_key"

    @Volatile
    private var cachedStore: ApiKeyStore? = null

    /** Somente para testes: injeta um ApiKeyStore falso. */
    fun setStoreForTest(store: ApiKeyStore?) {
        cachedStore = store
    }

    private fun store(context: Context): ApiKeyStore {
        return cachedStore ?: synchronized(this) {
            cachedStore ?: SecureCredentialStore(context.applicationContext).also {
                cachedStore = it
            }
        }
    }

    suspend fun getApiKey(context: Context, provider: ProviderId = ProviderId.GROQ): String? =
        getApiKey(store(context), provider)

    suspend fun getApiKey(store: ApiKeyStore, provider: ProviderId = ProviderId.GROQ): String? {
        return try {
            store.get(provider)?.trim()?.takeIf { it.isNotBlank() }
        } catch (e: SecureStoreException) {
            null
        }
    }

    /**
     * Salva e VALIDA (lê de volta e compara). Retorna false se o
     * formato for inválido ou se a validação de leitura falhar.
     */
    suspend fun saveApiKey(
        context: Context,
        provider: ProviderId = ProviderId.GROQ,
        key: String
    ): Boolean = saveApiKey(store(context), provider, key)

    suspend fun saveApiKey(store: ApiKeyStore, provider: ProviderId, key: String): Boolean {
        val trimmed = key.trim()
        if (!ProviderId.isValidKeyFormat(provider, trimmed)) return false
        return try {
            store.put(provider, trimmed)
            store.get(provider) == trimmed
        } catch (e: SecureStoreException) {
            false
        }
    }

    suspend fun deleteApiKey(context: Context, provider: ProviderId = ProviderId.GROQ): Boolean {
        return try {
            store(context).delete(provider)
            true
        } catch (e: SecureStoreException) {
            false
        }
    }

    suspend fun deleteApiKey(store: ApiKeyStore, provider: ProviderId): Boolean {
        return try {
            store.delete(provider)
            true
        } catch (e: SecureStoreException) {
            false
        }
    }

    suspend fun hasApiKey(context: Context, provider: ProviderId = ProviderId.GROQ): Boolean {
        return try {
            store(context).has(provider)
        } catch (e: SecureStoreException) {
            false
        }
    }

    suspend fun getConfiguredProviders(context: Context): List<ProviderId> {
        return ProviderId.values().filter { hasApiKey(context, it) }
    }

    suspend fun getStoreStatus(context: Context): SecureStoreStatus {
        val s = store(context)
        return if (s is SecureCredentialStore) {
            try {
                s.status()
            } catch (e: Exception) {
                SecureStoreStatus.UNAVAILABLE
            }
        } else {
            SecureStoreStatus.READY
        }
    }

    /** Lógica pura da migração — testável sem Android. */
    fun isMigrationValid(legacyKey: String?, encryptedReadBack: String?): Boolean {
        return !legacyKey.isNullOrBlank() && legacyKey == encryptedReadBack
    }

    suspend fun migrateLegacyGroqKey(context: Context): LegacyMigrationResult {
        val prefs = context.getSharedPreferences(LEGACY_PREF_NAME, Context.MODE_PRIVATE)
        val legacyKey = prefs.getString(LEGACY_GROQ_KEY, null)?.trim()
        if (legacyKey.isNullOrBlank()) return LegacyMigrationResult.NoLegacyKey
        return try {
            val s = store(context)
            val existing = s.get(ProviderId.GROQ)
            if (existing == legacyKey) {
                // Já criptografada e igual: só remove a cópia em texto puro.
                prefs.edit().remove(LEGACY_GROQ_KEY).commit()
                return LegacyMigrationResult.Migrated
            }
            s.put(ProviderId.GROQ, legacyKey)
            val readBack = s.get(ProviderId.GROQ)
            if (!isMigrationValid(legacyKey, readBack)) {
                return LegacyMigrationResult.Failed("validation")
            }
            prefs.edit().remove(LEGACY_GROQ_KEY).commit()
            LegacyMigrationResult.Migrated
        } catch (e: SecureStoreException) {
            LegacyMigrationResult.Failed("secure-store-unavailable")
        } catch (e: Exception) {
            LegacyMigrationResult.Failed("unexpected")
        }
    }

    /** Idempotente: sem chave antiga, não faz nada. */
    suspend fun ensureMigrated(context: Context): LegacyMigrationResult {
        return migrateLegacyGroqKey(context)
    }
}
