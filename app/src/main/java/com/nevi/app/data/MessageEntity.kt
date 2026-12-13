package com.nevi.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long, // Liga a mensagem ao chat
    val role: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    /** true = resposta parcial de stream interrompido/cancelado (A.1). */
    val incomplete: Boolean = false
)
