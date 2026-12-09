package com.nevi.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nevi.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: ChatViewModel) {
    val context = LocalContext.current
    var apiKey by remember { mutableStateOf(KeyManager.getApiKey(context) ?: "") }
    var showConfirmDialog by remember { mutableStateOf(false) }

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

        // Cartão do cofre: chave da API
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
                        text = "Chave da Groq",
                        color = neviTextPrimary(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "É gratuita e fica guardada só no seu celular, como um cofre.",
                    color = neviTextSecondary(),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Chave da Groq (gsk_...)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = neviAccent(),
                        unfocusedBorderColor = neviBorder(),
                        focusedTextColor = neviTextPrimary(),
                        unfocusedTextColor = neviTextPrimary(),
                        focusedContainerColor = neviBackground(),
                        unfocusedContainerColor = NeviDarkBackground
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        KeyManager.saveApiKey(context, apiKey)
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeviNeonGreen),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Salvar Chave", color = NeviDarkBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
