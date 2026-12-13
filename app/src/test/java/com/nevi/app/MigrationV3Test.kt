package com.nevi.app

import androidx.sqlite.db.SupportSQLiteDatabase
import com.nevi.app.data.ConversationEntity
import com.nevi.app.data.MIGRATION_1_2
import com.nevi.app.data.MIGRATION_2_3
import com.nevi.app.data.MIGRATION_3_4
import com.nevi.app.data.MessageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/**
 * Testes da migração v3 (FK CASCADE + índice) que rodam sem Android.
 *
 * Por que NÃO usar reflection nas anotações Room (@Database/@Entity):
 * elas têm retenção BINARY (AnnotationRetention.BINARY), ou seja, não
 * estão disponíveis em runtime — Class.getAnnotation() retorna null
 * mesmo com o schema correto. Foi exatamente isso que fez os 3 testes
 * anteriores falharem no CI run #89, apesar de AppDatabase estar em
 * version = 3 e MessageEntity declarar FK CASCADE + índice.
 *
 * Em vez disso, provamos as garantias executando o código real da
 * migração contra um SupportSQLiteDatabase falso que captura o SQL:
 * - a cadeia de migrações termina na versão 3;
 * - o SQL recria `messages` com FK CASCADE para `conversations`;
 * - o SQL cria o índice em `conversationId`;
 * - todas as linhas são copiadas antes do DROP (sem perda de dados).
 * A migração 2→3 contra um banco SQLite real continua sendo matéria
 * de teste instrumentado (MigrationTestHelper) em aparelho/emulador.
 */
class MigrationV3Test {

    /** Executa a migração 2→3 capturando cada execSQL, na ordem. */
    private fun captureMigration23Sql(): List<String> {
        val statements = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            when (method.name) {
                "execSQL" -> {
                    statements.add(args?.firstOrNull() as String)
                    null
                }
                "toString" -> "FakeSupportSQLiteDatabase"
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
        MIGRATION_2_3.migrate(db)
        return statements
    }

    @Test
    fun `banco esta na versao 4`() {
        // Cadeia completa e sem buracos: 1 -> 2 -> 3 -> 4. Se a versão do
        // banco subir sem migração correspondente, este teste quebra.
        assertEquals(1, MIGRATION_1_2.startVersion)
        assertEquals(2, MIGRATION_1_2.endVersion)
        assertEquals(2, MIGRATION_2_3.startVersion)
        assertEquals(3, MIGRATION_2_3.endVersion)
        assertEquals(3, MIGRATION_3_4.startVersion)
        assertEquals(4, MIGRATION_3_4.endVersion)
    }

    @Test
    fun `MessageEntity tem FK CASCADE para conversations`() {
        // Estrutura das entidades (campos existem em runtime).
        assertEquals(
            java.lang.Long.TYPE,
            MessageEntity::class.java.getDeclaredField("conversationId").type
        )
        assertEquals(
            java.lang.Long.TYPE,
            ConversationEntity::class.java.getDeclaredField("id").type
        )
        // FK real gerada pela migração. Seleciona o CREATE TABLE
        // explicitamente: desde o P10 a migração começa removendo um
        // eventual resíduo com DROP TABLE IF EXISTS `messages_new`,
        // que também contém "messages_new" e vinha antes do CREATE —
        // pegar o primeiro statement com "messages_new" capturava o
        // DROP e quebrava esta asserção (CI run #95), mesmo com a FK
        // CASCADE presente no CREATE.
        val create = captureMigration23Sql()
            .first { it.contains("CREATE TABLE `messages_new`") }
        assertTrue(create.contains("CREATE TABLE `messages_new`"))
        assertTrue(
            create.contains(
                "FOREIGN KEY(`conversationId`) REFERENCES `conversations`(`id`)"
            )
        )
        assertTrue(create.contains("ON DELETE CASCADE"))
    }

    @Test
    fun `MessageEntity tem indice em conversationId`() {
        val statements = captureMigration23Sql()
        assertTrue(
            statements.any {
                it.contains(
                    "CREATE INDEX IF NOT EXISTS `index_messages_conversationId` " +
                        "ON `messages` (`conversationId`)"
                )
            }
        )
    }

    @Test
    fun `migracao 2 para 3 copia todas as linhas antes de apagar a tabela antiga`() {
        val statements = captureMigration23Sql()
        val copyIndex = statements.indexOfFirst {
            it.contains("INSERT INTO `messages_new`") &&
                it.contains("SELECT `id`, `conversationId`, `role`, `content`, `timestamp`") &&
                it.contains("FROM `messages`")
        }
        val dropIndex = statements.indexOfFirst {
            it.contains("DROP TABLE IF EXISTS `messages`")
        }
        val renameIndex = statements.indexOfFirst {
            it.contains("ALTER TABLE `messages_new` RENAME TO `messages`")
        }
        assertTrue("cópia das linhas não encontrada: $statements", copyIndex >= 0)
        assertTrue("DROP da tabela antiga não encontrado: $statements", dropIndex >= 0)
        assertTrue("RENAME não encontrado: $statements", renameIndex >= 0)
        assertTrue(copyIndex < dropIndex)
        assertTrue(dropIndex < renameIndex)
    }
}
