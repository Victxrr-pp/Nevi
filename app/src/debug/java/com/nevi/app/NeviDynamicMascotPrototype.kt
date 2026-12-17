package com.nevi.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * PROTÓTIPO INDEPENDENTE (somente debug, 2026-12-16): mascote
 * renderizada dinamicamente em Compose Canvas, sem PNG/GIF.
 * NÃO substitui a mascote atual; aguarda aprovação visual de Victor.
 *
 * Construção em camadas para volume/vidro, não desenho chapado:
 * glow ambiente, anel orbital (trás/frente = profundidade), casca
 * de vidro com gradientes radiais deslocados, núcleo escuro interno,
 * nebulosas internas translúcidas, rosto paramétrico com glow
 * (luz vazando de dentro), reflexo especular e crescente de vidro
 * SOBRE o rosto (integração), rim light esmeralda/turquesa,
 * bounce inferior, pezinhos e poeira luminosa.
 *
 * Desempenho: ~60 operações de desenho/frame, brushes lembrados por
 * tamanho, sem blur de máscara (glow = traços múltiplos translúcidos,
 * barato em GPU), sem alocação relevante por frame além de Offsets.
 * AGSL/RuntimeShader avaliado e descartado nesta fase: exige API 33+
 * e o ganho não compensa o risco/duplicação de caminho agora.
 */
enum class NeviPrototypeExpression(val label: String) {
    IDLE("Ociosa / feliz"),
    BLINK("Piscando"),
    THINKING("Pensando"),
    RESPONDING("Respondendo"),
    COMPLETED("Concluída / satisfeita")
}

private val Emerald = Color(0xFF00E6A0)
private val Turquoise = Color(0xFF00DCC8)
private val Mint = Color(0xFFBFFFF0)
private val DeepCore = Color(0xFF010D0C)
private val MouthPink = Color(0xFFFFB3C4)

@Composable
fun NeviDynamicMascotPrototype(
    expression: NeviPrototypeExpression,
    modifier: Modifier = Modifier,
    animated: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "nevi-prototype")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val t = if (animated) phase else 0.18f
    // Brushes lembrados: criados uma vez por composição, não por frame
    // (centros relativos são aplicados via translação no desenho).
    val ambientBrush = remember {
        Brush.radialGradient(
            colors = listOf(Emerald.copy(alpha = 0.34f), Turquoise.copy(alpha = 0.12f), Color.Transparent)
        )
    }
    Canvas(modifier = modifier) {
        drawNeviPrototype(expression, t, ambientBrush)
    }
}

private fun DrawScope.drawNeviPrototype(
    expression: NeviPrototypeExpression,
    phase: Float,
    ambientBrush: Brush
) {
    val w = size.width
    val h = size.height
    val r = minOf(w, h) * 0.315f
    val floatY = sin(phase * 2f * PI.toFloat()) * r * 0.045f
    val cx = w / 2f
    val cy = h * 0.47f + floatY
    val center = Offset(cx, cy)
    val breath = 0.88f + 0.12f * sin(phase * 2f * PI.toFloat())
    val tilt = when (expression) {
        NeviPrototypeExpression.THINKING -> 2.4f
        NeviPrototypeExpression.RESPONDING -> sin(phase * 4f * PI.toFloat()) * 1.6f
        else -> sin(phase * 2f * PI.toFloat()) * 0.9f
    }

    // Glow ambiente + sombra de contato
    drawCircle(ambientBrush, radius = r * 1.62f * breath, center = center)
    drawOval(
        color = Color(0xFF00332A).copy(alpha = 0.20f),
        topLeft = Offset(cx - r * 0.74f, cy + r * 1.14f),
        size = Size(r * 1.48f, r * 0.24f)
    )
    // Poeira luminosa (posições determinísticas, sem alocação de lista)
    for (i in 0 until 22) {
        val ang = i * 2.399963f + phase * 0.35f
        val rr = r * (1.12f + (i % 5) * 0.09f)
        val px = cx + cos(ang) * rr
        val py = cy + sin(ang) * rr * 0.9f
        drawCircle(
            color = Mint.copy(alpha = 0.16f + (i % 4) * 0.07f),
            radius = r * (0.008f + (i % 3) * 0.005f),
            center = Offset(px, py)
        )
    }

    rotate(degrees = tilt, pivot = center) {
        // Anel orbital: metade de trás (profundidade)
        drawRingArc(cx, cy, r, startAngle = 180f, sweep = 180f, alpha = 0.38f)
        drawSphere(cx, cy, r, expression, phase, breath)
        // Pezinhos sob a esfera
        for (s in listOf(-1f, 1f)) {
            val foot = Path().apply {
                moveTo(cx + s * r * 0.30f, cy + r * 0.94f)
                quadraticBezierTo(cx + s * r * 0.62f, cy + r * 0.98f, cx + s * r * 0.58f, cy + r * 1.13f)
                quadraticBezierTo(cx + s * r * 0.38f, cy + r * 1.16f, cx + s * r * 0.24f, cy + r * 1.06f)
                close()
            }
            drawPath(foot, color = Color(0xFF06231F))
            drawPath(foot, color = Emerald.copy(alpha = 0.65f), style = Stroke(width = r * 0.022f))
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Mint.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(cx + s * r * 0.42f, cy + r * 1.0f),
                    radius = r * 0.14f
                ),
                radius = r * 0.14f,
                center = Offset(cx + s * r * 0.42f, cy + r * 1.0f)
            )
        }
        // Anel orbital: metade da frente, luminosa
        drawRingArc(cx, cy, r, startAngle = 0f, sweep = 180f, alpha = 0.95f)
    }
}

private fun DrawScope.drawRingArc(cx: Float, cy: Float, r: Float, startAngle: Float, sweep: Float, alpha: Float) {
    val ringW = r * 2.62f
    val ringH = r * 0.66f
    val topLeft = Offset(cx - ringW / 2f, cy + r * 0.34f - ringH / 2f)
    rotate(degrees = -14f, pivot = Offset(cx, cy + r * 0.34f)) {
        // glow do anel (traços múltiplos, sem blur caro)
        for ((widthMul, a) in listOf(3.2f to 0.10f, 2.0f to 0.20f, 1.0f to 0.92f)) {
            drawArc(
                brush = Brush.horizontalGradient(
                    listOf(Turquoise.copy(alpha = a * alpha), Mint.copy(alpha = a * alpha), Emerald.copy(alpha = a * alpha)),
                    startX = topLeft.x, endX = topLeft.x + ringW
                ),
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = Size(ringW, ringH),
                style = Stroke(width = r * 0.052f * widthMul, cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawSphere(
    cx: Float, cy: Float, r: Float,
    expression: NeviPrototypeExpression,
    phase: Float,
    breath: Float
) {
    val center = Offset(cx, cy)
    // Casca de vidro: gradiente radial deslocado p/ cima-esquerda
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF14524A),
                0.34f to Color(0xFF07332F),
                0.60f to Color(0xFF031B1B),
                0.80f to Color(0xFF04362C),
                0.93f to Color(0xFF00785C),
                1.0f to Color(0xFF00C48C)
            ),
            center = Offset(cx - r * 0.20f, cy - r * 0.24f),
            radius = r * 1.22f
        ),
        radius = r,
        center = center
    )
    val clip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r)) }
    clipPath(clip) {
        // Nebulosas internas (profundidade dentro do vidro)
        val wisps = listOf(
            Triple(-0.38f, 0.48f, 0.78f), Triple(0.48f, -0.34f, 0.62f),
            Triple(0.08f, 0.80f, 0.88f), Triple(-0.58f, -0.08f, 0.52f)
        )
        for ((ox, oy, rr) in wisps) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Emerald.copy(alpha = 0.30f * breath), Color.Transparent),
                    center = Offset(cx + ox * r, cy + oy * r),
                    radius = rr * r
                ),
                radius = rr * r,
                center = Offset(cx + ox * r, cy + oy * r)
            )
        }
        // Núcleo escuro interno (o "rosto" vive dentro dele)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to DeepCore,
                    0.72f to Color(0xFF021512),
                    0.92f to Color(0xFF06382E).copy(alpha = 0.85f),
                    1.0f to Color.Transparent
                ),
                center = Offset(cx, cy + r * 0.06f),
                radius = r * 0.84f
            ),
            radius = r * 0.84f,
            center = Offset(cx, cy + r * 0.06f)
        )
        // Luz interna atrás do rosto (vaza de dentro, integra)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Mint.copy(alpha = 0.20f * breath), Color.Transparent),
                center = Offset(cx, cy + r * 0.04f),
                radius = r * 0.66f
            ),
            radius = r * 0.66f,
            center = Offset(cx, cy + r * 0.04f)
        )

        drawFace(cx, cy, r, expression, phase)

        // Vidro SOBRE o rosto: especular + crescente + faixa diagonal
        val specCenter = Offset(
            cx - r * 0.44f + sin(phase * 2f * PI.toFloat()) * r * 0.03f,
            cy - r * 0.54f
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.88f), Mint.copy(alpha = 0.32f), Color.Transparent),
                center = specCenter,
                radius = r * 0.52f
            ),
            radius = r * 0.52f,
            center = specCenter
        )
        drawArc(
            color = Color.White.copy(alpha = 0.55f),
            startAngle = 150f, sweepAngle = 105f, useCenter = false,
            topLeft = Offset(cx - r * 0.93f, cy - r * 0.93f),
            size = Size(r * 1.86f, r * 1.86f),
            style = Stroke(width = r * 0.075f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Mint.copy(alpha = 0.38f),
            startAngle = 205f, sweepAngle = 70f, useCenter = false,
            topLeft = Offset(cx - r * 0.80f, cy - r * 0.80f),
            size = Size(r * 1.60f, r * 1.60f),
            style = Stroke(width = r * 0.045f, cap = StrokeCap.Round)
        )
        // Bounce inferior turquesa
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Turquoise.copy(alpha = 0.42f * breath), Color.Transparent),
                center = Offset(cx, cy + r * 1.02f),
                radius = r * 0.82f
            ),
            radius = r * 0.82f,
            center = Offset(cx, cy + r * 1.02f)
        )
    }
    // Rim light: arcos de borda com intensidades distintas
    val rim = listOf(
        Triple(145f, 115f, Mint.copy(alpha = 0.90f)),
        Triple(265f, 130f, Emerald.copy(alpha = 0.95f)),
        Triple(35f, 105f, Turquoise.copy(alpha = 0.70f))
    )
    for ((start, sweep, color) in rim) {
        drawArc(
            color = color.copy(alpha = color.alpha * 0.22f),
            startAngle = start, sweepAngle = sweep, useCenter = false,
            topLeft = Offset(cx - r, cy - r), size = Size(r * 2f, r * 2f),
            style = Stroke(width = r * 0.085f, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = start, sweepAngle = sweep, useCenter = false,
            topLeft = Offset(cx - r, cy - r), size = Size(r * 2f, r * 2f),
            style = Stroke(width = r * 0.034f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawFace(
    cx: Float, cy: Float, r: Float,
    expression: NeviPrototypeExpression,
    phase: Float
) {
    val blink = if (expression == NeviPrototypeExpression.BLINK) 1f
    else neviBlinkFactor((phase * 1.7f) % 1f)
    val eyeY = cy + r * 0.02f
    val eyeDx = r * 0.36f
    val eyeRx = r * 0.215f
    val baseRy = when (expression) {
        NeviPrototypeExpression.THINKING -> r * 0.105f
        NeviPrototypeExpression.COMPLETED -> r * 0.235f
        NeviPrototypeExpression.RESPONDING -> r * 0.195f
        else -> r * 0.185f
    }
    val eyeRy = (baseRy * (1f - blink * 0.90f)).coerceAtLeast(r * 0.018f)
    val gaze = if (expression == NeviPrototypeExpression.THINKING) r * 0.045f else 0f
    for (s in listOf(-1f, 1f)) {
        glowArc(
            center = Offset(cx + s * eyeDx + gaze, eyeY),
            rx = eyeRx, ry = eyeRy,
            startAngle = 180f, sweep = 180f,
            color = Mint, width = r * 0.085f
        )
    }
    val mouthY = cy + r * 0.40f
    when (expression) {
        NeviPrototypeExpression.THINKING -> glowArc(
            center = Offset(cx + r * 0.06f, mouthY), rx = r * 0.065f, ry = r * 0.065f,
            startAngle = 0f, sweep = 360f, color = MouthPink, width = r * 0.048f
        )
        NeviPrototypeExpression.RESPONDING, NeviPrototypeExpression.COMPLETED -> glowArc(
            center = Offset(cx, mouthY - r * 0.07f), rx = r * 0.135f, ry = r * 0.125f,
            startAngle = 15f, sweep = 150f, color = MouthPink, width = r * 0.058f
        )
        else -> glowArc(
            center = Offset(cx, mouthY - r * 0.05f), rx = r * 0.105f, ry = r * 0.095f,
            startAngle = 20f, sweep = 140f, color = MouthPink, width = r * 0.054f
        )
    }
    if (expression == NeviPrototypeExpression.COMPLETED) {
        // Faíscas de conclusão
        for (i in 0 until 6) {
            val ang = i * (PI.toFloat() / 3f) + phase * 2f
            val px = cx + cos(ang) * r * 1.08f
            val py = cy + sin(ang) * r * 1.08f
            drawCircle(Mint.copy(alpha = 0.85f), radius = r * 0.022f, center = Offset(px, py))
            drawCircle(Emerald.copy(alpha = 0.28f), radius = r * 0.05f, center = Offset(px, py))
        }
    }
}

/** Arco com glow em camadas (sem blur): halo largo -> núcleo brilhante. */
private fun DrawScope.glowArc(
    center: Offset, rx: Float, ry: Float,
    startAngle: Float, sweep: Float,
    color: Color, width: Float
) {
    val topLeft = Offset(center.x - rx, center.y - ry)
    val size = Size(rx * 2f, ry * 2f)
    for ((mul, alpha) in listOf(2.6f to 0.14f, 1.7f to 0.30f, 1.0f to 0.98f)) {
        drawArc(
            color = color.copy(alpha = alpha),
            startAngle = startAngle, sweepAngle = sweep, useCenter = false,
            topLeft = topLeft, size = size,
            style = Stroke(width = width * mul, cap = StrokeCap.Round)
        )
    }
}
