package com.nevi.app

import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import com.nevi.app.data.AppDatabase
import com.nevi.app.data.MessageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testes da migração v3 (FK CASCADE + índice) que rodam sem Android.
 * A migração 2→3 em si só pode ser provada com Room Testing
 * instrumentado (MigrationTestHelper) — ver docs/MIGRATIONS.md.
 * Aqui provamos as garantias declarativas que a migração implementa.
 */
class MigrationV3Test {

    @Test
    fun `banco esta na versao 3`() {
        val db = AppDatabase::class.java.getAnnotation(Database::class.java)
        assertEquals(3, db?.version)
    }

    @Test
    fun `MessageEntity tem FK CASCADE para conversations`() {
        val entity = MessageEntity::class.java.getAnnotation(Entity::class.java)
        val fk = entity?.foreignKeys?.firstOrNull()
        assertTrue(fk != null)
        assertEquals(ForeignKey.CASCADE, fk?.onDelete)
        assertEquals(listOf("conversationId"), fk?.childColumns?.toList())
        assertEquals(listOf("id"), fk?.parentColumns?.toList())
    }

    @Test
    fun `MessageEntity tem indice em conversationId`() {
        val entity = MessageEntity::class.java.getAnnotation(Entity::class.java)
        val index = entity?.indices?.firstOrNull()
        assertTrue(index != null)
        assertEquals(listOf("conversationId"), index?.value?.toList())
    }
}
