package com.example.jetlagresetv3

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.jetlagresetv3.ui.FlightDeck
import com.example.jetlagresetv3.ui.theme.JetLagResetV3Theme
import com.jakewharton.threetenabp.AndroidThreeTen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)

        // Initialize ThreeTenABP
        AndroidThreeTen.init(this)

        enableEdgeToEdge()
        setContent {
            // Local state for UI-wide toggles (persist later as DataStore if desired)
            var isDarkMode by remember { mutableStateOf(false) }
            var use24Hour by remember { mutableStateOf(false) }
            var redShiftEnabled by remember { mutableStateOf(false) }

            JetLagResetV3Theme {
                androidx.compose.material3.Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    FlightDeck(
                        onBackClick = { finish() },
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = { isDarkMode = !isDarkMode },
                        redShiftEnabled = redShiftEnabled,
                        onToggleRedShift = { redShiftEnabled = !redShiftEnabled },
                        use24Hour = use24Hour,
                        onToggle24Hour = { use24Hour = !use24Hour },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}