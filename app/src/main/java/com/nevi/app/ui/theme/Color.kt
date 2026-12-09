package com.nevi.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Fundo escuro premium (cinza-azulado muito escuro, não preto puro)
val NeviDarkBackground = Color(0xFF0B1014)
// Superfície / cartões escuros
val NeviSurface = Color(0xFF121A20)
// Verde Neon do Nevi
val NeviNeonGreen = Color(0xFF00FFAA)
// Ciano do Nevi
val NeviCyan = Color(0xFF00E5FF)
// Vidro escuro dos balões do Nevi
val NeviGlass = Color(0xFF1A2228)
// Borda sutil
val NeviBorder = Color(0xFF2A3A42)
// Cinza para caixas de texto (mantido por compatibilidade)
val NeviGray = Color(0xFF1E2623)
val NeviTextPrimary = Color(0xFFFFFFFF)
val NeviTextSecondary = Color(0xFFA0B0A8)
// Cores claras, estilo Muse (modo claro)
val NeviLightBackground = Color(0xFFF7F7F5)
val NeviLightSurface = Color(0xFFFFFFFF)
val NeviLightGlass = Color(0xFFFFFFFF)
val NeviLightTextPrimary = Color(0xFF1A1A1A)
val NeviLightTextSecondary = Color(0xFF6B7280)
val NeviLightBorder = Color(0xFFE5E7EB)
val NeviAccentDark = Color(0xFF009966)

// Gradiente verde neon -> ciano, usado no balão do usuário e no botão de enviar
val UserBubbleGradient = Brush.linearGradient(
    colors = listOf(NeviNeonGreen, NeviCyan)
)
