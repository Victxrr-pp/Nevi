package com.nevi.app

import kotlin.math.PI
import kotlin.math.sin

/**
 * Parâmetros de movimento da mascote por estado REAL da conversa
 * (refinamento visual 2026-12-16). Funções puras, testáveis em JVM:
 * a animação em si vive no Compose (ChatScreen.NeviMascot), sobre a
 * imagem real nevi_mascot.png — nada desenhado em Canvas.
 *
 * Cada estado tem assinatura própria e discreta:
 * - IDLE: flutuação ampla e lenta, respiração luminosa suave;
 * - THINKING: flutuação curta, inclinação concentrada, brilho ciano;
 * - RESPONDING: balanço mais vivo (componente rápida), brilho forte;
 * - COMPLETED: pop satisfeito (escala) + anel de conclusão.
 * Nenhum parâmetro finge atividade: estados futuros (pesquisa web,
 * ferramenta) caem no comportamento ocioso até existirem de verdade.
 */
data class NeviMascotMotion(
    /** Amplitude da flutuação lenta, em dp. */
    val floatAmplitudeDp: Float,
    /** Amplitude do balanço rápido (respondendo), em dp. */
    val livelyAmplitudeDp: Float,
    /** Inclinação máxima, em graus. */
    val tiltDegrees: Float,
    /** Intensidade base do brilho esmeralda/turquesa (0..1). */
    val glowStrength: Float,
    /** 0 = brilho esmeralda, 1 = brilho turquesa/ciano. */
    val glowCyanMix: Float,
    /** Escala alvo (pop de conclusão > 1). */
    val targetScale: Float
)

fun neviMascotMotion(status: NeviStatus): NeviMascotMotion = when (status) {
    NeviStatus.THINKING -> NeviMascotMotion(
        floatAmplitudeDp = 2.5f,
        livelyAmplitudeDp = 0f,
        tiltDegrees = 2.2f,
        glowStrength = 0.75f,
        glowCyanMix = 0.85f,
        targetScale = 1.0f
    )
    NeviStatus.RESPONDING -> NeviMascotMotion(
        floatAmplitudeDp = 3.5f,
        livelyAmplitudeDp = 2.5f,
        tiltDegrees = 1.2f,
        glowStrength = 1.0f,
        glowCyanMix = 0.35f,
        targetScale = 1.02f
    )
    NeviStatus.COMPLETED -> NeviMascotMotion(
        floatAmplitudeDp = 4f,
        livelyAmplitudeDp = 0f,
        tiltDegrees = 0f,
        glowStrength = 1.0f,
        glowCyanMix = 0.15f,
        targetScale = 1.07f
    )
    // IDLE e estados futuros ainda inexistentes: comportamento ocioso.
    else -> NeviMascotMotion(
        floatAmplitudeDp = 6f,
        livelyAmplitudeDp = 0f,
        tiltDegrees = 0.8f,
        glowStrength = 0.55f,
        glowCyanMix = 0.45f,
        targetScale = 1.0f
    )
}

/**
 * Piscada natural: dentro de um ciclo normalizado [0,1), devolve
 * 0 quase sempre e um pulso triangular breve perto do fim do ciclo.
 * Aplicada como compressão vertical sutil da imagem real (máx. 6%),
 * sem redesenhar rosto nem deformar a esfera de forma perceptível.
 */
fun neviBlinkFactor(cyclePhase: Float): Float {
    val phase = cyclePhase - cyclePhase.toInt()
    val start = 0.90f
    val peak = 0.94f
    val end = 0.98f
    return when {
        phase < start || phase > end -> 0f
        phase < peak -> (phase - start) / (peak - start)
        else -> 1f - (phase - peak) / (end - peak)
    }
}

/** Deslocamento vertical (dp) da flutuação para uma fase [0,1). */
fun neviFloatOffsetDp(motion: NeviMascotMotion, cyclePhase: Float): Float {
    val slow = sin(cyclePhase * 2f * PI.toFloat())
    val lively = sin(cyclePhase * 4f * PI.toFloat())
    return -(slow * motion.floatAmplitudeDp + lively * motion.livelyAmplitudeDp)
}

/** Respiração luminosa: multiplicador 0.75..1.0 do brilho. */
fun neviGlowBreath(cyclePhase: Float): Float =
    0.875f + 0.125f * sin(cyclePhase * 2f * PI.toFloat())
