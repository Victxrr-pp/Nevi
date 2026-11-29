package com.nevi.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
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
        
        Spacer(modifier = Modifier.height(32.dp))
        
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