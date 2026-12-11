package com.nevi.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nevi.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: ChatViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedProvider by remember { mutableStateOf(ProviderId.GROQ) }
    var apiKey by remember { mutableStateOf("") }
    var keyLoaded by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf(false) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var storeStatus by remember { mutableStateOf<SecureStoreStatus?>(null) }
    var configured by remember { mutableStateOf<List<ProviderId>>(emptyList()) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    // Carrega a chave do provedor selecionado do cofre criptografado.
    // A migração da chave Groq antiga (texto puro) roda aqui, uma vez:
    // valida a cópia criptografada antes de apagar a antiga.
    LaunchedEffect(selectedProvider) {
        keyLoaded = false
        saveMessage = null
        saveError = null
        KeyManager.ensureMigrated(context)
        storeStatus = KeyManager.getStoreStatus(context)
        apiKey = KeyManager.getApiKey(context, selectedProvider) ?: ""
        configured = KeyManager.getConfiguredProviders(context)
        keyLoaded = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(neviBackground())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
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

        // Cartão do cofre: chaves dos provedores, criptografadas.
        Card(
            colors = CardDefaults.cardColors(containerColor = neviSurface().copy(alpha = 0.92f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, neviBorder().copy(alpha = 0.6f), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lock, contentDescription = "Cofre", tint = NeviCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Chaves dos provedores",
                        color = neviTextPrimary(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Cada usuário usa as próprias chaves. Elas ficam criptografadas só no seu celular (DataStore + Tink + Keystore) e nunca são enviadas a lugar nenhum além do provedor escolhido.",
                    color = neviTextSecondary(),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )

                if (storeStatus == SecureStoreStatus.CORRUPT) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "O cofre de chaves está corrompido e não pôde ser aberto. Digite a chave novamente para recriá-lo — nada foi apagado sem a sua confirmação.",
                        color = Color(0xFFFF6B6B),
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                } else if (storeStatus == SecureStoreStatus.UNAVAILABLE) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "O cofre de chaves está indisponível no momento (aparelho bloqueado ou Keystore indisponível). Tente de novo após desbloquear o aparelho.",
                        color = Color(0xFFFF6B6B),
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                // Seletor de provedor
                ProviderId.values().toList().chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { provider ->
                            val isSelected = selectedProvider == provider
                            val isConfigured = configured.contains(provider)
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
                                    .clickable { selectedProvider = provider; ProviderManager.setSelectedProvider(context, provider) }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isConfigured) "✓ ${provider.displayName}" else provider.displayName,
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

                Text(
                    text = selectedProvider.keyHint,
                    color = neviTextSecondary(),
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it; saveMessage = null; saveError = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Chave de ${selectedProvider.displayName}") },
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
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
                        unfocusedContainerColor = NeviDarkBackground
                    ),
                    shape = RoundedCornerShape(12.dp),
                    enabled = keyLoaded
                )
                if (saveMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = saveMessage!!, color = NeviNeonGreen, fontSize = 14.sp)
                }
                if (saveError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = saveError!!, color = Color(0xFFFF6B6B), fontSize = 14.sp)
                }
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        scope.launch {
                            val ok = KeyManager.saveApiKey(context, selectedProvider, apiKey)
                            if (ok) {
                                saveError = null
                                saveMessage = "Chave salva com segurança (criptografada)."
                                configured = KeyManager.getConfiguredProviders(context)
                            } else {
                                saveMessage = null
                                saveError = "Chave inválida para ${selectedProvider.displayName}. Confira o formato e tente de novo."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeviNeonGreen),
                    shape = RoundedCornerShape(12.dp),
                    enabled = keyLoaded
                ) {
                    Text("Salvar Chave", color = NeviDarkBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            KeyManager.deleteApiKey(context, selectedProvider)
                            apiKey = ""
                            saveMessage = "Chave de ${selectedProvider.displayName} apagada."
                            saveError = null
                            configured = KeyManager.getConfiguredProviders(context)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    enabled = keyLoaded && configured.contains(selectedProvider)
                ) {
                    Text("Apagar chave de ${selectedProvider.displayName}", color = Color(0xFFFF6B6B), fontSize = 15.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Cartão de zona de perigo
        Card(
            colors = CardDefaults.cardColors(containerColor = neviSurface().copy(alpha = 0.92f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFF8B0000).copy(alpha = 0.6f), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Zona de perigo",
                    color = neviTextPrimary(),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Apaga todos os seus chats e mensagens para sempre.",
                    color = neviTextSecondary(),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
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
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Apagar Memória", color = neviAccent()) },
            text = { Text("Tem certeza? Todos os seus chats e mensagens serão apagados para sempre.", color = neviTextPrimary()) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllMemory()
                        showConfirmDialog = false
                        onBack()
                    }
                ) {
                    Text("Sim, apagar tudo", color = Color.Red)
                }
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
