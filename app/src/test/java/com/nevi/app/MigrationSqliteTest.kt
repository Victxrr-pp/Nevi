package com.nevi.app

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nevi.app.data.MIGRATION_1_2
import com.nevi.app.data.MIGRATION_2_3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.DriverManager

/**
 * Migrações executadas em SQLite REAL (JDBC, JVM) — não só captura
 * de SQL. O SupportSQLiteDatabase é um proxy que delega execSQL/query
 * para a conexão JDBC; PRAGMA table_info é respondido de verdade.
 */
class MigrationSqliteTest {

    private fun supportDb(conn: Connection): SupportSQLiteDatabase {
        return Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            when (method.name) {
                "execSQL" -> {
                    conn.createStatement().use { it.execute(args[0] as String) }
                    null
                }
                "query" -> pragmaCursor(conn, args[0] as String)
                "toString" -> "JdbcSupportSQLiteDatabase"
                "hashCode" -> 0
                "equals" -> false
                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> false
                    Integer.TYPE -> 0
                    java.lang.Long.TYPE -> 0L
                    java.lang.Float.TYPE -> 0f
                    java.lang.Double.TYPE -> 0.0
                    else -> null
                }
            }
        } as SupportSQLiteDatabase
    }

    /** Cursor mínimo só para o PRAGMA table_info usado na migração. */
    private fun pragmaCursor(conn: Connection, sql: String): Cursor {
        val names = mutableListOf<String>()
        conn.createStatement().use { st ->
            st.executeQuery(sql).use { rs ->
                while (rs.next()) names.add(rs.getString("name"))
            }
        }
        var index = -1
        return Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(Cursor::class.java)
        ) { _, method, args ->
            when (method.name) {
                "moveToNext" -> { index++; index < names.size }
                "getColumnIndex" -> if (args[0] == "name") 1 else -1
                "getString" -> names[index]
                "close" -> null
                "isClosed" -> false
                "getCount" -> names.size
                "getPosition" -> index
                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> false
                    Integer.TYPE -> 0
                    java.lang.Long.TYPE -> 0L
                    java.lang.Float.TYPE -> 0f
                    java.lang.Double.TYPE -> 0.0
                    else -> null
                }
            }
        } as Cursor
    }

    private fun count(conn: Connection, sql: String): Int =
        conn.createStatement().use { st ->
            st.executeQuery(sql).use { rs -> rs.next(); rs.getInt(1) }
        }

    @Test
    fun `v1 sem conversationId migra ate v3 sem perder mensagens`() {
        val conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        conn.createStatement().use { st ->
            st.execute(
                "CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "role TEXT NOT NULL, content TEXT NOT NULL, timestamp INTEGER NOT NULL)"
            )
            st.execute("INSERT INTO messages (role, content, timestamp) VALUES ('user','oi',1)")
            st.execute("INSERT INTO messages (role, content, timestamp) VALUES ('assistant','olá',2)")
        }
        val db = supportDb(conn)
        MIGRATION_1_2.migrate(db)
        MIGRATION_2_3.migrate(db)

        assertEquals(2, count(conn, "SELECT COUNT(*) FROM messages"))
        // Órfãs ganharam conversa pai legada (P10), FK íntegra.
        assertEquals(
            0,
            count(
                conn,
                "SELECT COUNT(*) FROM messages WHERE conversationId NOT IN (SELECT id FROM conversations)"
            )
        )
        conn.createStatement().use { st ->
            st.execute("PRAGMA foreign_keys=ON")
            st.executeQuery("PRAGMA foreign_key_check").use { rs ->
                assertTrue("FK violada", !rs.next())
            }
            st.executeQuery(
                "SELECT sql FROM sqlite_master WHERE type='table' AND name='messages'"
            ).use { rs ->
                rs.next()
                assertTrue(rs.getString(1).contains("ON DELETE CASCADE"))
            }
        }
        conn.close()
    }

    @Test
    fun `v2 com orfa conversationId zero nao trava a v3`() {
        val conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        conn.createStatement().use { st ->
            st.execute(
                "CREATE TABLE conversations (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "title TEXT NOT NULL, timestamp INTEGER NOT NULL)"
            )
            st.execute(
                "CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "conversationId INTEGER NOT NULL, role TEXT NOT NULL, " +
                    "content TEXT NOT NULL, timestamp INTEGER NOT NULL)"
            )
            st.execute("INSERT INTO conversations (id, title, timestamp) VALUES (5,'Chat',1)")
            st.execute("INSERT INTO messages (conversationId, role, content, timestamp) VALUES (5,'user','a',1)")
            st.execute("INSERT INTO messages (conversationId, role, content, timestamp) VALUES (0,'user','orfã',2)")
            st.execute("INSERT INTO messages (conversationId, role, content, timestamp) VALUES (99,'user','sem pai',3)")
        }
        MIGRATION_2_3.migrate(supportDb(conn))
        assertEquals(3, count(conn, "SELECT COUNT(*) FROM messages"))
        assertEquals(
            0,
            count(
                conn,
                "SELECT COUNT(*) FROM messages WHERE conversationId NOT IN (SELECT id FROM conversations)"
            )
        )
        conn.close()
    }
}
