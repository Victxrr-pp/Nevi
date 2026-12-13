package com.nevi.app

import org.junit.Assert.assertEquals
import org.junit.Test

/** Status dinâmico: mapeamento estado real → mensagem (puro). */
class NeviStatusTest {

    @Test
    fun ociosaMostraEsperandoVoce() {
        val status = neviStatus(isLoading = false, streamingText = null, justCompleted = false)
        assertEquals(NeviStatus.IDLE, status)
        assertEquals("Nevi está esperando você", status.message)
    }

    @Test
    fun carregandoSemTokenMostraPensando() {
        val status = neviStatus(isLoading = true, streamingText = null, justCompleted = false)
        assertEquals(NeviStatus.THINKING, status)
        assertEquals("Pensando em uma resposta...", status.message)
    }

    @Test
    fun streamingComTokenMostraRespondendo() {
        val status = neviStatus(isLoading = true, streamingText = "Olá", justCompleted = false)
        assertEquals(NeviStatus.RESPONDING, status)
        assertEquals("Respondendo...", status.message)
    }

    @Test
    fun nuncaRespondendoSemGeracao() {
        // Sem token de streaming, nenhum estado vira RESPONDING.
        for (loading in listOf(true, false)) {
            for (completed in listOf(true, false)) {
                val status = neviStatus(loading, streamingText = "", justCompleted = completed)
                assertEquals(false, status == NeviStatus.RESPONDING)
            }
        }
    }

    @Test
    fun concluidoMostraProntinhoEDepoisVoltaOciosa() {
        assertEquals(
            NeviStatus.COMPLETED,
            neviStatus(isLoading = false, streamingText = null, justCompleted = true)
        )
        assertEquals("Prontinho!", NeviStatus.COMPLETED.message)
        // justCompleted limpo (após o breve período) → ociosa de novo.
        assertEquals(
            NeviStatus.IDLE,
            neviStatus(isLoading = false, streamingText = null, justCompleted = false)
        )
    }

    @Test
    fun novoEnvioPrevaleceSobreProntinho() {
        assertEquals(
            NeviStatus.THINKING,
            neviStatus(isLoading = true, streamingText = null, justCompleted = true)
        )
        assertEquals(
            NeviStatus.RESPONDING,
            neviStatus(isLoading = true, streamingText = "Oi", justCompleted = true)
        )
    }

    @Test
    fun estadosFuturosNaoSaoProduzidosHoje() {
        // Sem web search/ferramentas, o mapeamento nunca produz os
        // estados futuros — nada de fingir atividade inexistente.
        val futuros = setOf(
            NeviStatus.READING_MESSAGE,
            NeviStatus.SEARCHING_WEB,
            NeviStatus.EXECUTING_TASK,
            NeviStatus.WAITING_EXTERNAL
        )
        for (loading in listOf(true, false)) {
            for (streaming in listOf(null, "", "token")) {
                for (completed in listOf(true, false)) {
                    val status = neviStatus(loading, streaming, completed)
                    assertEquals(false, status in futuros)
                }
            }
        }
    }
}
