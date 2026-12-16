package com.nevi.app

/**
 * Largura máxima do balão de mensagem (refinamento visual
 * 2026-12-16): fração da largura disponível, nunca dimensão fixa.
 * O balão em si usa wrap-content (widthIn com este teto), então
 * mensagens curtas geram balões compactos e mensagens longas
 * quebram linhas naturalmente até este limite — inclusive com
 * fonte grande do sistema, porque o teto é proporcional à tela.
 */
const val NEVI_BUBBLE_MAX_FRACTION = 0.85f

fun neviBubbleMaxWidthDp(containerWidthDp: Float): Float =
    containerWidthDp * NEVI_BUBBLE_MAX_FRACTION
