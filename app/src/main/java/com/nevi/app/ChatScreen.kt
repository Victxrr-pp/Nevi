package com.nevi.app

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nevi.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viewModel: ChatViewModel = viewModel()) {
    var inputText by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }

    val messages = viewModel.messages
    val conversations = viewModel.conversations
    val isLoading = viewModel.isLoading.value
    val context = LocalContext.current

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false }, viewModel = viewModel)
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = NeviDarkBackground,
                    modifier = Modifier.width(300.dp)
                ) {
                    // Cabeçalho do menu: esfera do Nevi + "Nevi AI"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlitchLogo(size = 48.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                "Nevi AI",
                                color = NeviTextPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Sua IA. Sua companhia.",
                                color = NeviTextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            viewModel.createNewChat()
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Outlined.AddCircleOutline, contentDescription = "Novo Chat", tint = NeviCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Novo Chat", color = NeviCyan, fontSize = 16.sp)
                    }

                    Divider(color = NeviBorder, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))

                    LazyColumn(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(conversations) { chat ->
                            val isSelected = viewModel.currentChatId.value == chat.id
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(
                                        if (isSelected) NeviNeonGreen.copy(alpha = 0.18f)
                                        else Color.Transparent
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) NeviNeonGreen.copy(alpha = 0.4f)
                                        else Color.Transparent,
                                        shape = RoundedCornerShape(24.dp)
                                    )
                                    .clickable {
                                        viewModel.selectChat(chat.id)
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = chat.title,
                                    color = if (isSelected) NeviNeonGreen else NeviTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NeviDarkBackground)
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Icon(Icons.Outlined.Menu, contentDescription = "Menu", tint = NeviNeonGreen)
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Configurações", tint = NeviTextSecondary)
                    }
                }

                // LOGO COM EFEITO GLITCH (N -> V -> N)
                GlitchLogo()

                Spacer(modifier = Modifier.height(16.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(messages) { msg ->
                        val isUser = msg.role == "user"

                        // ANIMAÇÃO ESTILO WHATSAPP (Desliza e aparece)
                        AnimatedVisibility(
                            visible = true,
                            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                            ) {
                                val bubbleShape = RoundedCornerShape(
                                    topStart = 20.dp,
                                    topEnd = 20.dp,
                                    bottomStart = if (isUser) 20.dp else 4.dp,
                                    bottomEnd = if (isUser) 4.dp else 20.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .clip(bubbleShape)
                                        .then(
                                            if (isUser) {
                                                Modifier.background(UserBubbleGradient)
                                            } else {
                                                Modifier
                                                    .background(NeviGlass)
                                                    .border(1.dp, NeviBorder.copy(alpha = 0.6f), bubbleShape)
                                            }
                                        )
                                        .padding(horizontal = 18.dp, vertical = 14.dp)
                                ) {
                                    Text(
                                        text = msg.content,
                                        color = if (isUser) NeviDarkBackground else NeviTextPrimary,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp
                                    )
                                }
                            }
                        }
                    }

                    // INDICADOR DE DIGITANDO (3 PONTINHOS)
                    if (isLoading) {
                        item {
                            TypingIndicator()
                        }
                    }
                }

                // BARRA DE DIGITAÇÃO FLUTUANTE
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp, top = 8.dp)
                        .shadow(8.dp, RoundedCornerShape(28.dp), spotColor = NeviNeonGreen.copy(alpha = 0.35f))
                        .background(NeviSurface.copy(alpha = 0.92f), RoundedCornerShape(28.dp))
                        .border(1.dp, NeviBorder.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Digite algo...", color = NeviTextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = NeviTextPrimary,
                            unfocusedTextColor = NeviTextPrimary,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val hasText = inputText.isNotBlank()
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .alpha(if (hasText) 1f else 0.4f)
                            .shadow(
                                elevation = if (hasText) 12.dp else 4.dp,
                                shape = CircleShape,
                                spotColor = NeviNeonGreen
                            )
                            .clip(CircleShape)
                            .background(UserBubbleGradient)
                            .clickable(enabled = !isLoading && hasText) {
                                viewModel.sendMessage(inputText, context)
                                inputText = ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Send,
                            contentDescription = "Enviar",
                            tint = NeviDarkBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

// COMPONENTE DO LOGO ANIMADO (N -> V -> N)
@Composable
fun GlitchLogo(size: Dp = 90.dp) {
    var isGlitch by remember { mutableStateOf(false) }
    var showV by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(4000) // Espera 4 segundos
            isGlitch = true
            delay(150) // Duração do glitch
            showV = true
            delay(1500) // Tempo mostrando V
            showV = false
            isGlitch = true
            delay(150) // Duração do glitch voltando pro N
            isGlitch = false
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isGlitch) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 300f),
        label = "glitch_scale"
    )

    // Aurora difusa verde/ciano atrás da esfera
    Box(
        modifier = Modifier.size(size + 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size + 20.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            NeviNeonGreen.copy(alpha = 0.45f),
                            NeviCyan.copy(alpha = 0.22f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .size(size)
                .scale(scale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(NeviCyan.copy(alpha = 0.5f), NeviNeonGreen, NeviDarkBackground)
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (showV) "V" else "N",
                color = if (showV || isGlitch) NeviCyan else Color.White,
                fontSize = (size.value * 0.4f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// COMPONENTE DE DIGITAÇÃO (3 PONTINHOS)
@Composable
fun TypingIndicator() {
    Row(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val transition = rememberInfiniteTransition(label = "typing")
        val dot1 by transition.animateFloat(
            initialValue = 0f, targetValue = -10f,
            animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "dot1"
        )
        val dot2 by transition.animateFloat(
            initialValue = 0f, targetValue = -10f,
            animationSpec = infiniteRepeatable(tween(500, delayMillis = 150), RepeatMode.Reverse), label = "dot2"
        )
        val dot3 by transition.animateFloat(
            initialValue = 0f, targetValue = -10f,
            animationSpec = infiniteRepeatable(tween(500, delayMillis = 300), RepeatMode.Reverse), label = "dot3"
        )

        Box(
            modifier = Modifier.size(8.dp).offset(y = dot1.dp).background(NeviNeonGreen, CircleShape)
        )
        Box(
            modifier = Modifier.size(8.dp).offset(y = dot2.dp).background(NeviNeonGreen, CircleShape)
        )
        Box(
            modifier = Modifier.size(8.dp).offset(y = dot3.dp).background(NeviNeonGreen, CircleShape)
        )
    }
}
