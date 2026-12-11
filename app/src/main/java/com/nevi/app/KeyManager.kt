package com.nevi.app

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    /** Cofre já tinha chave diferente (mais nova): ela vence e a
     *  cópia em texto puro é removida sem sobrescrever o cofre. */
    object SupersededByVault : LegacyMigrationResult()
    data class Failed(val reason: String) : LegacyMigrationResult()
}

/** Resultado de leitura distinguindo cofre corrompido/indisponível
 *  de simplesmente "sem chave" (P5). */
sealed class KeyReadResult {
    data class Found(val key: String) : KeyReadResult()
    object Missing : KeyReadResult()
    object VaultCorrupt : KeyReadResult()
    object VaultUnavailable : KeyReadResult()
}

object KeyManager {
    private const val LEGACY_PREF_NAME = "nevi_prefs"
    private const val LEGACY_GROQ_KEY = "groq_api_key"

    @Volatile
    private var cachedStore: ApiKeyStore? = null

    private val migrationMutex = Mutex()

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

    suspend fun getApiKey(store: ApiKeyStore, provider: ProviderId = ProviderId.GROQ): String? =
        (readKey(store, provider) as? KeyReadResult.Found)?.key

    suspend fun readKey(context: Context, provider: ProviderId): KeyReadResult =
        readKey(store(context), provider)

    suspend fun readKey(store: ApiKeyStore, provider: ProviderId): KeyReadResult {
        return try {
            val key = store.get(provider)?.trim()?.takeIf { it.isNotBlank() }
            if (key == null) KeyReadResult.Missing else KeyReadResult.Found(key)
        } catch (e: SecureStoreException) {
            if (e.corrupt) KeyReadResult.VaultCorrupt else KeyReadResult.VaultUnavailable
        }
    }

    /** Todas as chaves numa leitura só (P15), com status do cofre. */
    suspend fun readAllKeys(context: Context): Pair<Map<ProviderId, String>, SecureStoreStatus> {
        return try {
            store(context).getAll() to SecureStoreStatus.READY
        } catch (e: SecureStoreException) {
            emptyMap<ProviderId, String>() to
                if (e.corrupt) SecureStoreStatus.CORRUPT else SecureStoreStatus.UNAVAILABLE
        }
    }

    /**
     * Recria o cofre do zero (P5), após confirmação do usuário.
     * Apaga só o cofre — conversas e preferências ficam intactas.
     */
    fun resetVault(context: Context) {
        synchronized(this) {
            (cachedStore as? SecureCredentialStore)?.close()
            cachedStore = null
        }
        SecureCredentialStore.resetVaultFiles(context)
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

    suspend fun getConfiguredProviders(context: Context): List<ProviderId> =
        readAllKeys(context).first.keys.toList()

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

    suspend fun migrateLegacyGroqKey(context: Context): LegacyMigrationResult =
        migrationMutex.withLock { migrateLegacyGroqKeyLocked(context) }

    private suspend fun migrateLegacyGroqKeyLocked(context: Context): LegacyMigrationResult {
        val prefs = context.getSharedPreferences(LEGACY_PREF_NAME, Context.MODE_PRIVATE)
        val legacyKey = prefs.getString(LEGACY_GROQ_KEY, null)?.trim()
        if (legacyKey.isNullOrBlank()) return LegacyMigrationResult.NoLegacyKey
        return try {
            val s = store(context)
            val existing = s.get(ProviderId.GROQ)?.trim()?.takeIf { it.isNotBlank() }
            if (existing != null && existing != legacyKey) {
                // P6: nunca sobrescrever uma chave diferente já no
                // cofre (ela é a mais nova). Remove só o texto puro.
                if (!prefs.edit().remove(LEGACY_GROQ_KEY).commit()) {
                    return LegacyMigrationResult.Failed("legacy-remove")
                }
                return LegacyMigrationResult.SupersededByVault
            }
            if (existing == null) {
                s.put(ProviderId.GROQ, legacyKey)
                val readBack = s.get(ProviderId.GROQ)
                if (!isMigrationValid(legacyKey, readBack)) {
                    return LegacyMigrationResult.Failed("validation")
                }
            }
            if (!prefs.edit().remove(LEGACY_GROQ_KEY).commit()) {
                return LegacyMigrationResult.Failed("legacy-remove")
            }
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
