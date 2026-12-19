package com.ademesma.powershade.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.util.PermissionUtils
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.theming.PresetThemes
import com.ademesma.powershade.ui.AppState
import com.ademesma.powershade.ui.PreviewActivity
import com.ademesma.powershade.ui.components.GrantRow
import androidx.compose.ui.input.nestedScroll.nestedScroll
import com.ademesma.powershade.ui.components.SectionCard
import com.ademesma.powershade.ui.motion.rememberRubberBand
import com.ademesma.powershade.ui.motion.staggered
import com.ademesma.powershade.ui.theme.GradientBrush
import com.ademesma.powershade.ui.theme.toShadeColors

/**
 * Landing screen: master switch, live permission checklist, and shortcuts into
 * the two things people actually open this app for — themes and the panel layout.
 */
@Composable
fun HomeScreen(
    appState: AppState,
    onNavigateSettings: () -> Unit,
    onNavigateThemes: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get() }
    val theme = appState.theme
    val colors = theme.toShadeColors()
    val scope = rememberCoroutineScope()
    var refreshTick by remember { mutableIntStateOf(0) }

    val grants = appState.grants()
    val ready = appState.isReady()
    val activeTheme = remember(appState.theme) { PresetThemes.byId(prefs.activePresetId) }

    val rubber = rememberRubberBand()

    LazyColumn(
        modifier = Modifier.fillMaxSize().nestedScroll(rubber.connection),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(rubber.spacing)
    ) {
        item("hero") {
            Cascade(0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        GradientBrush.linearGradient(
                            listOf(
                                Color(theme.accentColor.toInt()).copy(alpha = 0.9f),
                                Color(theme.gradientEnd.toInt()).copy(alpha = 0.85f)
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Power, contentDescription = null, tint = Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Power Shade",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when {
                                !ready -> "Setup required — ${grants.size} permission(s) missing"
                                prefs.masterEnabled -> "Active · replacing your notification panel"
                                else -> "Paused · your system panel is showing"
                            },
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (!ready) {
                                appState.refreshGrants()
                            } else {
                                prefs.masterEnabled = !prefs.masterEnabled
                                appState.setServiceEnabled(prefs.masterEnabled)
                                refreshTick++
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(theme.accentColor.toInt())
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (prefs.masterEnabled) "Turn off" else "Turn on")
                    }
                    Button(
                        onClick = { PreviewActivity.launch(context) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.22f),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Preview")
                    }
                }
            }
        
            }}

        item("grants") {
            Cascade(1) {
            SectionCard(
                title = if (ready) "Permissions" else "Setup checklist",
                subtitle = if (ready) "Everything Power Shade needs is granted."
                else "Android requires these to replace the system panel."
            ) {
                GrantRow(
                    title = PermissionUtils.Grant.Overlay.title,
                    description = PermissionUtils.Grant.Overlay.description,
                    granted = PermissionUtils.hasOverlay(context),
                    onClick = {
                        PermissionUtils.launch(context, PermissionUtils.overlayIntent(context))
                        refreshTick++
                    }
                )
                GrantRow(
                    title = PermissionUtils.Grant.NotificationAccess.title,
                    description = PermissionUtils.Grant.NotificationAccess.description,
                    granted = PermissionUtils.isNotificationListenerEnabled(context),
                    onClick = {
                        PermissionUtils.launch(context, PermissionUtils.notificationListenerIntent())
                        refreshTick++
                    }
                )
                GrantRow(
                    title = PermissionUtils.Grant.Accessibility.title,
                    description = PermissionUtils.Grant.Accessibility.description,
                    granted = PermissionUtils.isAccessibilityEnabled(context),
                    onClick = {
                        PermissionUtils.launch(context, PermissionUtils.accessibilityIntent())
                        refreshTick++
                    }
                )
                GrantRow(
                    title = PermissionUtils.Grant.WriteSettings.title,
                    description = PermissionUtils.Grant.WriteSettings.description,
                    granted = PermissionUtils.hasWriteSettings(context),
                    onClick = {
                        PermissionUtils.launch(context, PermissionUtils.writeSettingsIntent(context))
                        refreshTick++
                    }
                )
                GrantRow(
                    title = PermissionUtils.Grant.PostNotifications.title,
                    description = PermissionUtils.Grant.PostNotifications.description,
                    granted = PermissionUtils.hasNotificationPermission(context),
                    onClick = {
                        PermissionUtils.launch(
                            context,
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                        refreshTick++
                    }
                )
            }
        
            }}

        item("battery") {
            Cascade(2) {
            AnimatedVisibility(visible = !PermissionUtils.isIgnoringBatteryOptimizations(context)) {
                SectionCard(title = "Keep it running") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.BatterySaver,
                            contentDescription = null,
                            tint = colors.sliderActive
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Battery optimisation can stop the shade from reopening after a reboot. Whitelist Power Shade to prevent that.",
                            color = colors.cardBody,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.padding(horizontal = 14.dp), horizontalArrangement = Arrangement.End) {
                        Button(onClick = {
                            PermissionUtils.launch(context, PermissionUtils.batteryOptimizationIntent(context))
                        }) { Text("Whitelist") }
                    }
                }
            }
        
            }}

        item("shortcuts") {
            Cascade(3) {
            SectionCard(title = "Personalise") {
                ShortcutRow(
                    title = "Theme gallery",
                    subtitle = "${PresetThemes.all.size} presets · ${activeTheme.name} selected",
                    icon = Icons.Filled.Brush,
                    onClick = onNavigateThemes
                )
                ShortcutRow(
                    title = "Panel & layout",
                    subtitle = "Grid size, density, sliders, radius",
                    icon = Icons.Filled.Tune,
                    onClick = onNavigateSettings
                )
            }
        
            }}

        item("status") {
            Cascade(4) {
            SectionCard(title = "Status") {
                StatusLine("Shade opens", "${prefs.shadeOpenCount}")
                StatusLine("Active theme", theme.name)
                StatusLine(
                    "Notification listener",
                    if (com.ademesma.powershade.services.PowerShadeNotificationListener.connected) "Connected"
                    else "Not connected"
                )
                StatusLine(
                    "Accessibility service",
                    if (PermissionUtils.isAccessibilityEnabled(context)) "Enabled" else "Disabled"
                )
            }
        
            }}
    }
}

/** Staggered cascade wrapper: children ease in one-by-one on first entry. */
@Composable
private fun Cascade(index: Int, content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().staggered(index)) { content() }
}

@Composable
private fun ShortcutRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val colors = com.ademesma.powershade.ui.theme.shadeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.tileActive.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.tileIconActive, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.cardTitle, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = colors.cardBody, fontSize = 11.sp)
        }
        Text("›", color = colors.cardTime, fontSize = 18.sp)
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    val colors = com.ademesma.powershade.ui.theme.shadeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
    ) {
        Text(label, color = colors.cardBody, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(value, color = colors.cardTitle, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
