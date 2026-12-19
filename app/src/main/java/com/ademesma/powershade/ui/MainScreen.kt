package com.ademesma.powershade.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Scaffold
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Brush as OutlinedBrush
import androidx.compose.material.icons.outlined.Dashboard as OutlinedDashboard
import androidx.compose.material.icons.outlined.Info as OutlinedInfo
import androidx.compose.material.icons.outlined.Settings as OutlinedSettings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.ademesma.powershade.theming.ThemeManager
import com.ademesma.powershade.ui.motion.GlideTab
import com.ademesma.powershade.ui.motion.GlideTabBar
import com.ademesma.powershade.ui.motion.SharedMorphOverlay
import com.ademesma.powershade.ui.motion.SharedMorphState
import com.ademesma.powershade.ui.screens.AboutScreen
import com.ademesma.powershade.ui.screens.HomeScreen
import com.ademesma.powershade.ui.screens.SettingsHubScreen
import com.ademesma.powershade.ui.screens.ThemeBuilderScreen
import com.ademesma.powershade.ui.screens.ThemeGalleryScreen
import com.ademesma.powershade.ui.theme.GradientBrush
import com.ademesma.powershade.ui.theme.PowerShadeTheme
import com.ademesma.powershade.ui.theme.toShadeColors

private enum class Tab(val label: String) {
    HOME("Home"), THEMES("Themes"), SETTINGS("Settings"), ABOUT("About")
}

private val tabIds = setOf("home", "themes", "settings", "about")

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
    // Shared-element morph bookkeeping (theme gallery thumbnail → builder).
    val sharedMorph = remember { SharedMorphState() }

    BackHandler(enabled = detail != null) { detail = null }

    PowerShadeTheme(theme = theme) {
        val colors = theme.toShadeColors()
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = colors.panelSurface,
                bottomBar = {
                    GlideTabBar(
                        tabs = listOf(
                            GlideTab("Home", OutlinedDashboard, Icons.Filled.Dashboard),
                            GlideTab("Themes", OutlinedBrush, Icons.Filled.Brush),
                            GlideTab("Settings", OutlinedSettings, Icons.Filled.Settings),
                            GlideTab("About", OutlinedInfo, Icons.Filled.Info)
                        ),
                        selectedIndex = Tab.entries.indexOf(tab),
                        onSelect = { index ->
                            tab = Tab.entries[index]
                            detail = null
                        },
                        containerColor = colors.panelSurface,
                        pillColor = colors.tileActive,
                        activeColor = colors.onAccent,
                        inactiveColor = colors.tileLabel
                    )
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
                            val targetIsTab = targetState in tabIds
                            val currentIsTab = currentState in tabIds
                            when {
                                // Forward: push the new screen in from the right.
                                !targetIsTab && currentIsTab ->
                                    (slideInHorizontally(tween(360, easing = FastOutSlowInEasing)) { it } +
                                        fadeIn(tween(260, delayMillis = 60))) togetherWith
                                        (slideOutHorizontally(tween(360, easing = FastOutSlowInEasing)) { -it / 4 })
                                // Back: the detail screen exits to the right.
                                targetIsTab && !currentIsTab ->
                                    (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 4 } +
                                        fadeIn(tween(240))) togetherWith
                                        (slideOutHorizontally(tween(340, easing = FastOutSlowInEasing)) { it } +
                                            fadeOut(tween(260, delayMillis = 40)))
                                // Tab ↔ tab: soft crossfade with a small drift.
                                else ->
                                    (fadeIn(tween(240)) + slideInVertically(tween(300)) { it / 14 }) togetherWith
                                        (fadeOut(tween(180)) + slideOutVertically(tween(240)) { -it / 16 })
                            }
                        },
                        label = "screen"
                    ) { id ->
                        // Dim and recede the outgoing screen backward in 3D
                        // while the incoming screen slides over it.
                        val depth = remember { Animatable(0f) }
                        LaunchedEffect(transition.currentState) {
                            if (transition.currentState == EnterExitState.Exiting ||
                                transition.currentState == EnterExitState.PostExiting
                            ) {
                                depth.animateTo(1f, tween(360))
                            } else {
                                depth.snapTo(0f)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = depth.value
                                    scaleX = 1f - 0.10f * p
                                    scaleY = 1f - 0.10f * p
                                    alpha = 1f - 0.5f * p
                                    transformOrigin = TransformOrigin(0.12f, 0.5f)
                                }
                        ) {
                            when (id) {
                                "home" -> HomeScreen(
                                    appState = appState,
                                    onNavigateSettings = { detail = "general" },
                                    onNavigateThemes = { tab = Tab.THEMES }
                                )
                                "themes" -> ThemeGalleryScreen(
                                    appState = appState,
                                    onOpenBuilder = { detail = "builder" },
                                    onBack = { detail = null },
                                    morph = sharedMorph
                                )
                                "settings" -> SettingsHubScreen(
                                    appState = appState,
                                    detail = null,
                                    onOpenDetail = { detail = it },
                                    onCloseDetail = { detail = null }
                                )
                                "about" -> AboutScreen(appState = appState, onFinish = onFinish)
                                "builder" -> ThemeBuilderScreen(
                                    appState = appState,
                                    onBack = { detail = null },
                                    morph = sharedMorph
                                )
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

            // The morphing element flies above everything, in window space, so
            // its coordinates match `boundsInRoot()`.
            SharedMorphOverlay(sharedMorph, Modifier.fillMaxSize())
        }
    }
}
