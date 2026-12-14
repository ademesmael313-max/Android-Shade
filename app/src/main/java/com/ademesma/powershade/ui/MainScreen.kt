package com.ademesma.powershade.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.ademesma.powershade.theming.ThemeManager
import com.ademesma.powershade.ui.screens.AboutScreen
import com.ademesma.powershade.ui.screens.HomeScreen
import com.ademesma.powershade.ui.screens.SettingsHubScreen
import com.ademesma.powershade.ui.screens.ThemeBuilderScreen
import com.ademesma.powershade.ui.screens.ThemeGalleryScreen
import com.ademesma.powershade.ui.theme.PowerShadeTheme
import com.ademesma.powershade.ui.theme.toShadeColors

private enum class Tab(val label: String) {
    HOME("Home"),
    THEMES("Themes"),
    SETTINGS("Settings"),
    ABOUT("About")
}

/**
 * Root composable for the settings app: a four-tab shell that always wraps content
 * in the *live* shade theme, so configuring a theme shows immediate results.
 */
@Composable
fun PowerShadeApp(onFinish: () -> Unit) {
    val context = LocalContext.current
    val themeManager = remember { ThemeManager(context) }
    val theme by themeManager.current.collectAsState()
    val appState = remember { AppState(context, themeManager) }

    LaunchedEffect(theme) { appState.syncTheme(theme) }

    var tab by remember { mutableStateOf(Tab.HOME) }
    // `detail` is a single string screen id used by every nested screen.
    var detail by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = detail != null) { detail = null }

    PowerShadeTheme(theme = theme) {
        val colors = theme.toShadeColors()
        Scaffold(
            containerColor = colors.panelSurface,
            bottomBar = {
                NavigationBar(containerColor = colors.panelSurface) {
                    Tab.entries.forEach { entry ->
                        NavigationBarItem(
                            selected = tab == entry && detail == null,
                            onClick = {
                                tab = entry
                                detail = null
                            },
                            icon = {
                                Icon(
                                    imageVector = when (entry) {
                                        Tab.HOME ->
                                            if (tab == entry) Icons.Filled.Dashboard else OutlinedDashboard
                                        Tab.THEMES ->
                                            if (tab == entry) Icons.Filled.Brush else OutlinedBrush
                                        Tab.SETTINGS ->
                                            if (tab == entry) Icons.Filled.Settings else OutlinedSettings
                                        Tab.ABOUT ->
                                            if (tab == entry) Icons.Filled.Info else OutlinedInfo
                                    },
                                    contentDescription = entry.label
                                )
                            },
                            label = { Text(entry.label) }
                        )
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        GradientBrush.verticalGradient(
                            listOf(colors.panelSurface, colors.tileInactive.copy(alpha = 0.35f))
                        )
                    )
                    .padding(padding)
            ) {
                // Single source of truth for the visible screen id.
                val screenId = detail ?: when (tab) {
                    Tab.HOME -> "home"
                    Tab.THEMES -> "themes"
                    Tab.SETTINGS -> "settings"
                    Tab.ABOUT -> "about"
                }
                AnimatedContent(
                    targetState = screenId,
                    transitionSpec = {
                        slideInHorizontally { it / 4 } togetherWith slideOutHorizontally { -it / 8 }
                    },
                    label = "screen"
                ) { id ->
                    when (id) {
                        "home" -> HomeScreen(
                            appState = appState,
                            onNavigateSettings = { detail = "general" },
                            onNavigateThemes = { tab = Tab.THEMES }
                        )
                        "themes" -> ThemeGalleryScreen(
                            appState = appState,
                            onOpenBuilder = { detail = "builder" },
                            onBack = { detail = null }
                        )
                        "settings" -> SettingsHubScreen(
                            appState = appState,
                            detail = null,
                            onOpenDetail = { detail = it },
                            onCloseDetail = { detail = null }
                        )
                        "about" -> AboutScreen(appState = appState, onFinish = onFinish)
                        "builder" -> ThemeBuilderScreen(appState = appState, onBack = { detail = null })
                        else -> SettingsHubScreen(
                            appState = appState,
                            detail = id,
                            onOpenDetail = { detail = it },
                            onCloseDetail = { detail = null }
                        )
                    }
                }
            }
        }
    }
}
