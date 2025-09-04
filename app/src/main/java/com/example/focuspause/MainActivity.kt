package com.example.focuspause

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.focuspause.data.UserPreferences
import com.example.focuspause.data.dataStore
import com.example.focuspause.ui.screens.AppPickerScreen
import com.example.focuspause.ui.screens.BlockedAppsListScreen
import com.example.focuspause.ui.screens.DashboardScreen
import com.example.focuspause.ui.screens.SettingsScreen
import com.example.focuspause.ui.theme.FocusPauseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FocusPauseTheme {
                FocusPauseApp()
            }
        }
    }
}

@Composable
fun FocusPauseApp() {
    val context = LocalContext.current
    val userPreferences = remember { UserPreferences(context.dataStore) }
    
    var currentScreen by remember { mutableStateOf("dashboard") }
    
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        when (currentScreen) {
            "dashboard" -> {
                DashboardScreen(
                    userPreferences = userPreferences,
                    onAppPickerClick = { currentScreen = "app_picker" },
                    onSettingsClick = { currentScreen = "settings" },
                    onBlockedAppsClick = { currentScreen = "blocked_apps" },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            "settings" -> {
                SettingsScreen(
                    userPreferences = userPreferences,
                    onBackClick = { currentScreen = "dashboard" },
                    onAppPickerClick = { currentScreen = "app_picker" },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            "app_picker" -> {
                AppPickerScreen(
                    userPreferences = userPreferences,
                    onBackClick = { currentScreen = "dashboard" },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            "blocked_apps" -> {
                BlockedAppsListScreen(
                    userPreferences = userPreferences,
                    onBackClick = { currentScreen = "dashboard" },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}