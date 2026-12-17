package com.nevi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nevi.app.ui.theme.NeviTheme
import com.nevi.app.ui.theme.neviBackground
import com.nevi.app.ui.theme.neviTextPrimary
import com.nevi.app.ui.theme.neviTextSecondary
import kotlinx.coroutines.delay

/**
 * SOMENTE DEBUG — protótipo independente da mascote dinâmica
 * (Compose Canvas, 2026-12-16). Não entra no release, não substitui
 * a mascote atual e não altera fluxo/estados do app. Cicla as
 * expressões do protótipo (2,8s cada) e mostra comparação lado a
 * lado com a imagem atual para aprovação visual de Victor.
 */
class MascotPrototypeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NeviTheme {
                var expression by remember {
                    mutableStateOf(NeviPrototypeExpression.IDLE)
                }
                LaunchedEffect(Unit) {
                    val cycle = NeviPrototypeExpression.values().toList()
                    var index = 0
                    while (true) {
                        expression = cycle[index % cycle.size]
                        index++
                        delay(2800)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(neviBackground())
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Protótipo mascote dinâmica (debug)",
                        color = neviTextPrimary(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = expression.label,
                        color = neviTextSecondary(),
                        fontSize = 15.sp,
                        modifier = Modifier.testTag("nevi_prototype_expression")
                    )
                    NeviDynamicMascotPrototype(
                        expression = expression,
                        modifier = Modifier
                            .size(340.dp)
                            .testTag("nevi_prototype_mascot")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(
                                painter = painterResource(R.drawable.nevi_mascot),
                                contentDescription = "Mascote atual (imagem)",
                                modifier = Modifier
                                    .size(120.dp)
                                    .clip(CircleShape)
                            )
                            Text(
                                text = "Atual (imagem)",
                                color = neviTextSecondary(),
                                fontSize = 13.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            // Comparação estática: uma só instância animada
                            // (a grande) — metade da carga de desenho no
                            // emulador/JOVI, sem mudar a aparência.
                            NeviDynamicMascotPrototype(
                                expression = NeviPrototypeExpression.IDLE,
                                modifier = Modifier.size(120.dp),
                                animated = false
                            )
                            Text(
                                text = "Protótipo (Canvas)",
                                color = neviTextSecondary(),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
