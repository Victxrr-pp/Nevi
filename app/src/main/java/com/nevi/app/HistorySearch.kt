package com.nevi.app

/**
 * Busca no histórico (Etapa A.3): LIKE sobre título e conteúdo das
 * mensagens, com escape de %, _ e \ para a busca ser literal.
 * Sem FTS/migração nesta etapa: o histórico é local e pequeno; LIKE
 * com escape é honesto e não arrisca o banco. Documentado no README.
 */
object HistorySearch {
    /** Padrão LIKE literal: %termo% com curingas do usuário escapados. */
    fun likePattern(query: String): String {
        val escaped = query.trim()
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return "%$escaped%"
    }

    /** Título válido para renomear: aparado, 1..60 caracteres. */
    fun cleanTitle(raw: String): String? =
        raw.trim().replace(Regex("\\s+"), " ").take(60)
            .takeIf { it.isNotBlank() }
}
