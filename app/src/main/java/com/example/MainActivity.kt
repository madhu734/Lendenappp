package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.example.ui.LedgerDashboard

private val colors = lightColorScheme(
    primary = Color(0xFF194F3B), onPrimary = Color.White, background = Color(0xFFF5F4EE),
    surface = Color(0xFFFFFEFA), secondaryContainer = Color(0xFFE2EFE1)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme(colorScheme = colors) { LedgerDashboard() } }
    }
}

class QuickEntryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = colors) {
                LedgerDashboard(quick = true, onClose = ::finish)
            }
        }
    }
}
