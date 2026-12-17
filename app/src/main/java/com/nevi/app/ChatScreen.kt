package com.nevi.app

import androidx.compose.animation.*
import androidx.compose.animation.core.*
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import android.provider.Settings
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
                    modifier = Modifier.width(320.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Mesma mascote dinâmica aprovada, só redimensionada.
                        NeviMascot(size = 56.dp, showTestTag = false)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Nevi AI", color = neviTextPrimary(), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("Sua IA. Sua companhia.", color = neviTextSecondary(), fontSize = 13.sp)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(UserBubbleGradient)
                            .clickable {
                                viewModel.createNewChat()
                                scope.launch { drawerState.close() }
                            }
                            .testTag("nevi_new_chat"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = NeviDarkBackground, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Nova conversa", color = NeviDarkBackground, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = viewModel.searchQuery.value,
                        onValueChange = { viewModel.searchConversations(it) },
                        modifier = Modifier.fillMaxWidth().testTag("nevi_search_field"),
                        placeholder = { Text("Buscar conversas...", color = neviTextSecondary()) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = neviTextSecondary(), modifier = Modifier.size(22.dp)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = neviAccent().copy(alpha = 0.6f),
                            unfocusedBorderColor = neviBorder(),
                            focusedTextColor = neviTextPrimary(),
                            unfocusedTextColor = neviTextPrimary(),
                            focusedContainerColor = neviSurface().copy(alpha = 0.6f),
                            unfocusedContainerColor = neviSurface().copy(alpha = 0.6f)
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    if (viewModel.searchQuery.value.isNotBlank() && viewModel.searchResults.isEmpty()) {
                        Text("Nenhuma conversa encontrada.", color = neviTextSecondary(), fontSize = 14.sp,
                            modifier = Modifier.padding(vertical = 8.dp))
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val shownConversations =
                            if (viewModel.searchQuery.value.isBlank()) conversations
                            else viewModel.searchResults
                        items(shownConversations, key = { it.id }) { chat ->
                            val isSelected = viewModel.currentChatId.value == chat.id
                            var actionsOpen by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(if (isSelected) NeviNeonGreen.copy(alpha = 0.18f) else Color.Transparent)
                                    .border(1.dp, if (isSelected) NeviNeonGreen.copy(alpha = 0.4f) else Color.Transparent, RoundedCornerShape(24.dp))
                                    .clickable {
                                        viewModel.selectChat(chat.id)
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = chat.title,
                                        color = if (isSelected) neviAccent() else neviTextPrimary(),
                                        fontSize = 16.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box {
                                        IconButton(onClick = { actionsOpen = true }, modifier = Modifier.size(44.dp)) {
                                            Icon(Icons.Outlined.MoreVert, contentDescription = "Ações da conversa ${chat.title}", tint = neviTextSecondary(), modifier = Modifier.size(22.dp))
                                        }
                                        DropdownMenu(expanded = actionsOpen, onDismissRequest = { actionsOpen = false }) {
                                            DropdownMenuItem(
                                                text = { Text("Renomear") },
                                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                                onClick = {
                                                    actionsOpen = false
                                                    renameTarget = chat.id to chat.title
                                                    renameText = chat.title
                                                },
                                                modifier = Modifier.testTag("nevi_rename_" + chat.id)
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Apagar") },
                                                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                                onClick = {
                                                    actionsOpen = false
                                                    viewModel.deleteConversation(chat.id)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Configurações: cartão grande no rodapé do menu.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(neviSurface().copy(alpha = 0.92f))
                            .border(1.dp, neviAccent().copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                            .clickable {
                                scope.launch { drawerState.close() }
                                showSettings = true
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("nevi_open_settings"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Configurações", tint = neviAccent(), modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Configurações", color = neviTextPrimary(), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("Provedor · modelo · personalidade", color = neviTextSecondary(), fontSize = 13.sp)
                        }
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = neviTextSecondary(), modifier = Modifier.size(24.dp))
                    }
                    }
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(neviBackground())
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Status dinâmico: reflete o estado real do ViewModel
                // (isLoading/streamingText/justCompleted), sem frases
                // aleatórias. Ver NeviStatus.kt. Barra-orbe, mascote
                // animada e cartão de status leem o MESMO estado.
                val status = neviStatus(
                    isLoading = isLoading,
                    streamingText = viewModel.streamingText.value,
                    justCompleted = viewModel.justCompleted.value
                )
                val shortStatus = when (status) {
                    NeviStatus.IDLE -> "esperando você"
                    NeviStatus.THINKING -> "pensando..."
                    NeviStatus.RESPONDING -> "respondendo..."
                    NeviStatus.COMPLETED -> "prontinho!"
                    else -> status.message
                }

                // Barra-orbe flutuante (mockup aprovado 2026-12-17):
                // cápsula de vidro abaixo da barra de status, orbe de
                // conversas à esquerda, Nevi + status real no centro,
                // nova conversa à direita. Alvos de 56dp.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(neviSurface().copy(alpha = 0.92f))
                        .border(1.dp, neviAccent().copy(alpha = 0.45f), RoundedCornerShape(28.dp))
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(neviAccent().copy(alpha = 0.12f))
                            .border(1.5.dp, neviAccent().copy(alpha = 0.7f), CircleShape)
                            .clickable { scope.launch { drawerState.open() } }
                            .testTag("nevi_menu"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Menu, contentDescription = "Menu", tint = neviAccent(), modifier = Modifier.size(26.dp))
                    }
                    Row(
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Nevi", color = neviTextPrimary(), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(neviAccent()))
                        Spacer(modifier = Modifier.width(8.dp))
                        AnimatedContent(
                            targetState = shortStatus,
                            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) },
                            label = "nevi_top_status"
                        ) { current ->
                            Text(current, color = neviTextSecondary(), fontSize = 14.sp, modifier = Modifier.testTag("nevi_top_status"))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(UserBubbleGradient)
                            .clickable { viewModel.createNewChat() }
                            .testTag("nevi_new_chat_top"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Nova conversa", tint = NeviDarkBackground, modifier = Modifier.size(28.dp))
                    }
                }

                // Mascote dinâmica aprovada (esfera flutuante sem
                // pés, renderizada em Canvas), reagindo ao estado
                // real acima.
                NeviMascot(status = status)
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
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val bubbleMaxWidth = neviBubbleMaxWidthDp(maxWidth.value).dp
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
                                        .widthIn(max = bubbleMaxWidth)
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
                                            modifier = Modifier.align(Alignment.End)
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
                    }

                    // STREAMING (A.1): bolha cresce token a token, com o
                    // provedor que está respondendo identificado.
                    val streaming = viewModel.streamingText.value
                    if (!streaming.isNullOrEmpty()) {
                        item(key = "nevi_streaming") {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val bubbleMaxWidth = neviBubbleMaxWidthDp(maxWidth.value).dp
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
                                        .widthIn(max = bubbleMaxWidth)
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

// MASCOTE DINÂMICA DA NEVI (aprovada visualmente por Victor em
// 2026-12-17, com a única alteração de remover os pés: esfera
// digital flutuante, sem humanoide; sombra permanece). Substitui a
// imagem estática PNG por renderização Compose Canvas em camadas
// (NeviDynamicMascot.kt), ligada aos estados REAIS da conversa.
// Flutuação, respiração luminosa, inclinação, pop e anel de
// conclusão preservados do refinamento anterior; expressões do
// rosto morfam por estado (piscada real no ocioso). Transições
// animadas, nunca cortes. Redução de movimento: mascote estática.
@Composable
fun NeviMascot(status: NeviStatus = NeviStatus.IDLE, size: Dp = 150.dp, showTestTag: Boolean = true) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
    val motion = neviMascotMotion(status)

    // Transições naturais entre estados: cada parâmetro anima até o
    // valor do novo estado em vez de pular.
    val floatAmp by animateFloatAsState(
        targetValue = if (reducedMotion) 0f else motion.floatAmplitudeDp,
        animationSpec = tween(durationMillis = 600),
        label = "nevi_float_amp"
    )
    val livelyAmp by animateFloatAsState(
        targetValue = if (reducedMotion) 0f else motion.livelyAmplitudeDp,
        animationSpec = tween(durationMillis = 600),
        label = "nevi_lively_amp"
    )
    val tiltAmp by animateFloatAsState(
        targetValue = if (reducedMotion) 0f else motion.tiltDegrees,
        animationSpec = tween(durationMillis = 600),
        label = "nevi_tilt_amp"
    )
    val glowStrength by animateFloatAsState(
        targetValue = motion.glowStrength,
        animationSpec = tween(durationMillis = 600),
        label = "nevi_glow_strength"
    )
    val glowCyanMix by animateFloatAsState(
        targetValue = motion.glowCyanMix,
        animationSpec = tween(durationMillis = 600),
        label = "nevi_glow_mix"
    )
    // Pop satisfeito ao concluir (spring), escala base nos demais.
    val mascotScale by animateFloatAsState(
        targetValue = if (reducedMotion) 1f else motion.targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "nevi_mascot_scale"
    )
    // Anel de conclusão: só no estado COMPLETED real.
    val ringAlpha by animateFloatAsState(
        targetValue = if (status == NeviStatus.COMPLETED && !reducedMotion) 0.55f else 0f,
        animationSpec = tween(durationMillis = 450),
        label = "nevi_ring_alpha"
    )

    val transition = rememberInfiniteTransition(label = "nevi_mascot")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "nevi_phase"
    )
    val blinkPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "nevi_blink_phase"
    )

    val animatedMotion = motion.copy(
        floatAmplitudeDp = floatAmp,
        livelyAmplitudeDp = livelyAmp,
        tiltDegrees = tiltAmp
    )
    val offsetY = if (reducedMotion) 0f else neviFloatOffsetDp(animatedMotion, phase)
    val tilt = if (reducedMotion) 0f else
        tiltAmp * kotlin.math.sin(phase * 2f * kotlin.math.PI.toFloat())
    val blink = if (reducedMotion) 0f else neviBlinkFactor(blinkPhase)
    val breath = if (reducedMotion) 1f else neviGlowBreath(phase)
    val glowColor = lerp(NeviNeonGreen, NeviCyan, glowCyanMix)

    Box(
        modifier = Modifier
            .size(size + 24.dp)
            .then(if (showTestTag) Modifier.testTag("nevi_mascot") else Modifier)
            .semantics { contentDescription = "Nevi: ${status.message}" },
        contentAlignment = Alignment.Center
    ) {
        // Aurora difusa esmeralda/turquesa respirando atrás da esfera.
        Box(
            modifier = Modifier
                .size(size + 24.dp)
                .graphicsLayer {
                    translationY = offsetY.dp.toPx()
                    alpha = (0.35f + 0.65f * glowStrength) * breath
                }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = 0.45f),
                            NeviCyan.copy(alpha = 0.22f),
                            Color.Transparent
                        )
                    )
                )
        )
        // Anel de conclusão (estado COMPLETED real).
        if (ringAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .size(size + 14.dp)
                    .graphicsLayer {
                        translationY = offsetY.dp.toPx()
                        scaleX = mascotScale
                        scaleY = mascotScale
                    }
                    .border(2.dp, glowColor.copy(alpha = ringAlpha), CircleShape)
            )
        }
        val expression = when {
            status == NeviStatus.THINKING -> NeviMascotExpression.THINKING
            status == NeviStatus.RESPONDING -> NeviMascotExpression.RESPONDING
            status == NeviStatus.COMPLETED -> NeviMascotExpression.COMPLETED
            blink > 0.4f -> NeviMascotExpression.BLINK
            else -> NeviMascotExpression.IDLE
        }
        NeviDynamicMascot(
            expression = expression,
            animated = !reducedMotion,
            modifier = Modifier
                .size(size + 24.dp)
                .graphicsLayer {
                    translationY = offsetY.dp.toPx()
                    rotationZ = tilt
                    scaleX = mascotScale
                    scaleY = mascotScale
                }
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
                        modifier = Modifier.weight(1f, fill = false)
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
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                is MarkdownBlock.CodeBlock -> Box(
                    modifier = Modifier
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
