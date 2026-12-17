package com.nevi.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * SOMENTE DEBUG — compatibilidade da tela de protótipo após a
 * integração aprovada (2026-12-17): o renderizador vive agora em
 * main (NeviDynamicMascot.kt, sem pés) e esta tela apenas o exibe
 * para comparação/evidência. Nenhuma cópia do desenho aqui.
 */
typealias NeviPrototypeExpression = NeviMascotExpression

@Composable
fun NeviDynamicMascotPrototype(
    expression: NeviPrototypeExpression,
    modifier: Modifier = Modifier,
    animated: Boolean = true
) {
    NeviDynamicMascot(
        expression = expression,
        modifier = modifier,
        animated = animated
    )
}
