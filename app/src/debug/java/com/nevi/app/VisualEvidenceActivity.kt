package com.nevi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nevi.app.ui.theme.NeviDarkBackground
import com.nevi.app.ui.theme.NeviTheme
import com.nevi.app.ui.theme.UserBubbleGradient
import com.nevi.app.ui.theme.neviBackground
import com.nevi.app.ui.theme.neviBorder
import com.nevi.app.ui.theme.neviGlass
import com.nevi.app.ui.theme.neviTextPrimary
import com.nevi.app.ui.theme.neviTextSecondary
import kotlinx.coroutines.delay

/**
 * SOMENTE DEBUG — harness de evidência visual do refinamento
 * (2026-12-16). Não entra no release. Cicla a mascote animada pelos
 * estados reais da conversa (IDLE -> THINKING -> RESPONDING ->
 * COMPLETED, 3s cada) e mostra balões curto/longo com a mesma regra
 * de largura adaptativa, para screenshot/gravação no emulador.
 * Os estados aqui são dirigidos pelo harness (rotulado); na conversa
 * real quem dirige é o ChatViewModel.
 */
class VisualEvidenceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NeviTheme {
                var status by remember { mutableStateOf(NeviStatus.IDLE) }
                LaunchedEffect(Unit) {
                    val cycle = listOf(
                        NeviStatus.IDLE,
                        NeviStatus.THINKING,
                        NeviStatus.RESPONDING,
                        NeviStatus.COMPLETED
                    )
                    var index = 0
                    while (true) {
                        status = cycle[index % cycle.size]
                        index++
                        delay(3000)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(neviBackground())
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NeviMascot(status = status)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = status.message,
                        color = neviTextSecondary(),
                        fontSize = 14.sp,
                        modifier = Modifier.testTag("nevi_visual_status")
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    // Balões de evidência: mesma regra da conversa
                    // (wrap-content com teto proporcional).
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val bubbleMaxWidth = neviBubbleMaxWidthDp(maxWidth.value).dp
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = bubbleMaxWidth)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 20.dp, topEnd = 20.dp,
                                                bottomStart = 20.dp, bottomEnd = 4.dp
                                            )
                                        )
                                        .background(UserBubbleGradient)
                                        .padding(horizontal = 18.dp, vertical = 14.dp)
                                        .testTag("nevi_visual_bubble_short")
                                ) {
                                    Text(
                                        text = "oi!",
                                        color = NeviDarkBackground,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = bubbleMaxWidth)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 20.dp, topEnd = 20.dp,
                                                bottomStart = 20.dp, bottomEnd = 4.dp
                                            )
                                        )
                                        .background(UserBubbleGradient)
                                        .padding(horizontal = 18.dp, vertical = 14.dp)
                                        .testTag("nevi_visual_bubble_long")
                                ) {
                                    Text(
                                        text = "Esta é uma mensagem longa de evidência: ela deve " +
                                            "respeitar a largura máxima proporcional e quebrar " +
                                            "linhas naturalmente, com acentos (ação, coração) " +
                                            "e cirílico (привет) na Manrope.",
                                        color = NeviDarkBackground,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                val shape = RoundedCornerShape(
                                    topStart = 20.dp, topEnd = 20.dp,
                                    bottomStart = 4.dp, bottomEnd = 20.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = bubbleMaxWidth)
                                        .clip(shape)
                                        .background(neviGlass())
                                        .border(1.dp, neviBorder().copy(alpha = 0.6f), shape)
                                        .padding(horizontal = 18.dp, vertical = 14.dp)
                                ) {
                                    Text(
                                        text = "Oi, eu sou a Nevi! Que bom te ver por aqui…",
                                        color = neviTextPrimary(),
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp,
                                        fontWeight = FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
