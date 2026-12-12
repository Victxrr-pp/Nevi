package com.nevi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nevi.app.ui.theme.NeviTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

@OptIn(ExperimentalComposeUiApi::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NeviTheme {
                // testTags estaveis expostos como resource-id para a
                // demonstracao instrumentada (UiAutomator By.res).
                // Sem efeito visual/comportamental.
                Box(Modifier.fillMaxSize().semantics(mergeDescendants = false) { testTagsAsResourceId = true }) {
                    ChatScreen()
                }
            }
        }
    }
}