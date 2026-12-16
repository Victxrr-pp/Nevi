package com.nevi.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nevi.app.R

/**
 * Tipografia da Nevi: Manrope (SIL OFL 1.1, licença em
 * assets/licenses/manrope-OFL.txt).
 *
 * Escolha (refinamento visual 2026-12-16): moderna, elegante e
 * acolhedora sem ser infantil; cobertura latino + latino estendido
 * (acentos do português), cirílico, grego e vietnamita; um único
 * arquivo variável leve (~165 KB, pesos 200-800) embutido no APK.
 * Limitação declarada: a Manrope não tem itálico verdadeiro — o
 * itálico do markdown é sintetizado pela plataforma.
 *
 * O arquivo da fonte é baixado em tempo de build com SHA-256 fixo
 * (tarefa downloadManropeFont no app/build.gradle.kts) porque o
 * canal de escrita no repositório só aceita texto UTF-8; o APK
 * final contém a fonte embutida e funciona offline.
 */
@OptIn(ExperimentalTextApi::class)
val NeviFontFamily = FontFamily(
    Font(
        R.font.manrope, FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        R.font.manrope, FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        R.font.manrope, FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        R.font.manrope, FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    ),
    Font(
        R.font.manrope, FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800))
    )
)

private fun neviStyle(
    weight: FontWeight,
    size: Int,
    lineHeight: Int,
    letterSpacing: Double = 0.0
) = TextStyle(
    fontFamily = NeviFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp
)

/** Escala completa na Manrope: mensagens, configurações e UI. */
val Typography = Typography(
    displayLarge = neviStyle(FontWeight.Bold, 40, 48),
    displayMedium = neviStyle(FontWeight.Bold, 34, 42),
    displaySmall = neviStyle(FontWeight.Bold, 30, 38),
    headlineLarge = neviStyle(FontWeight.Bold, 28, 36),
    headlineMedium = neviStyle(FontWeight.SemiBold, 24, 32),
    headlineSmall = neviStyle(FontWeight.SemiBold, 22, 30),
    titleLarge = neviStyle(FontWeight.SemiBold, 20, 28),
    titleMedium = neviStyle(FontWeight.SemiBold, 17, 24, 0.1),
    titleSmall = neviStyle(FontWeight.SemiBold, 15, 21, 0.1),
    bodyLarge = neviStyle(FontWeight.Normal, 16, 24, 0.2),
    bodyMedium = neviStyle(FontWeight.Normal, 15, 22, 0.2),
    bodySmall = neviStyle(FontWeight.Normal, 13, 19, 0.2),
    labelLarge = neviStyle(FontWeight.SemiBold, 14, 20, 0.1),
    labelMedium = neviStyle(FontWeight.Medium, 12, 17, 0.3),
    labelSmall = neviStyle(FontWeight.Medium, 11, 15, 0.4)
)
