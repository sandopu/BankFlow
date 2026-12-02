package com.bankflow.app.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bankflow.app.ui.viewmodel.BankFlowViewModel

enum class BottomDest(val label: String) {
    Home("Home"),
    Transactions("Transactions"),
    Analytics("Analytics"),
    Categories("Categories"),
    Settings("Settings")
}

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* Permissions handled gracefully on-device */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val perms = mutableListOf(
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())

        setContent {
            val vm: BankFlowViewModel = viewModel()
            val prefs by vm.preferences.collectAsState()
            var selected by remember { mutableStateOf(BottomDest.Home) }

            val colorScheme = if (prefs.darkTheme) darkColorScheme() else lightColorScheme()

            MaterialTheme(colorScheme = colorScheme) {
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            BottomDest.entries.forEach { dest ->
                                val icon = when (dest) {
                                    BottomDest.Home -> Icons.Default.Home
                                    BottomDest.Transactions -> Icons.Default.ReceiptLong
                                    BottomDest.Analytics -> Icons.Default.BarChart
                                    BottomDest.Categories -> Icons.Default.Category
                                    BottomDest.Settings -> Icons.Default.Settings
                                }
                                NavigationBarItem(
                                    selected = selected == dest,
                                    onClick = { selected = dest },
                                    icon = { Icon(icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Surface(modifier = Modifier.padding(innerPadding)) {
                        BankFlowScreenRouter(dest = selected, vm = vm)
                    }
                }
            }
        }
    }
}
