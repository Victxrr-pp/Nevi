package com.nevi.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
        Spacer(modifier = Modifier.height(32.dp))
        
        Text(
            text = "Configurações",
            color = NeviNeonGreen,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Insira sua chave da Groq (é gratuita).",
            color = NeviTextPrimary,
            fontSize = 16.sp,
            modifier = Modifier.align(Alignment.Start)
        )
        
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Chave da Groq (gsk_...)") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NeviNeonGreen,
                unfocusedBorderColor = NeviGray,
                focusedTextColor = NeviTextPrimary,
                unfocusedTextColor = NeviTextPrimary,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent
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

        Spacer(modifier = Modifier.weight(1f))

        // BOTÃO DE ESQUECER TUDO (Opção 3)
        Button(
            onClick = { showConfirmDialog = true },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B0000)), // Vermelho escuro
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Esquecer Tudo (Apagar Memória)", color = Color.White, fontSize = 16.sp)
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        TextButton(onClick = onBack) {
            Text("Voltar para o Chat", color = NeviCyan)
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
            containerColor = NeviGray
        )
    }
}