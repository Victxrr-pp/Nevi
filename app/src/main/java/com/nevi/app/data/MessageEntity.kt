package com.nevi.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long, // NOVO: Liga a mensagem ao chat
    val role: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)
