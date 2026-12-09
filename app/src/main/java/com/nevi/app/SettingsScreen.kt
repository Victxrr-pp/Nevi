package com.nevi.app

import androidx.compose.foundation.background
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
            .background(NeviDarkBackground)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = NeviNeonGreen)
            }
            Text(
                text = "Configurações",
                color = NeviNeonGreen,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Cartão do cofre: chave da API
        Card(
            colors = CardDefaults.cardColors(containerColor = NeviSurface.copy(alpha = 0.92f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NeviBorder.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lock, contentDescription = "Cofre", tint = NeviCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Chave da Groq",
                        color = NeviTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "É gratuita e fica guardada só no seu celular, como um cofre.",
                    color = NeviTextSecondary,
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
                        focusedBorderColor = NeviNeonGreen,
                        unfocusedBorderColor = NeviBorder,
                        focusedTextColor = NeviTextPrimary,
                        unfocusedTextColor = NeviTextPrimary,
                        focusedContainerColor = NeviDarkBackground,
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
            colors = CardDefaults.cardColors(containerColor = NeviSurface.copy(alpha = 0.92f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFF8B0000).copy(alpha = 0.6f), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Zona de perigo",
                    color = NeviTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Apaga todos os seus chats e mensagens para sempre.",
                    color = NeviTextSecondary,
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
            title = { Text("Apagar Memória", color = NeviNeonGreen) },
            text = { Text("Tem certeza? Todos os seus chats e mensagens serão apagados para sempre.", color = NeviTextPrimary) },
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
                    Text("Cancelar", color = NeviTextPrimary)
                }
            },
            containerColor = NeviSurface
        )
    }
}
