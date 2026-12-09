package com.nevi.app

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
                        GlitchLogo(size = 48.dp)
                        Spacer(modifier = Modifier.width(12.dp))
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

                // LOGO OFICIAL DO NEVI, COM EFEITO GLITCH (N -> V -> N)
                // A esfera não muda com o tema: continua a imagem oficial.
                GlitchLogo()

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

                // Linha de expressões: toque num rosto para o Nevi usar aquela emoção
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                ) {
                    items(NeviEmotion.values()) { emotion ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedEmotion = emotion }
                                .padding(4.dp)
                        ) {
                            NeviFace(
                                emotion = emotion,
                                faceSize = 44.dp,
                                modifier = Modifier.border(
                                    width = if (selectedEmotion == emotion) 2.dp else 0.dp,
                                    color = if (selectedEmotion == emotion) NeviNeonGreen else Color.Transparent,
                                    shape = CircleShape
                                )
                            )
                            Text(
                                text = emotion.label,
                                color = if (selectedEmotion == emotion) neviAccent() else neviTextSecondary(),
                                fontSize = 10.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }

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
                                if (!isUser) {
                                    NeviFace(emotion = selectedEmotion, faceSize = 36.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                val bubbleShape = RoundedCornerShape(
                                    topStart = 20.dp,
                                    topEnd = 20.dp,
                                    bottomStart = if (isUser) 20.dp else 4.dp,
                                    bottomEnd = if (isUser) 4.dp else 20.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(if (isUser) 0.85f else 0.78f)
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
                                        color = if (isUser) NeviDarkBackground else NeviTextPrimary,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp
                                    )
                                }
                            }
                        }
                    }

                    // INDICADOR DE DIGITANDO: rosto do Nevi + 3 pontinhos
                    if (isLoading) {
                        item {
                            TypingIndicator(emotion = selectedEmotion)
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

// MASCOTE DO NEVI: esfera escura com rosto, muda conforme a emoção
@Composable
fun NeviFace(emotion: NeviEmotion, faceSize: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(faceSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(faceSize)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = w / 2f
            val stroke = w * 0.06f
            val eyeColor = NeviCyan
            val faceColor = Color.White

            // Esfera escura com brilho verde/ciano
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2A4A44),
                        Color(0xFF0B1014),
                        Color(0xFF050807)
                    ),
                    center = Offset(cx, cy * 0.8f),
                    radius = r
                ),
                radius = r,
                center = Offset(cx, cy)
            )
            // Anel da esfera
            drawOval(
                color = NeviNeonGreen.copy(alpha = 0.75f),
                topLeft = Offset(cx - r * 1.05f, cy - r * 0.35f),
                size = Size(r * 2.1f, r * 0.7f),
                style = Stroke(width = stroke * 0.7f)
            )
            // Brilho de vidro no topo
            drawArc(
                color = Color.White.copy(alpha = 0.4f),
                startAngle = 200f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.7f, cy - r * 0.7f),
                size = Size(r * 1.4f, r * 1.4f),
                style = Stroke(width = stroke * 0.8f)
            )

            val eyeY = cy - r * 0.15f
            val eyeDx = r * 0.38f
            val eyeR = r * 0.22f
            val mouthY = cy + r * 0.35f

            when (emotion) {
                NeviEmotion.FELIZ, NeviEmotion.BRINCALHONA -> {
                    // Olhos felizes: dois arcos para cima
                    drawArc(eyeColor, 180f, 180f, false, Offset(cx - eyeDx - eyeR, eyeY - eyeR), Size(eyeR * 2f, eyeR * 2f), style = Stroke(width = stroke))
                    drawArc(eyeColor, 180f, 180f, false, Offset(cx + eyeDx - eyeR, eyeY - eyeR), Size(eyeR * 2f, eyeR * 2f), style = Stroke(width = stroke))
                    // Boca sorrindo
                    drawArc(faceColor, 20f, 140f, false, Offset(cx - eyeR * 1.2f, mouthY - eyeR), Size(eyeR * 2.4f, eyeR * 2f), style = Stroke(width = stroke))
                    if (emotion == NeviEmotion.BRINCALHONA) {
                        // Linguinha
                        drawCircle(Color(0xFFFF7A9E), radius = eyeR * 0.5f, center = Offset(cx, mouthY + eyeR * 0.7f))
                    }
                }
                NeviEmotion.CONFIANTE -> {
                    // Óculos escuros
                    drawLine(eyeColor, Offset(cx - eyeDx - eyeR, eyeY), Offset(cx - eyeDx + eyeR, eyeY), strokeWidth = stroke * 1.4f)
                    drawLine(eyeColor, Offset(cx + eyeDx - eyeR, eyeY), Offset(cx + eyeDx + eyeR, eyeY), strokeWidth = stroke * 1.4f)
                    drawLine(eyeColor, Offset(cx - eyeDx + eyeR, eyeY), Offset(cx + eyeDx - eyeR, eyeY), strokeWidth = stroke * 0.8f)
                    drawArc(faceColor, 200f, 140f, false, Offset(cx - eyeR, mouthY - eyeR * 0.6f), Size(eyeR * 2f, eyeR * 1.4f), style = Stroke(width = stroke))
                }
                NeviEmotion.MALANDRA -> {
                    // Olhos bravos / malandros, inclinados
                    drawLine(eyeColor, Offset(cx - eyeDx - eyeR, eyeY - eyeR * 0.5f), Offset(cx - eyeDx + eyeR, eyeY + eyeR * 0.5f), strokeWidth = stroke)
                    drawLine(eyeColor, Offset(cx + eyeDx + eyeR, eyeY - eyeR * 0.5f), Offset(cx + eyeDx - eyeR, eyeY + eyeR * 0.5f), strokeWidth = stroke)
                    drawArc(faceColor, 200f, 120f, false, Offset(cx - eyeR, mouthY - eyeR * 0.6f), Size(eyeR * 2f, eyeR * 1.4f), style = Stroke(width = stroke))
                }
                NeviEmotion.DORMINDO -> {
                    // Olhos fechados para baixo
                    drawArc(eyeColor, 0f, 180f, false, Offset(cx - eyeDx - eyeR, eyeY - eyeR), Size(eyeR * 2f, eyeR * 2f), style = Stroke(width = stroke))
                    drawArc(eyeColor, 0f, 180f, false, Offset(cx + eyeDx - eyeR, eyeY - eyeR), Size(eyeR * 2f, eyeR * 2f), style = Stroke(width = stroke))
                    drawLine(faceColor, Offset(cx - eyeR * 0.6f, mouthY), Offset(cx + eyeR * 0.6f, mouthY), strokeWidth = stroke * 0.8f)
                }
                NeviEmotion.CONFUSA -> {
                    // Olhos redondos, boca em "o"
                    drawCircle(eyeColor, radius = eyeR * 0.7f, center = Offset(cx - eyeDx, eyeY))
                    drawCircle(eyeColor, radius = eyeR * 0.7f, center = Offset(cx + eyeDx, eyeY))
                    drawCircle(faceColor, radius = eyeR * 0.55f, center = Offset(cx, mouthY), style = Stroke(width = stroke * 0.8f))
                }
                NeviEmotion.APEGADA -> {
                    // Olhos de coração (dois círculos rosas) e boca sorrindo
                    drawCircle(Color(0xFFFF7A9E), radius = eyeR * 0.75f, center = Offset(cx - eyeDx, eyeY))
                    drawCircle(Color(0xFFFF7A9E), radius = eyeR * 0.75f, center = Offset(cx + eyeDx, eyeY))
                    drawArc(faceColor, 20f, 140f, false, Offset(cx - eyeR * 1.2f, mouthY - eyeR), Size(eyeR * 2.4f, eyeR * 2f), style = Stroke(width = stroke))
                }
                NeviEmotion.SURPRESA -> {
                    // Olhos bem abertos e boca em "o" grande
                    drawCircle(eyeColor, radius = eyeR, center = Offset(cx - eyeDx, eyeY))
                    drawCircle(eyeColor, radius = eyeR, center = Offset(cx + eyeDx, eyeY))
                    drawCircle(faceColor, radius = eyeR * 0.8f, center = Offset(cx, mouthY), style = Stroke(width = stroke))
                }
            }
        }
        // Símbolos extras por cima, conforme a emoção
        if (emotion == NeviEmotion.DORMINDO) {
            Text("Z", color = NeviCyan, fontSize = (faceSize.value * 0.22f).sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp))
        }
        if (emotion == NeviEmotion.CONFUSA) {
            Text("?", color = NeviCyan, fontSize = (faceSize.value * 0.25f).sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp))
        }
        if (emotion == NeviEmotion.APEGADA) {
            Text("♥", color = Color(0xFFFF7A9E), fontSize = (faceSize.value * 0.2f).sp, modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp))
        }
    }
}

// LOGO OFICIAL DO NEVI: usa a imagem da esfera (ic_launcher.png),
// com aurora, borda de vidro, escala suave e glitch N -> V
@Composable
fun GlitchLogo(size: Dp = 90.dp) {
    var isGlitch by remember { mutableStateOf(false) }
    var showV by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(4000)
            isGlitch = true
            delay(150)
            showV = true
            delay(1500)
            showV = false
            isGlitch = true
            delay(150)
            isGlitch = false
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isGlitch) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 300f),
        label = "glitch_scale"
    )

    Box(
        modifier = Modifier.size(size + 20.dp),
        contentAlignment = Alignment.Center
    ) {
        // Aurora difusa verde/ciano atrás da esfera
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
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // Cópias deslocadas do glitch, em ciano e verde
            if (isGlitch) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher),
                    contentDescription = null,
                    modifier = Modifier
                        .size(size)
                        .graphicsLayer { translationX = -6f; alpha = 0.6f },
                    colorFilter = ColorFilter.tint(NeviCyan, BlendMode.Screen)
                )
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher),
                    contentDescription = null,
                    modifier = Modifier
                        .size(size)
                        .graphicsLayer { translationX = 6f; alpha = 0.6f },
                    colorFilter = ColorFilter.tint(NeviNeonGreen, BlendMode.Screen)
                )
            }
            // Esfera oficial do Nevi
            Image(
                painter = painterResource(id = R.drawable.ic_launcher),
                contentDescription = "Nevi",
                modifier = Modifier.size(size)
            )
            // No momento do glitch, o N vira V em ciano
            if (showV) {
                Text(
                    text = "V",
                    color = NeviCyan,
                    fontSize = (size.value * 0.4f).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.graphicsLayer { alpha = 0.95f }
                )
            }
        }
    }
}

// COMPONENTE DE DIGITAÇÃO (rosto do Nevi + 3 PONTINHOS)
@Composable
fun TypingIndicator(emotion: NeviEmotion = NeviEmotion.FELIZ) {
    Row(
        modifier = Modifier.padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NeviFace(emotion = emotion, faceSize = 40.dp)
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
