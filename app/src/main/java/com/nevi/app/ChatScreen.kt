package com.nevi.app

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
                    Text(
                        "Seus Chats",
                        color = NeviNeonGreen,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(16.dp)
                    )
                    
                    TextButton(
                        onClick = {
                            viewModel.createNewChat()
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Outlined.AddCircleOutline, contentDescription = "Novo Chat", tint = NeviCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Novo Chat", color = NeviCyan, fontSize = 16.sp)
                    }

                    Divider(color = NeviGray, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))

                    LazyColumn {
                        items(conversations) { chat ->
                            val isSelected = viewModel.currentChatId.value == chat.id
                            Text(
                                text = chat.title,
                                color = if (isSelected) NeviNeonGreen else NeviTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { 
                                        viewModel.selectChat(chat.id)
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(16.dp)
                            )
                        }
                    }
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NeviDarkBackground)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = if (isUser) NeviNeonGreen.copy(alpha=0.2f) else NeviGray),
                                    shape = RoundedCornerShape(
                                        topStart = 16.dp,
                                        topEnd = 16.dp,
                                        bottomStart = if (isUser) 16.dp else 4.dp,
                                        bottomEnd = if (isUser) 4.dp else 16.dp
                                    ),
                                    modifier = Modifier.fillMaxWidth(0.85f)
                                ) {
                                    Text(
                                        text = msg.content,
                                        color = NeviTextPrimary,
                                        modifier = Modifier.padding(16.dp),
                                        fontSize = 16.sp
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

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Digite algo...", color = NeviTextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeviNeonGreen,
                            unfocusedBorderColor = NeviGray,
                            focusedTextColor = NeviTextPrimary,
                            unfocusedTextColor = NeviTextPrimary,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            viewModel.sendMessage(inputText, context)
                            inputText = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeviNeonGreen),
                        shape = CircleShape,
                        modifier = Modifier.size(56.dp),
                        contentPadding = PaddingValues(0.dp),
                        enabled = !isLoading
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = "Enviar", tint = NeviDarkBackground)
                    }
                }
            }
        }
    }
}

// COMPONENTE DO LOGO ANIMADO (N -> V -> N)
@Composable
fun GlitchLogo() {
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
        targetValue = if (isGlitch) 1.1f else 1f,
        animationSpec = tween(100), label = "glitch_scale"
    )

    Box(
        modifier = Modifier
            .size(90.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(NeviCyan.copy(alpha = 0.5f), NeviNeonGreen, NeviDarkBackground)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (showV) "V" else "N",
            color = if (isGlitch) NeviCyan else Color.White,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold
        )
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