package com.nevi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NeviMascotMotionTest {

    @Test
    fun estadosReaisTemAssinaturasDistintas() {
        val idle = neviMascotMotion(NeviStatus.IDLE)
        val thinking = neviMascotMotion(NeviStatus.THINKING)
        val responding = neviMascotMotion(NeviStatus.RESPONDING)
        val completed = neviMascotMotion(NeviStatus.COMPLETED)
        // Ociosa flutua mais; pensando inclina e puxa pro ciano;
        // respondendo tem balanço vivo; concluída dá o pop.
        assertTrue(idle.floatAmplitudeDp > thinking.floatAmplitudeDp)
        assertTrue(thinking.tiltDegrees > idle.tiltDegrees)
        assertTrue(thinking.glowCyanMix > responding.glowCyanMix)
        assertTrue(responding.livelyAmplitudeDp > 0f)
        assertEquals(0f, idle.livelyAmplitudeDp, 0f)
        assertTrue(completed.targetScale > 1f)
        assertTrue(responding.glowStrength >= idle.glowStrength)
    }

    @Test
    fun estadosFuturosNaoFingemAtividade() {
        val idle = neviMascotMotion(NeviStatus.IDLE)
        for (future in listOf(
            NeviStatus.READING_MESSAGE,
            NeviStatus.SEARCHING_WEB,
            NeviStatus.EXECUTING_TASK,
            NeviStatus.WAITING_EXTERNAL
        )) {
            assertEquals(idle, neviMascotMotion(future))
        }
    }

    @Test
    fun piscadaEBreveESoNoFimDoCiclo() {
        assertEquals(0f, neviBlinkFactor(0f), 0.001f)
        assertEquals(0f, neviBlinkFactor(0.5f), 0.001f)
        assertEquals(1f, neviBlinkFactor(0.94f), 0.001f)
        assertEquals(0f, neviBlinkFactor(0.99f), 0.001f)
        // Ciclos seguintes repetem o padrão.
        assertEquals(1f, neviBlinkFactor(2.94f), 0.001f)
    }

    @Test
    fun flutuacaoERespiracaoFicamNosLimites() {
        val responding = neviMascotMotion(NeviStatus.RESPONDING)
        var phase = 0f
        while (phase < 1f) {
            val offset = neviFloatOffsetDp(responding, phase)
            assertTrue(
                kotlin.math.abs(offset) <=
                    responding.floatAmplitudeDp + responding.livelyAmplitudeDp + 0.001f
            )
            val breath = neviGlowBreath(phase)
            assertTrue(breath in 0.75f..1.0f)
            phase += 0.01f
        }
    }

    @Test
    fun larguraMaximaDoBalaoEProporcional() {
        assertEquals(85f, neviBubbleMaxWidthDp(100f), 0.001f)
        assertEquals(306f, neviBubbleMaxWidthDp(360f), 0.001f)
        assertTrue(NEVI_BUBBLE_MAX_FRACTION in 0.5f..0.95f)
    }
}
