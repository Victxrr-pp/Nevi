package com.nevi.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nevi.app.ui.theme.*
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/** Slug estavel para testTags de provedor/modelo (sem efeito visual). */
private fun neviTagSlug(value: String): String =
    value.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

@Composable
private fun NeviCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = neviSurface().copy(alpha = 0.92f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, neviBorder().copy(alpha = 0.6f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(20.dp), content = content)
    }
}

@Composable
private fun ProviderChips(
    selected: ProviderId,
    configured: List<ProviderId>,
    onPick: (ProviderId) -> Unit
) {
    ProviderId.values().toList().chunked(2).forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            row.forEach { provider ->
                val isSelected = selected == provider
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (isSelected) neviAccent().copy(alpha = 0.18f)
                            else neviBackground()
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) neviAccent() else neviBorder(),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .testTag("nevi_provider_chip_" + neviTagSlug(provider.displayName))
                        .clickable { onPick(provider) }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (provider in configured) "✓ ${provider.displayName}"
                               else provider.displayName,
                        color = if (isSelected) neviAccent() else neviTextPrimary(),
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
            if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: ChatViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // P4: FLAG_SECURE enquanto a tela de chaves está aberta.
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    // P3: abre no provedor persistido; editar chave NÃO seleciona provedor.
    var activeProvider by remember {
        mutableStateOf(ProviderManager.getSelectedProvider(context))
    }
    var editingProvider by remember {
        mutableStateOf(ProviderManager.getSelectedProvider(context))
    }
    var apiKey by remember { mutableStateOf("") }
    var keyLoaded by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf(false) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    // Feedback de modelo/provedor renderizado no cartão do provedor,
    // junto aos botões: antes ia para saveMessage, exibido só no
    // cartão de chaves (fora da viewport ao salvar modelo — run #14,
    // usuário e teste não viam confirmação nenhuma).
    var providerMessage by remember { mutableStateOf<String?>(null) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var storeStatus by remember { mutableStateOf<SecureStoreStatus?>(null) }
    var configured by remember { mutableStateOf<List<ProviderId>>(emptyList()) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var showResetVaultDialog by remember { mutableStateOf(false) }
    var modelText by remember { mutableStateOf("") }
    var availableModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var modelsMessage by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var fallback by remember { mutableStateOf(ProviderManager.getFallbackSettings(context)) }
    var personality by remember { mutableStateOf(PersonalityManager.get(context)) }

    fun refreshConfigured() {
        scope.launch { configured = KeyManager.getConfiguredProviders(context) }
    }

    LaunchedEffect(editingProvider) {
        // P4: nunca mostrar a chave do próximo provedor revelada.
        showKey = false
        apiKey = ""
        keyLoaded = false
        saveMessage = null
        saveError = null
        providerMessage = null
        modelsMessage = null
        availableModels = emptyList()
        modelText = ProviderManager.getSelectedModel(context, editingProvider)
        KeyManager.ensureMigrated(context)
        storeStatus = KeyManager.getStoreStatus(context)
        apiKey = KeyManager.getApiKey(context, editingProvider) ?: ""
        configured = KeyManager.getConfiguredProviders(context)
        keyLoaded = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(neviBackground())
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("nevi_settings_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = neviAccent())
            }
            Text(
                text = "Configurações",
                color = neviAccent(),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Cartão de aparência, estilo Muse: claro e escuro
        val currentMode = NeviThemePreference.mode
        Card(
            colors = CardDefaults.cardColors(containerColor = neviSurface().copy(alpha = 0.92f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, neviBorder().copy(alpha = 0.6f), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Aparência",
                    color = neviTextPrimary(),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Escolha o modo claro ou escuro. Os dois são no estilo Muse.",
                    color = neviTextSecondary(),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("light" to "Claro", "dark" to "Escuro", "system" to "Sistema").forEach { (modeValue, modeLabel) ->
                        val isSelectedMode = currentMode == modeValue
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    if (isSelectedMode) neviAccent().copy(alpha = 0.18f)
                                    else neviBackground()
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelectedMode) neviAccent() else neviBorder(),
                                    shape = RoundedCornerShape(24.dp)
                                )
                                .testTag("nevi_theme_" + modeValue)
                                .clickable { NeviThemePreference.setMode(context, modeValue) }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = modeLabel,
                                color = if (isSelectedMode) neviAccent() else neviTextPrimary(),
                                fontSize = 15.sp,
                                fontWeight = if (isSelectedMode) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }


        Spacer(modifier = Modifier.height(16.dp))

        // Provedor ativo + modelo
        NeviCard {
            Text("Provedor ativo", color = neviTextPrimary(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "É este provedor que responde no chat. Tocar num provedor abaixo só edita a chave/modelo dele — para trocar o ativo, use o botão \"Usar este provedor\".",
                color = neviTextSecondary(), fontSize = 14.sp, lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "Ativo agora: ${activeProvider.displayName} · modelo ${ProviderManager.getSelectedModel(context, activeProvider)}",
                color = neviAccent(), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                // Tag estavel p/ automacao: o texto e composto
                // ("Ativo agora: X · modelo Y") e busca por texto
                // exato "Ativo agora" nunca casa (run #17).
                modifier = Modifier.testTag("nevi_active_provider")
            )
            Spacer(modifier = Modifier.height(16.dp))
            ProviderChips(editingProvider, configured) { editingProvider = it }
            Text(editingProvider.capabilityNote, color = neviTextSecondary(), fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = modelText,
                onValueChange = { modelText = it },
                modifier = Modifier.fillMaxWidth().testTag("nevi_model_field"),
                label = { Text("Modelo de ${editingProvider.displayName}") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = neviAccent(),
                    unfocusedBorderColor = neviBorder(),
                    focusedTextColor = neviTextPrimary(),
                    unfocusedTextColor = neviTextPrimary(),
                    focusedContainerColor = neviBackground(),
                    unfocusedContainerColor = neviBackground()
                ),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        ProviderManager.setSelectedModel(context, editingProvider, modelText)
                        modelText = ProviderManager.getSelectedModel(context, editingProvider)
                        providerMessage = "Modelo de ${editingProvider.displayName} salvo: $modelText"
                        saveError = null
                    },
                    modifier = Modifier.testTag("nevi_save_model"),
                    enabled = modelText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = NeviNeonGreen),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Salvar modelo", color = NeviDarkBackground, fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = {
                        activeProvider = editingProvider
                        ProviderManager.setSelectedProvider(context, editingProvider)
                        providerMessage = "${editingProvider.displayName} agora é o provedor ativo."
                        saveError = null
                    },
                    modifier = Modifier.testTag("nevi_use_provider"),
                    enabled = editingProvider != activeProvider,
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Usar este provedor") }
            }
            if (providerMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    providerMessage!!, color = NeviNeonGreen, fontSize = 14.sp,
                    // Tag estavel p/ automacao/acessibilidade: o
                    // feedback e um slot unico sobrescrito a cada
                    // acao (salvar modelo -> usar provedor); ler o
                    // texto exato pela tag evita busca generica na
                    // arvore (run #18: mensagem visivel nos pixels,
                    // arvore de acessibilidade atrasada).
                    modifier = Modifier.testTag("nevi_provider_message")
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (editingProvider.supportsModelListing) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val key = apiKey.trim().ifBlank {
                                    KeyManager.getApiKey(context, editingProvider) ?: ""
                                }
                                if (key.isBlank()) {
                                    modelsMessage = "Salve a chave primeiro para listar os modelos."
                                } else {
                                    availableModels = ProviderClient.listModels(editingProvider, key)
                                    modelsMessage = if (availableModels.isEmpty())
                                        "A ${editingProvider.displayName} não retornou modelos."
                                    else "${availableModels.size} modelos disponíveis — toque para escolher:"
                                }
                            } catch (e: HttpException) {
                                modelsMessage = "Não consegui listar (HTTP ${e.code()}). Confira a chave ou digite o modelo manualmente."
                            } catch (e: IOException) {
                                modelsMessage = "Sem conexão para listar os modelos. Digite o modelo manualmente."
                            } catch (e: Exception) {
                                modelsMessage = "Não consegui listar os modelos. Digite o modelo manualmente."
                            } finally { busy = false }
                        }
                    },
                    modifier = Modifier.testTag("nevi_list_models"),
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp)
                ) { Text(if (busy) "Buscando…" else "Listar modelos da ${editingProvider.displayName}") }
            } else {
                Text(
                    "A listagem de modelos não é confirmada na documentação oficial da ${editingProvider.displayName}; escolha um modelo conhecido ou digite o ID manualmente.",
                    color = neviTextSecondary(), fontSize = 13.sp, lineHeight = 18.sp
                )
            }
            if (modelsMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(modelsMessage!!, color = neviTextSecondary(), fontSize = 13.sp)
            }
            val suggestions = if (availableModels.isNotEmpty()) availableModels
                              else editingProvider.knownModels
            suggestions.take(30).forEach { model ->
                Text(
                    text = if (model == modelText) "● $model" else "○ $model",
                    color = if (model == modelText) neviAccent() else neviTextPrimary(),
                    fontSize = 14.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nevi_model_suggestion_" + neviTagSlug(model))
                        .clickable { modelText = model }
                        .padding(vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Chaves
        NeviCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, contentDescription = "Cofre", tint = NeviCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Chaves dos provedores", color = neviTextPrimary(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Cada usuário usa as próprias chaves. Elas ficam criptografadas só no seu celular (DataStore + Tink + Keystore) e só são enviadas ao provedor dono da chave — inclusive no fallback e na geração de título.",
                color = neviTextSecondary(), fontSize = 14.sp, lineHeight = 20.sp
            )
            if (storeStatus == SecureStoreStatus.CORRUPT) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "O cofre de chaves está corrompido e não pôde ser aberto. Você pode recriá-lo do zero: as chaves guardadas se perdem e precisam ser digitadas de novo, mas suas conversas NÃO são apagadas.",
                    color = Color(0xFFFF6B6B), fontSize = 14.sp, lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { showResetVaultDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B0000)),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Recriar cofre de chaves", color = Color.White, fontWeight = FontWeight.Bold) }
            } else if (storeStatus == SecureStoreStatus.UNAVAILABLE) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "O cofre de chaves está indisponível no momento (aparelho bloqueado ou Keystore indisponível). Tente de novo após desbloquear o aparelho.",
                    color = Color(0xFFFF6B6B), fontSize = 14.sp, lineHeight = 20.sp
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(editingProvider.keyHint, color = neviTextSecondary(), fontSize = 13.sp)
            TextButton(onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(editingProvider.keyHelpUrl)))
                } catch (_: Exception) { }
            }) { Text("Onde obter a chave da ${editingProvider.displayName}") }
            if (apiKey.isNotBlank()) {
                Text(
                    "Chave guardada: ${ProviderId.maskKey(apiKey)}",
                    color = neviTextSecondary(), fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it; saveMessage = null; saveError = null },
                modifier = Modifier.fillMaxWidth().testTag("nevi_key_field"),
                label = { Text("Chave de ${editingProvider.displayName}") },
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }, modifier = Modifier.testTag("nevi_toggle_key_visibility")) {
                        Icon(
                            if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showKey) "Ocultar chave" else "Mostrar chave",
                            tint = neviTextSecondary()
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = neviAccent(),
                    unfocusedBorderColor = neviBorder(),
                    focusedTextColor = neviTextPrimary(),
                    unfocusedTextColor = neviTextPrimary(),
                    focusedContainerColor = neviBackground(),
                    unfocusedContainerColor = neviBackground()
                ),
                shape = RoundedCornerShape(12.dp),
                enabled = keyLoaded && storeStatus != SecureStoreStatus.CORRUPT
            )
            val prefixWarning = ProviderId.keyPrefixWarning(editingProvider, apiKey)
            if (prefixWarning != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(prefixWarning, color = Color(0xFFFFC46B), fontSize = 13.sp, lineHeight = 18.sp)
            }
            if (saveMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(saveMessage!!, color = NeviNeonGreen, fontSize = 14.sp)
            }
            if (saveError != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(saveError!!, color = Color(0xFFFF6B6B), fontSize = 14.sp)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    scope.launch {
                        val ok = KeyManager.saveApiKey(context, editingProvider, apiKey)
                        if (ok) {
                            saveError = null
                            saveMessage = "Chave salva criptografada. Use \"Testar chave\" para confirmar com a API."
                            refreshConfigured()
                        } else {
                            saveMessage = null
                            saveError = "Não consegui salvar a chave de ${editingProvider.displayName}. Confira se ela não está vazia e tente de novo."
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp).testTag("nevi_save_key"),
                colors = ButtonDefaults.buttonColors(containerColor = NeviNeonGreen),
                shape = RoundedCornerShape(12.dp),
                enabled = keyLoaded && apiKey.isNotBlank() && storeStatus != SecureStoreStatus.CORRUPT
            ) { Text("Salvar Chave", color = NeviDarkBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val key = apiKey.trim()
                            if (key.isBlank()) {
                                saveError = "Digite ou salve a chave primeiro."
                            } else {
                                when (val result = ProviderClient.validateKey(
                                    editingProvider, key,
                                    ProviderManager.getSelectedModel(context, editingProvider)
                                )) {
                                    is KeyValidationResult.Valid -> {
                                        saveError = null
                                        saveMessage = "Chave da ${editingProvider.displayName} aceita pela API ✓"
                                    }
                                    is KeyValidationResult.Invalid -> {
                                        saveMessage = null
                                        saveError = result.error.userMessage
                                    }
                                }
                            }
                        } finally { busy = false }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("nevi_test_key"),
                shape = RoundedCornerShape(12.dp),
                enabled = keyLoaded && !busy && apiKey.isNotBlank()
            ) { Text(if (busy) "Testando…" else "Testar chave na API") }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        KeyManager.deleteApiKey(context, editingProvider)
                        apiKey = ""
                        showKey = false
                        saveMessage = "Chave de ${editingProvider.displayName} apagada."
                        saveError = null
                        refreshConfigured()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("nevi_delete_key"),
                shape = RoundedCornerShape(12.dp),
                enabled = keyLoaded && editingProvider in configured
            ) { Text("Apagar chave de ${editingProvider.displayName}", color = Color(0xFFFF6B6B), fontSize = 15.sp) }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Fallback com consentimento (P2)
        NeviCard {
            Text("Fallback entre provedores", color = neviTextPrimary(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Desligado por padrão. Se você ligar, quando o provedor ativo falhar (rede, limite ou erro do servidor), a conversa pode ser enviada aos provedores que você autorizar abaixo, na ordem escolhida — isso pode gerar custo neles. Você será avisado quando outro provedor responder.",
                color = neviTextSecondary(), fontSize = 14.sp, lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    modifier = Modifier.testTag("nevi_fallback_switch"),
                    checked = fallback.enabled,
                    onCheckedChange = { enabled ->
                        fallback = fallback.copy(enabled = enabled)
                        ProviderManager.setFallbackSettings(context, fallback)
                    }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (fallback.enabled) "Fallback ligado" else "Fallback desligado",
                    color = neviTextPrimary(), fontSize = 15.sp, fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            ProviderId.values().forEach { provider ->
                val allowed = provider in fallback.allowedOrder
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        modifier = Modifier.testTag("nevi_fallback_provider_" + neviTagSlug(provider.displayName)),
                        checked = allowed,
                        enabled = fallback.enabled,
                        onCheckedChange = { checked ->
                            val order = if (checked) fallback.allowedOrder + provider
                                        else fallback.allowedOrder - provider
                            fallback = fallback.copy(allowedOrder = order.distinct())
                            ProviderManager.setFallbackSettings(context, fallback)
                        }
                    )
                    Text(
                        text = provider.displayName +
                            if (provider in configured) "" else " (sem chave)",
                        color = neviTextPrimary(), fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (allowed) {
                        val index = fallback.allowedOrder.indexOf(provider)
                        Text("${index + 1}º", color = neviAccent(), fontSize = 14.sp)
                        TextButton(
                            onClick = {
                                val order = fallback.allowedOrder.toMutableList()
                                if (index > 0) {
                                    order.removeAt(index); order.add(index - 1, provider)
                                    fallback = fallback.copy(allowedOrder = order)
                                    ProviderManager.setFallbackSettings(context, fallback)
                                }
                            },
                            enabled = fallback.enabled && index > 0
                        ) { Text("↑") }
                        TextButton(
                            onClick = {
                                val order = fallback.allowedOrder.toMutableList()
                                if (index < order.lastIndex) {
                                    order.removeAt(index); order.add(index + 1, provider)
                                    fallback = fallback.copy(allowedOrder = order)
                                    ProviderManager.setFallbackSettings(context, fallback)
                                }
                            },
                            enabled = fallback.enabled && index < fallback.allowedOrder.lastIndex
                        ) { Text("↓") }
                    }
                }
            }
        }


        Spacer(modifier = Modifier.height(16.dp))

        // Personalidade adaptativa: a Nevi lê o contexto sozinha; aqui
        // só ficam o teto de humor e o idioma de resposta.
        NeviCard {
            Text("Personalidade", color = neviTextPrimary(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "A Nevi adapta automaticamente o comportamento ao contexto da conversa. " +
                    "Aqui você só define a intensidade máxima do humor e o idioma das respostas. " +
                    "Vale para as próximas mensagens, em qualquer provedor.",
                color = neviTextSecondary(), fontSize = 14.sp, lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text("Intensidade máxima do humor", color = neviTextPrimary(), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            HumorIntensity.values().toList().chunked(2).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { humor ->
                        val selected = personality.humor == humor
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(24.dp))
                                .background(if (selected) neviAccent().copy(alpha = 0.18f) else neviBackground())
                                .border(1.dp, if (selected) neviAccent() else neviBorder(), RoundedCornerShape(24.dp))
                                .testTag("nevi_humor_" + humor.id)
                                .clickable {
                                    personality = personality.copy(humor = humor)
                                    PersonalityManager.set(context, personality)
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                humor.label,
                                color = if (selected) neviAccent() else neviTextPrimary(),
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                    if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Text("Idioma de resposta", color = neviTextPrimary(), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            ResponseLanguage.values().toList().chunked(2).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { language ->
                        val selected = personality.language == language
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(24.dp))
                                .background(if (selected) neviAccent().copy(alpha = 0.18f) else neviBackground())
                                .border(1.dp, if (selected) neviAccent() else neviBorder(), RoundedCornerShape(24.dp))
                                .testTag("nevi_language_" + language.id)
                                .clickable {
                                    personality = personality.copy(language = language)
                                    PersonalityManager.set(context, personality)
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                language.label,
                                color = if (selected) neviAccent() else neviTextPrimary(),
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                    if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        NeviCard {
            Text("Zona de perigo", color = neviTextPrimary(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Apaga todos os seus chats e mensagens para sempre.", color = neviTextSecondary(), fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { showConfirmDialog = true },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B0000)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Outlined.DeleteForever, contentDescription = "Esquecer", tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Esquecer Tudo", color = Color.White, fontSize = 16.sp)
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showResetVaultDialog) {
        AlertDialog(
            onDismissRequest = { showResetVaultDialog = false },
            title = { Text("Recriar cofre de chaves", color = neviAccent()) },
            text = {
                Text(
                    "Isso apaga o cofre corrompido e todas as chaves guardadas nele. Suas conversas não são apagadas. Você precisará digitar as chaves de novo.",
                    color = neviTextPrimary()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    KeyManager.resetVault(context)
                    showResetVaultDialog = false
                    apiKey = ""
                    showKey = false
                    scope.launch {
                        storeStatus = KeyManager.getStoreStatus(context)
                        configured = KeyManager.getConfiguredProviders(context)
                        saveMessage = "Cofre recriado. Digite suas chaves de novo."
                        saveError = null
                    }
                }) { Text("Sim, recriar cofre", color = Color.Red) }
            },
            dismissButton = {
                TextButton(onClick = { showResetVaultDialog = false }) {
                    Text("Cancelar", color = neviTextPrimary())
                }
            },
            containerColor = neviSurface()
        )
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Apagar Memória", color = neviAccent()) },
            text = { Text("Tem certeza? Todos os seus chats e mensagens serão apagados para sempre.", color = neviTextPrimary()) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllMemory()
                    showConfirmDialog = false
                    onBack()
                }) { Text("Sim, apagar tudo", color = Color.Red) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Cancelar", color = neviTextPrimary())
                }
            },
            containerColor = neviSurface()
        )
    }
}
