package com.nevi.app

import androidx.sqlite.db.SupportSQLiteDatabase
import com.nevi.app.data.MIGRATION_4_5
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/** Migração 4->5: flag titleManuallyRenamed, títulos existentes intactos. */
class MigrationV5Test {
    @Test
    fun `migracao 4 para 5 adiciona titleManuallyRenamed com default 0`() {
        val statements = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            when (method.name) {
                "execSQL" -> { statements.add(args?.firstOrNull() as String); null }
                "toString" -> "FakeSupportSQLiteDatabase"
                "hashCode" -> 0
                "equals" -> false
                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> false
                    Integer.TYPE -> 0
                    java.lang.Long.TYPE -> 0L
                    else -> null
                }
            }
        } as SupportSQLiteDatabase
        MIGRATION_4_5.migrate(db)
        assertEquals(1, statements.size)
        assertTrue(
            statements[0].contains(
                "ALTER TABLE `conversations` ADD COLUMN " +
                    "`titleManuallyRenamed` INTEGER NOT NULL DEFAULT 0"
            )
        )
    }
}
