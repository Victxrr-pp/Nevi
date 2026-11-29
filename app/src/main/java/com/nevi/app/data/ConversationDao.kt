package com.nevi.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY timestamp DESC")
    fun getAllConversations(): Flow<List<ConversationEntity>>

    @Insert
    suspend fun insertConversation(conversation: ConversationEntity): Long

    // NOVO: Função para atualizar o título
    @Query("UPDATE conversations SET title = :newTitle WHERE id = :chatId")
    suspend fun updateTitle(chatId: Long, newTitle: String)

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()
}