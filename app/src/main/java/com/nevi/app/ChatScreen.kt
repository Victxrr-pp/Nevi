package com.nevi.app

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nevi.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Emoções do mascote, iguais às do pôster oficial do Nevi
enum class NeviEmotion(val label: String) {
    FELIZ("Feliz"),
    BRINCALHONA("Brincalhona"),
    CONFIANTE("Confiante"),
    MALANDRA("Malandra"),
    DORMINDO("Dormindo"),
    CONFUSA("Confusa"),
    APEGADA("Apegada"),
    SURPRESA("Surpresa")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viewModel: ChatViewModel = viewModel()) {
    var inputText by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var selectedEmotion by remember { mutableStateOf(NeviEmotion.FELIZ) }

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
                    drawerContainerColor = neviBackground(),
                    modifier = Modifier.width(300.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "Nevi AI",
                                color = neviTextPrimary(),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Sua IA. Sua companhia.",
                                color = neviTextSecondary(),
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

                    Divider(color = neviBorder(), thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))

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
                                    color = if (isSelected) neviAccent() else neviTextPrimary(),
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
                    .background(neviBackground())
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Icon(Icons.Outlined.Menu, contentDescription = "Menu", tint = neviAccent())
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Configurações", tint = neviTextSecondary())
                    }
                }

                // A ÚNICA esfera do app: a da parte de cima, maior e dinâmica.
                // Toque nela para trocar o rosto. Quando está pensando, o rosto vira Confusa.
                NeviSphere(
                    emotion = if (isLoading) NeviEmotion.CONFUSA else selectedEmotion,
                    onTap = {
                        val all = NeviEmotion.values()
                        selectedEmotion = all[(selectedEmotion.ordinal + 1) % all.size]
                    }
                )

                // O que a Nevi está pensando em fazer, embaixo da esfera
                val thinkingText = when {
                    isLoading -> "Nevi está pensando..."
                    inputText.isNotBlank() -> "Nevi está lendo sua mensagem..."
                    messages.isEmpty() -> "Nevi está pronta para conversar"
                    else -> "Nevi está esperando você"
                }
                // Cartão de status igual ao do Muse: mostra o que a Nevi está fazendo
                Row(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(neviSurface().copy(alpha = 0.92f))
                        .border(1.dp, neviBorder().copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "✨", fontSize = 14.sp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = thinkingText,
                        color = neviTextSecondary(),
                        fontSize = 14.sp
                    )
                }

                Text(
                    text = "Rosto: ${if (isLoading) "Pensando" else selectedEmotion.label} • toque na esfera para trocar",
                    color = neviTextSecondary(),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(messages) { msg ->
                        val isUser = msg.role == "user"

                        AnimatedVisibility(
                            visible = true,
                            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                                verticalAlignment = Alignment.Top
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
                                                    .background(neviGlass())
                                                    .border(1.dp, neviBorder().copy(alpha = 0.6f), bubbleShape)
                                            }
                                        )
                                        .padding(horizontal = 18.dp, vertical = 14.dp)
                                ) {
                                    Text(
                                        text = msg.content,
                                        color = if (isUser) NeviDarkBackground else neviTextPrimary(),
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp
                                    )
                                }
                            }
                        }
                    }

                    // INDICADOR DE DIGITANDO: só 3 pontinhos, sem esfera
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
                        .background(neviSurface().copy(alpha = 0.92f), RoundedCornerShape(28.dp))
                        .border(1.dp, neviBorder().copy(alpha = 0.6f), RoundedCornerShape(28.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Digite algo...", color = neviTextSecondary()) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = neviTextPrimary(),
                            unfocusedTextColor = neviTextPrimary(),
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

// ROSTO DO NEVI: só olhos e boca, desenhados POR CIMA da esfera oficial.
// Não é uma esfera separada: a esfera é a imagem oficial, o rosto só aparece sobre ela.
@Composable
fun NeviFaceOverlay(emotion: NeviEmotion, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = w / 2f
        val stroke = w * 0.06f
        val eyeColor = NeviCyan
        val faceColor = Color.White

        val eyeY = cy - r * 0.30f
        val eyeDx = r * 0.36f
        val eyeR = r * 0.24f
        val mouthY = cy + r * 0.22f

        when (emotion) {
            NeviEmotion.FELIZ, NeviEmotion.BRINCALHONA -> {
                drawArc(eyeColor, 180f, 180f, false, Offset(cx - eyeDx - eyeR, eyeY - eyeR), Size(eyeR * 2f, eyeR * 2f), style = Stroke(width = stroke))
                drawArc(eyeColor, 180f, 180f, false, Offset(cx + eyeDx - eyeR, eyeY - eyeR), Size(eyeR * 2f, eyeR * 2f), style = Stroke(width = stroke))
                drawArc(faceColor, 20f, 140f, false, Offset(cx - eyeR * 1.2f, mouthY - eyeR), Size(eyeR * 2.4f, eyeR * 2f), style = Stroke(width = stroke))
                if (emotion == NeviEmotion.BRINCALHONA) {
                    drawCircle(Color(0xFFFF7A9E), radius = eyeR * 0.5f, center = Offset(cx, mouthY + eyeR * 0.7f))
                }
            }
            NeviEmotion.CONFIANTE -> {
                drawLine(eyeColor, Offset(cx - eyeDx - eyeR, eyeY), Offset(cx - eyeDx + eyeR, eyeY), strokeWidth = stroke * 1.4f)
                drawLine(eyeColor, Offset(cx + eyeDx - eyeR, eyeY), Offset(cx + eyeDx + eyeR, eyeY), strokeWidth = stroke * 1.4f)
                drawLine(eyeColor, Offset(cx - eyeDx + eyeR, eyeY), Offset(cx + eyeDx - eyeR, eyeY), strokeWidth = stroke * 0.8f)
                drawArc(faceColor, 200f, 140f, false, Offset(cx - eyeR, mouthY - eyeR * 0.6f), Size(eyeR * 2f, eyeR * 1.4f), style = Stroke(width = stroke))
            }
            NeviEmotion.MALANDRA -> {
                drawLine(eyeColor, Offset(cx - eyeDx - eyeR, eyeY - eyeR * 0.5f), Offset(cx - eyeDx + eyeR, eyeY + eyeR * 0.5f), strokeWidth = stroke)
                drawLine(eyeColor, Offset(cx + eyeDx + eyeR, eyeY - eyeR * 0.5f), Offset(cx + eyeDx - eyeR, eyeY + eyeR * 0.5f), strokeWidth = stroke)
                drawArc(faceColor, 200f, 120f, false, Offset(cx - eyeR, mouthY - eyeR * 0.6f), Size(eyeR * 2f, eyeR * 1.4f), style = Stroke(width = stroke))
            }
            NeviEmotion.DORMINDO -> {
                drawArc(eyeColor, 0f, 180f, false, Offset(cx - eyeDx - eyeR, eyeY - eyeR), Size(eyeR * 2f, eyeR * 2f), style = Stroke(width = stroke))
                drawArc(eyeColor, 0f, 180f, false, Offset(cx + eyeDx - eyeR, eyeY - eyeR), Size(eyeR * 2f, eyeR * 2f), style = Stroke(width = stroke))
                drawLine(faceColor, Offset(cx - eyeR * 0.6f, mouthY), Offset(cx + eyeR * 0.6f, mouthY), strokeWidth = stroke * 0.8f)
            }
            NeviEmotion.CONFUSA -> {
                drawOval(eyeColor, topLeft = Offset(cx - eyeDx - eyeR * 0.55f, eyeY - eyeR * 0.85f), size = Size(eyeR * 1.1f, eyeR * 1.7f))
                drawOval(eyeColor, topLeft = Offset(cx + eyeDx - eyeR * 0.55f, eyeY - eyeR * 0.85f), size = Size(eyeR * 1.1f, eyeR * 1.7f))
                drawCircle(faceColor, radius = eyeR * 0.4f, center = Offset(cx, mouthY), style = Stroke(width = stroke * 0.8f))
            }
            NeviEmotion.APEGADA -> {
                drawCircle(Color(0xFFFF7A9E), radius = eyeR * 0.75f, center = Offset(cx - eyeDx, eyeY))
                drawCircle(Color(0xFFFF7A9E), radius = eyeR * 0.75f, center = Offset(cx + eyeDx, eyeY))
                drawArc(faceColor, 20f, 140f, false, Offset(cx - eyeR * 1.2f, mouthY - eyeR), Size(eyeR * 2.4f, eyeR * 2f), style = Stroke(width = stroke))
            }
            NeviEmotion.SURPRESA -> {
                drawOval(eyeColor, topLeft = Offset(cx - eyeDx - eyeR * 0.6f, eyeY - eyeR * 0.9f), size = Size(eyeR * 1.2f, eyeR * 1.8f))
                drawOval(eyeColor, topLeft = Offset(cx + eyeDx - eyeR * 0.6f, eyeY - eyeR * 0.9f), size = Size(eyeR * 1.2f, eyeR * 1.8f))
                drawCircle(faceColor, radius = eyeR * 0.6f, center = Offset(cx, mouthY), style = Stroke(width = stroke))
            }
        }
    }
}

// A ÚNICA ESFERA DO APP: a Nevi de verdade, desenhada igual ao pôster oficial.
// Esfera escura e brilhante com anel verde, e o rosto (olhos e boca) nela.
// NADA de foto do ícone do app por cima: o N só aparece no momento do glitch,
// quando o rosto some e a letra N buga e vira V, depois o rosto volta.
// Toque na esfera para trocar o rosto.
@Composable
fun NeviSphere(emotion: NeviEmotion, onTap: () -> Unit, size: Dp = 150.dp) {
    var glitchStep by remember { mutableStateOf(0) }
    var showV by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(3200)
            // Ciclo de glitch: o rosto some, o N aparece bugando e vira V, o rosto volta
            glitchStep = 1; delay(120)
            glitchStep = 2; showV = true; delay(200)
            glitchStep = 3; delay(120)
            glitchStep = 2; delay(150)
            glitchStep = 1; delay(120)
            showV = false; glitchStep = 0
        }
    }

    val shiftX = when (glitchStep) {
        1 -> -10f
        2 -> 8f
        3 -> -6f
        else -> 0f
    }
    val scale by animateFloatAsState(
        targetValue = if (glitchStep == 0) 1f else 1.06f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 400f),
        label = "sphere_glitch_scale"
    )
    val isGlitching = glitchStep != 0

    Box(
        modifier = Modifier.size(size + 24.dp),
        contentAlignment = Alignment.Center
    ) {
        // Aurora difusa verde/ciano atrás da esfera
        Box(
            modifier = Modifier
                .size(size + 24.dp)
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
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                .clickable { onTap() },
            contentAlignment = Alignment.Center
        ) {
            // Esfera escura e brilhante, igual à do pôster: vidro no topo,
            // brilho verde embaixo, e o anel fino e inclinado passando por baixo,
            // sem cruzar os olhos nem a boca.
            Canvas(modifier = Modifier.size(size)) {
                val w = this.size.width
                val h = this.size.height
                val cx = w / 2f
                val cy = h / 2f
                val r = w / 2f
                // Corpo da esfera: verde claro no topo, escuro no meio
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF4A8A7A),
                            Color(0xFF14201D),
                            Color(0xFF050807)
                        ),
                        center = Offset(cx - r * 0.35f, cy - r * 0.45f),
                        radius = r * 1.15f
                    ),
                    radius = r,
                    center = Offset(cx, cy)
                )
                // Brilho verde embaixo, igual ao do pôster
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            NeviNeonGreen.copy(alpha = 0.55f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy + r * 0.75f),
                        radius = r * 0.85f
                    ),
                    radius = r * 0.85f,
                    center = Offset(cx, cy + r * 0.75f)
                )
                // Anel fino, inclinado e baixo, com brilho
                rotate(degrees = -16f, pivot = Offset(cx, cy + r * 0.3f)) {
                    drawOval(
                        color = NeviNeonGreen.copy(alpha = 0.3f),
                        topLeft = Offset(cx - r * 1.15f, cy + r * 0.05f),
                        size = Size(r * 2.3f, r * 0.5f),
                        style = Stroke(width = w * 0.09f)
                    )
                    drawOval(
                        color = NeviNeonGreen,
                        topLeft = Offset(cx - r * 1.15f, cy + r * 0.05f),
                        size = Size(r * 2.3f, r * 0.5f),
                        style = Stroke(width = w * 0.035f)
                    )
                    drawOval(
                        color = NeviCyan.copy(alpha = 0.7f),
                        topLeft = Offset(cx - r * 1.15f, cy + r * 0.12f),
                        size = Size(r * 2.3f, r * 0.5f),
                        style = Stroke(width = w * 0.012f)
                    )
                }
                // Brilho de vidro no topo, mais forte
                drawArc(
                    color = Color.White.copy(alpha = 0.65f),
                    startAngle = 200f,
                    sweepAngle = 75f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.72f, cy - r * 0.72f),
                    size = Size(r * 1.44f, r * 1.44f),
                    style = Stroke(width = w * 0.05f)
                )
                // Pontinho de luz no vidro
                drawCircle(
                    color = Color.White.copy(alpha = 0.8f),
                    radius = r * 0.06f,
                    center = Offset(cx - r * 0.45f, cy - r * 0.62f)
                )
            }
            // Rosto sobre a esfera (some durante o glitch, quando a letra aparece)
            if (!isGlitching) {
                NeviFaceOverlay(
                    emotion = emotion,
                    modifier = Modifier.size(size)
                )
            }
            // Linhas de glitch atravessando a esfera
            if (isGlitching) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .offset(y = (-18).dp, x = shiftX.dp)
                        .background(NeviCyan.copy(alpha = 0.8f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .offset(y = 22.dp, x = (-shiftX).dp)
                        .background(Color.White.copy(alpha = 0.7f))
                )
                // A letra N bugando e virando V, com cópias deslocadas
                Text(
                    text = if (showV) "V" else "N",
                    color = NeviCyan.copy(alpha = 0.5f),
                    fontSize = (size.value * 0.42f).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.graphicsLayer { translationX = shiftX - 7f }
                )
                Text(
                    text = if (showV) "V" else "N",
                    color = NeviNeonGreen.copy(alpha = 0.5f),
                    fontSize = (size.value * 0.42f).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.graphicsLayer { translationX = shiftX + 7f }
                )
                Text(
                    text = if (showV) "V" else "N",
                    color = Color.White,
                    fontSize = (size.value * 0.42f).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.graphicsLayer { translationX = shiftX }
                )
            }
            // Símbolos extras por cima, conforme a emoção
            if (!isGlitching && emotion == NeviEmotion.DORMINDO) {
                Text("Z", color = NeviCyan, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 16.dp))
            }
            if (!isGlitching && emotion == NeviEmotion.CONFUSA) {
                Text("?", color = NeviCyan, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 16.dp))
            }
            if (!isGlitching && emotion == NeviEmotion.APEGADA) {
                Text("♥", color = Color(0xFFFF7A9E), fontSize = 22.sp, modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 16.dp))
            }
        }
    }
}

// COMPONENTE DE DIGITAÇÃO (rosto do Nevi + 3 PONTINHOS)
@Composable
fun TypingIndicator() {
    Row(
        modifier = Modifier.padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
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
            Box(modifier = Modifier.size(8.dp).offset(y = dot1.dp).background(NeviNeonGreen, CircleShape))
            Box(modifier = Modifier.size(8.dp).offset(y = dot2.dp).background(NeviNeonGreen, CircleShape))
            Box(modifier = Modifier.size(8.dp).offset(y = dot3.dp).background(NeviNeonGreen, CircleShape))
        }
    }
}
