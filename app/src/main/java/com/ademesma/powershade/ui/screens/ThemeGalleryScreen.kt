package com.ademesma.powershade.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.core.util.ThemeTransfer
import com.ademesma.powershade.theming.PresetThemes
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.ui.AppState
import com.ademesma.powershade.ui.components.Badge
import com.ademesma.powershade.ui.components.ChoiceRow
import com.ademesma.powershade.ui.components.SectionCard
import com.ademesma.powershade.ui.components.SwitchRow
import com.ademesma.powershade.ui.theme.shadeColors
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

/**
 * Theme gallery: mode selector, 16 presets with live mini-previews, wallpaper
 * colour extraction, and theme import/export.
 */
@Composable
fun ThemeGalleryScreen(
    appState: AppState,
    onOpenBuilder: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get() }
    val colors = appState.theme.toShadeColors()
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            val ok = ThemeTransfer.exportTo(context, uri, appState.theme)
            message = if (ok) "Theme exported" else "Export failed"
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val theme = ThemeTransfer.importFrom(context, uri, appState.themeManager)
            if (theme != null) {
                appState.refreshTheme()
                message = "Imported “${theme.name}”"
            } else {
                message = "That file is not a Power Shade theme"
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp)
    ) {
        item("mode") {
            SectionCard(title = "Appearance mode") {
                ChoiceRow(
                    title = "",
                    options = listOf(
                        "light" to "Light",
                        "dark" to "Dark",
                        "amoled" to "AMOLED",
                        "system" to "System"
                    ),
                    selected = prefs.themeMode,
                    onSelect = {
                        prefs.themeMode = it
                        appState.refreshTheme()
                    }
                )
                SwitchRow(
                    title = "Dynamic colour (Material You)",
                    subtitle = "Use the device's system palette on Android 12+",
                    checked = prefs.useDynamicColor,
                    onCheckedChange = {
                        prefs.useDynamicColor = it
                        appState.refreshTheme()
                    }
                )
                SwitchRow(
                    title = "Match wallpaper",
                    subtitle = "Pull the accent colour from your wallpaper",
                    checked = prefs.wallpaperThemeSync,
                    onCheckedChange = {
                        prefs.wallpaperThemeSync = it
                        if (it) scope.launch { appState.themeManager.refreshWallpaperAccent() }
                        appState.refreshTheme()
                    }
                )
            }
        }

        item("actions") {
            SectionCard(title = "Custom themes") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onOpenBuilder, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Builder")
                    }
                    Button(
                        onClick = { exportLauncher.launch("powershade-theme.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import")
                    }
                    Button(
                        onClick = {
                            prefs.activePresetId = "material_you"
                            prefs.customThemeJson = null
                            appState.applyPreset("material_you")
                            message = "Reset to Material You"
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset")
                    }
                }
                message?.let {
                    Text(
                        it,
                        color = colors.cardBody,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
            }
        }

        item("gallery_title") {
            Text(
                "Gallery",
                color = colors.cardTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 4.dp)
            )
        }

        items(PresetThemes.all, key = { it.id }) { preset ->
            ThemeCard(
                theme = preset,
                selected = prefs.activePresetId == preset.id,
                locked = preset.premium && !prefs.premiumUnlocked,
                onClick = {
                    if (preset.premium && !prefs.premiumUnlocked) {
                        message = "Premium theme — unlock from the About tab (free during beta)"
                    } else {
                        appState.applyPreset(preset.id)
                        message = null
                    }
                }
            )
        }

        item("footer") {
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ThemeCard(
    theme: PowerTheme,
    selected: Boolean,
    locked: Boolean,
    onClick: () -> Unit
) {
    val colors = shadeColors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .clip(shape)
            .background(Color(theme.panelColor.toInt()))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Color(theme.accentColor.toInt())
                else colors.border.copy(alpha = 0.6f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Mini preview: header bar, two tiles, one notification card.
            Column(
                modifier = Modifier
                    .size(width = 54.dp, height = 54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (theme.backgroundType == PowerTheme.BackgroundType.GRADIENT ||
                            theme.backgroundType == PowerTheme.BackgroundType.BLUR
                        ) {
                            Gradient.linearGradient(
                                listOf(
                                    Color(theme.gradientStart.toInt()),
                                    Color(theme.gradientEnd.toInt())
                                )
                            )
                        } else {
                            Gradient.linearGradient(
                                listOf(Color(theme.panelColor.toInt()), Color(theme.panelColor.toInt()))
                            )
                        }
                    )
                    .padding(5.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(
                        Modifier
                            .size(13.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(theme.tileActiveColor.toInt()))
                    )
                    Box(
                        Modifier
                            .size(13.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(theme.tileInactiveColor.toInt()))
                    )
                    Box(
                        Modifier
                            .size(13.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(theme.accentColor.toInt()))
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(theme.notificationCardColor.toInt()))
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.7f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(theme.notificationCardColor.toInt()).copy(alpha = 0.7f))
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        theme.name,
                        color = Color(theme.notificationTitleColor.toInt()),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (theme.premium) {
                        Spacer(Modifier.width(6.dp))
                        Badge("PRO", Color(theme.accentColor.toInt()))
                    }
                }
                Text(
                    text = buildString {
                        append(if (theme.isDark) "Dark" else "Light")
                        append(" · ")
                        append(
                            when (theme.backgroundType) {
                                PowerTheme.BackgroundType.SOLID -> "Solid"
                                PowerTheme.BackgroundType.GRADIENT -> "Gradient"
                                PowerTheme.BackgroundType.BLUR -> "Blur"
                                PowerTheme.BackgroundType.IMAGE -> "Image"
                            }
                        )
                    },
                    color = Color(theme.notificationBodyColor.toInt()),
                    fontSize = 10.5.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 4.dp)) {
                    listOf(
                        theme.accentColor,
                        theme.tileActiveColor,
                        theme.sliderThumbColor,
                        theme.notificationCardColor
                    ).forEach { swatch ->
                        Box(
                            Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.toInt()))
                        )
                    }
                }
            }

            if (locked) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = "Premium",
                    tint = Color(theme.notificationTimeColor.toInt()),
                    modifier = Modifier.size(16.dp)
                )
            } else if (selected) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(theme.accentColor.toInt())),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
