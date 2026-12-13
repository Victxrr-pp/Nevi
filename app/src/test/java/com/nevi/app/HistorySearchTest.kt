package com.nevi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Busca/renomear (Etapa A.3) — lógica pura. */
class HistorySearchTest {
    @Test
    fun `padrao LIKE escapa curingas do usuario`() {
        assertEquals("%oi%", HistorySearch.likePattern(" oi "))
        assertEquals("%100\\%%", HistorySearch.likePattern("100%"))
        assertEquals("%a\\_b%", HistorySearch.likePattern("a_b"))
        assertEquals("%a\\\\b%", HistorySearch.likePattern("a\\b"))
    }

    @Test
    fun `titulo limpo apara colapsa espacos e limita`() {
        assertEquals("Meu chat", HistorySearch.cleanTitle("  Meu   chat  "))
        assertNull(HistorySearch.cleanTitle("   "))
        assertEquals(60, HistorySearch.cleanTitle("x".repeat(100))!!.length)
    }
}
