package com.nevi.app.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migração 1 -> 2, sem perda de dados (substitui fallbackToDestructiveMigration).
 *
 * Limitação conhecida e documentada: o schema exato da v1 não é
 * recuperável via API do GitHub (get_file_contents só aceita branch/tag,
 * não SHA de commit antigo), por isso esta migração é defensiva:
 * - cria a tabela `conversations` se ela ainda não existir;
 * - adiciona a coluna `conversationId` em `messages` apenas se ela
 *   ainda não existir (é a mudança indicada pelo comentário
 *   "NOVO: Liga a mensagem ao chat" em MessageEntity).
 * Nenhuma linha existente é apagada. Se a v1 tiver outras diferenças
 * de schema, o Room vai falhar na validação em vez de apagar dados
 * silenciosamente — o que é o comportamento seguro desejado.
 */
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `conversations` " +
                "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)"
        )
        var hasConversationId = false
        db.query("PRAGMA table_info(`messages`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIndex >= 0 && cursor.getString(nameIndex) == "conversationId") {
                    hasConversationId = true
                }
            }
        }
        if (!hasConversationId) {
            db.execSQL(
                "ALTER TABLE `messages` ADD COLUMN `conversationId` INTEGER NOT NULL DEFAULT 0"
            )
        }
        // P10: mensagens legadas sem conversa (conversationId=0 ou
        // apontando para conversa inexistente) ganham uma conversa
        // "legada" pai — sem isso a FK da v3 travaria a abertura.
        db.execSQL(
            "INSERT OR IGNORE INTO `conversations` (`id`, `title`, `timestamp`) " +
                "SELECT DISTINCT `conversationId`, 'Conversa legada', 0 FROM `messages` " +
                "WHERE `conversationId` NOT IN (SELECT `id` FROM `conversations`)"
        )
    }
}

/**
 * Migração 2 -> 3: FK CASCADE + índice em conversationId.
 * Recria a tabela `messages` com a foreign key (apagar uma conversa
 * apaga as mensagens dela) e o índice. Copia TODAS as linhas — nenhuma
 * mensagem é apagada. Se a cópia falhar, a migração falha e o Room
 * não abre o banco em estado parcial.
 */
val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Pais para órfãs antes da FK (P10) e limpeza de resíduo de
        // tentativa interrompida: a fonte da verdade é `messages`.
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `conversations` " +
                "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT OR IGNORE INTO `conversations` (`id`, `title`, `timestamp`) " +
                "SELECT DISTINCT `conversationId`, 'Conversa legada', 0 FROM `messages` " +
                "WHERE `conversationId` NOT IN (SELECT `id` FROM `conversations`)"
        )
        db.execSQL("DROP TABLE IF EXISTS `messages_new`")
        db.execSQL(
            "CREATE TABLE `messages_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`conversationId` INTEGER NOT NULL, " +
                "`role` TEXT NOT NULL, `content` TEXT NOT NULL, " +
                "`timestamp` INTEGER NOT NULL, " +
                "FOREIGN KEY(`conversationId`) REFERENCES `conversations`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL(
            "INSERT INTO `messages_new` (`id`, `conversationId`, `role`, `content`, `timestamp`) " +
                "SELECT `id`, `conversationId`, `role`, `content`, `timestamp` FROM `messages`"
        )
        db.execSQL("DROP TABLE IF EXISTS `messages`")
        db.execSQL("ALTER TABLE `messages_new` RENAME TO `messages`")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_messages_conversationId` " +
                "ON `messages` (`conversationId`)"
        )
    }
}

/**
 * Migração 3 -> 4 (Etapa A.1): coluna `incomplete` em `messages` para
 * marcar resposta parcial de stream interrompido/cancelado. Linhas
 * existentes são completas (DEFAULT 0); nenhuma linha é apagada.
 */
val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `messages` ADD COLUMN `incomplete` INTEGER NOT NULL DEFAULT 0"
        )
    }
}

/**
 * Migração 4 -> 5: flag `titleManuallyRenamed` em `conversations`.
 * Aditiva, DEFAULT 0: títulos existentes ficam intactos e nenhuma
 * linha é apagada ou regenerada.
 */
val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `conversations` ADD COLUMN " +
                "`titleManuallyRenamed` INTEGER NOT NULL DEFAULT 0"
        )
    }
}
