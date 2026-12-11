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

    @Query("UPDATE conversations SET title = :newTitle WHERE id = :chatId")
    suspend fun updateTitle(chatId: Long, newTitle: String)

    /** Apaga a conversa; as mensagens vão junto (FK CASCADE). */
    @Query("DELETE FROM conversations WHERE id = :chatId")
    suspend fun deleteConversationById(chatId: Long): Int

    @Query("SELECT COUNT(*) FROM conversations WHERE id = :chatId")
    suspend fun countConversation(chatId: Long): Int

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()
}
