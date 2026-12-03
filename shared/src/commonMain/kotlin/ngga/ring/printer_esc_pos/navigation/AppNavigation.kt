package ngga.ring.printer_esc_pos.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ngga.ring.printer_esc_pos.ui.screens.PrinterUiShowcaseScreen
import ngga.ring.printer_esc_pos.ui.screens.ProtocolHubScreen
import ngga.ring.printer_esc_pos.ui.screens.SetupPrinterScreen
import ngga.ring.printer_esc_pos.viewmodel.PrinterViewModel

enum class AppScreen {
    SETUP,
    PROTOCOL_HUB,
    UI_SHOWCASE
}

@Composable
fun AppNavigation(
    viewModel: PrinterViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    var currentScreen by remember { mutableStateOf(AppScreen.SETUP) }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (currentScreen) {
                AppScreen.SETUP -> {
                    SetupPrinterScreen(
                        viewModel = viewModel,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme,
                        onNavigateToShowcase = { currentScreen = AppScreen.UI_SHOWCASE }
                    )
                }

                AppScreen.PROTOCOL_HUB -> {
                    ProtocolHubScreen(
                        viewModel = viewModel,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme
                    )
                }

                AppScreen.UI_SHOWCASE -> {
                    PrinterUiShowcaseScreen(
                        viewModel = viewModel,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme,
                        onNavigateBack = { currentScreen = AppScreen.SETUP }
                    )
                }
            }
        }

        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            NavigationBarItem(
                selected = currentScreen == AppScreen.SETUP,
                onClick = { currentScreen = AppScreen.SETUP },
                icon = { Icon(Icons.Rounded.Build, contentDescription = null) },
                label = { Text("Setup & ESC/POS") }
            )
            NavigationBarItem(
                selected = currentScreen == AppScreen.PROTOCOL_HUB,
                onClick = { currentScreen = AppScreen.PROTOCOL_HUB },
                icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                label = { Text("Protocols & Catalog") }
            )
            NavigationBarItem(
                selected = currentScreen == AppScreen.UI_SHOWCASE,
                onClick = { currentScreen = AppScreen.UI_SHOWCASE },
                icon = { Icon(Icons.Rounded.Receipt, contentDescription = null) },
                label = { Text("UI Kit") }
            )
        }
    }
}
