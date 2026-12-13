package com.nevi.app

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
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
    var copiedId by remember { mutableStateOf<Long?>(null) }
    var renameTarget by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var renameText by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    LaunchedEffect(copiedId) {
        if (copiedId != null) {
            delay(2000)
            copiedId = null
        }
    }

    val messages = viewModel.messages
    val conversations = viewModel.conversations
    val isLoading = viewModel.isLoading.value
    val error = viewModel.errorState.value
    val context = LocalContext.current

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Rolagem automática para a última mensagem (estabilização P0).
    LaunchedEffect(messages.size, isLoading, viewModel.streamingText.value?.length?.div(40)) {
        if (messages.isNotEmpty()) {
            try {
                listState.animateScrollToItem(if (viewModel.streamingText.value.isNullOrEmpty()) messages.size - 1 else messages.size)
            } catch (_: Exception) {
                // Lista ainda a compor; a próxima emissão rola de novo.
            }
        }
    }

    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false }, viewModel = viewModel)
    } else {
        if (renameTarget != null) {
            AlertDialog(
                onDismissRequest = { renameTarget = null },
                title = { Text("Renomear conversa", color = neviAccent()) },
                text = {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        modifier = Modifier.fillMaxWidth().testTag("nevi_rename_field"),
                        label = { Text("Novo título") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            renameTarget?.let { (id, _) ->
                                viewModel.renameConversation(id, renameText)
                            }
                            renameTarget = null
                        },
                        modifier = Modifier.testTag("nevi_rename_save")
                    ) { Text("Salvar", color = neviAccent()) }
                },
                dismissButton = {
                    TextButton(onClick = { renameTarget = null }) {
                        Text("Cancelar", color = neviTextPrimary())
                    }
                },
                containerColor = neviSurface()
            )
        }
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
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("nevi_new_chat")
                    ) {
                        Icon(Icons.Outlined.AddCircleOutline, contentDescription = "Novo Chat", tint = NeviCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Novo Chat", color = NeviCyan, fontSize = 16.sp)
                    }

                    Divider(color = neviBorder(), thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))

                    // Busca no histórico (A.3): título e mensagens.
                    OutlinedTextField(
                        value = viewModel.searchQuery.value,
                        onValueChange = { viewModel.searchConversations(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("nevi_search_field"),
                        placeholder = { Text("Buscar conversas...", color = neviTextSecondary()) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = neviBorder(),
                            unfocusedBorderColor = neviBorder(),
                            focusedTextColor = neviTextPrimary(),
                            unfocusedTextColor = neviTextPrimary(),
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
                    if (viewModel.searchQuery.value.isNotBlank() &&
                        viewModel.searchResults.isEmpty()
                    ) {
                        Text(
                            "Nenhuma conversa encontrada.",
                            color = neviTextSecondary(),
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val shownConversations =
                            if (viewModel.searchQuery.value.isBlank()) conversations
                            else viewModel.searchResults
                        items(shownConversations, key = { it.id }) { chat ->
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = chat.title,
                                        color = if (isSelected) neviAccent() else neviTextPrimary(),
                                        fontSize = 16.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            renameTarget = chat.id to chat.title
                                            renameText = chat.title
                                        },
                                        modifier = Modifier.testTag("nevi_rename_" + chat.id)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Edit,
                                            contentDescription = "Renomear conversa ${chat.title}",
                                            tint = neviTextSecondary(),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteConversation(chat.id) }) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            contentDescription = "Apagar conversa ${chat.title}",
                                            tint = neviTextSecondary(),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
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
                    IconButton(onClick = { scope.launch { drawerState.open() } }, modifier = Modifier.testTag("nevi_menu")) {
                        Icon(Icons.Outlined.Menu, contentDescription = "Menu", tint = neviAccent())
                    }
                    IconButton(onClick = { showSettings = true }, modifier = Modifier.testTag("nevi_open_settings")) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Configurações", tint = neviTextSecondary())
                    }
                }

                // Mascote real: a imagem de referência da Nevi, com pulsação e brilho.
                NeviMascot()

                // Status dinâmico: reflete o estado real do ViewModel
                // (isLoading/streamingText/justCompleted), sem frases
                // aleatórias. Ver NeviStatus.kt.
                val status = neviStatus(
                    isLoading = isLoading,
                    streamingText = viewModel.streamingText.value,
                    justCompleted = viewModel.justCompleted.value
                )
                LaunchedEffect(viewModel.justCompleted.value) {
                    if (viewModel.justCompleted.value) {
                        delay(2500)
                        viewModel.clearJustCompleted()
                    }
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
                    AnimatedContent(
                        targetState = status,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(300)) togetherWith
                                fadeOut(animationSpec = tween(300))
                        },
                        label = "nevi_status"
                    ) { current ->
                        Text(
                            text = current.message,
                            color = neviTextSecondary(),
                            fontSize = 14.sp,
                            modifier = Modifier.testTag("nevi_status_text")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Erro separado das mensagens: banner diferenciado, nunca salvo
                // como mensagem da Nevi e nunca enviado à Groq.
                if (error != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF8B0000).copy(alpha = 0.25f))
                            .border(1.dp, Color(0xFFFF6B6B).copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = "Erro",
                            tint = Color(0xFFFF6B6B),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = error.userMessage,
                                color = neviTextPrimary(),
                                fontSize = 14.sp
                            )
                            if (!error.technicalDetail.isNullOrBlank()) {
                                Text(
                                    text = "Detalhe: ${error.technicalDetail}",
                                    color = neviTextSecondary(),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.dismissError() }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Fechar erro",
                                tint = neviTextSecondary(),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                val fallbackNotice = viewModel.fallbackNotice.value
                if (fallbackNotice != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(neviSurface().copy(alpha = 0.92f))
                            .border(1.dp, neviBorder().copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = fallbackNotice,
                            color = neviTextPrimary(),
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.dismissFallbackNotice() }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Fechar aviso",
                                tint = neviTextSecondary(),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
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
                                    Column {
                                        MarkdownText(
                                            text = msg.content,
                                            color = if (isUser) NeviDarkBackground else neviTextPrimary()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(msg.content))
                                                    copiedId = msg.id
                                                },
                                                modifier = Modifier.testTag("nevi_copy_" + msg.id),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    if (copiedId == msg.id) "Copiado" else "Copiar",
                                                    color = if (isUser) NeviDarkBackground else neviTextSecondary(),
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                        if (msg.incomplete) {
                                            Text(
                                                text = "Resposta interrompida (parcial)",
                                                color = Color(0xFFFFC46B),
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(top = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // STREAMING (A.1): bolha cresce token a token, com o
                    // provedor que está respondendo identificado.
                    val streaming = viewModel.streamingText.value
                    if (!streaming.isNullOrEmpty()) {
                        item(key = "nevi_streaming") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                val bubbleShape = RoundedCornerShape(
                                    topStart = 20.dp, topEnd = 20.dp,
                                    bottomStart = 4.dp, bottomEnd = 20.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .clip(bubbleShape)
                                        .background(neviGlass())
                                        .border(1.dp, neviBorder().copy(alpha = 0.6f), bubbleShape)
                                        .padding(horizontal = 18.dp, vertical = 14.dp)
                                        .testTag("nevi_streaming_bubble")
                                ) {
                                    Column {
                                        MarkdownText(text = streaming, color = neviTextPrimary())
                                        val who = viewModel.streamingProvider.value
                                        if (who != null) {
                                            Text(
                                                text = "Respondendo via ${who.displayName}…",
                                                color = neviTextSecondary(),
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(top = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // INDICADOR DE DIGITANDO: só antes do 1º token
                    if (isLoading && streaming.isNullOrEmpty()) {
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
                        modifier = Modifier.weight(1f).testTag("nevi_message_field"),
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
                            .testTag("nevi_send")
                            .size(48.dp)
                            .alpha(if (hasText) 1f else 0.4f)
                            .shadow(
                                elevation = if (hasText) 12.dp else 4.dp,
                                shape = CircleShape,
                                spotColor = NeviNeonGreen
                            )
                            .clip(CircleShape)
                            .background(UserBubbleGradient)
                            .clickable(enabled = isLoading || hasText) {
                                if (isLoading) {
                                    viewModel.cancelSending()
                                } else {
                                    viewModel.sendMessage(inputText, context)
                                    inputText = ""
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (isLoading) Icons.Filled.Close else Icons.Filled.Send,
                            contentDescription = if (isLoading) "Cancelar envio" else "Enviar",
                            tint = NeviDarkBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

// MASCOTE REAL DA NEVI: a imagem de referência (esfera de vidro verde com o N).
// Nada desenhado em código: só a imagem, com pulsação suave e brilho verde.
@Composable
fun NeviMascot(size: Dp = 150.dp) {
    val transition = rememberInfiniteTransition(label = "nevi_pulse")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nevi_pulse_scale"
    )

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
        Image(
            painter = painterResource(id = R.drawable.nevi_mascot),
            contentDescription = "Nevi",
            modifier = Modifier
                .size(size)
                .scale(pulse)
                .shadow(24.dp, CircleShape, spotColor = NeviNeonGreen)
                .clip(CircleShape)
        )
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

/** Renderização do markdown básico (A.2) nas bolhas e no streaming. */
@Composable
fun MarkdownText(text: String, color: Color) {
    val blocks = remember(text) { MarkdownParser.parse(text) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> Text(
                    text = markdownAnnotated(block.spans, color),
                    color = color,
                    fontSize = when (block.level) { 1 -> 20.sp; 2 -> 18.sp; else -> 16.sp },
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                is MarkdownBlock.Paragraph -> Text(
                    text = markdownAnnotated(block.spans, color),
                    color = color, fontSize = 16.sp, lineHeight = 22.sp
                )
                is MarkdownBlock.Bullet -> Row {
                    Text(
                        text = if (block.ordered) "${block.number}. " else "• ",
                        color = color, fontSize = 16.sp, lineHeight = 22.sp
                    )
                    Text(
                        text = markdownAnnotated(block.spans, color),
                        color = color, fontSize = 16.sp, lineHeight = 22.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
                is MarkdownBlock.Quote -> Row {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(22.dp)
                            .background(NeviCyan)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = markdownAnnotated(block.spans, color),
                        color = color, fontSize = 16.sp, lineHeight = 22.sp,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.weight(1f)
                    )
                }
                is MarkdownBlock.CodeBlock -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(neviSurface().copy(alpha = 0.85f))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = block.code,
                        color = color,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                MarkdownBlock.Divider -> Divider(color = neviBorder(), thickness = 1.dp)
            }
        }
    }
}

private fun markdownAnnotated(spans: List<MarkdownSpan>, baseColor: Color): AnnotatedString =
    buildAnnotatedString {
        spans.forEach { span ->
            withStyle(
                SpanStyle(
                    color = if (span.link) NeviCyan else baseColor,
                    fontWeight = if (span.bold) FontWeight.Bold else null,
                    fontStyle = if (span.italic) FontStyle.Italic else null,
                    fontFamily = if (span.code) FontFamily.Monospace else null,
                    textDecoration = when {
                        span.strikethrough -> TextDecoration.LineThrough
                        span.link -> TextDecoration.Underline
                        else -> null
                    }
                )
            ) {
                append(span.text)
            }
        }
    }
