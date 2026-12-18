package com.nevi.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY timestamp DESC, id DESC")
    fun getAllConversations(): Flow<List<ConversationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: ConversationEntity): Long

    /** Renomeação manual: marca a flag que protege contra a geração automática. */
    @Query(
        "UPDATE conversations SET title = :newTitle, titleManuallyRenamed = 1 " +
            "WHERE id = :chatId"
    )
    suspend fun updateTitle(chatId: Long, newTitle: String)

    /**
     * Título automático: UPDATE condicional atômico — só grava se o
     * título ainda for o provisório e nunca tiver sido renomeado
     * manualmente. Retorna linhas afetadas (0 = protegido/sem efeito).
     */
    @Query(
        "UPDATE conversations SET title = :newTitle WHERE id = :chatId " +
            "AND titleManuallyRenamed = 0 AND title = :provisionalTitle"
    )
    suspend fun updateTitleIfAutomatic(
        chatId: Long,
        newTitle: String,
        provisionalTitle: String
    ): Int

    /** Apaga a conversa; as mensagens vão junto (FK CASCADE). */
    @Query("DELETE FROM conversations WHERE id = :chatId")
    suspend fun deleteConversationById(chatId: Long): Int

    @Query("SELECT COUNT(*) FROM conversations WHERE id = :chatId")
    suspend fun countConversation(chatId: Long): Int

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()

    /**
     * Busca no histórico (A.3): título OU conteúdo de qualquer
     * mensagem, padrão LIKE já escapado por HistorySearch.likePattern.
     */
    @Query(
        "SELECT c.* FROM conversations c " +
            "LEFT JOIN messages m ON m.conversationId = c.id " +
            "WHERE c.title LIKE :pattern ESCAPE '\\' " +
            "OR m.content LIKE :pattern ESCAPE '\\' " +
            "GROUP BY c.id ORDER BY c.timestamp DESC, c.id DESC"
    )
    suspend fun searchConversations(pattern: String): List<ConversationEntity>
}
