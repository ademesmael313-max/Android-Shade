package com.ademesma.powershade.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.tween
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedScroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.core.util.ThemeTransfer
import com.ademesma.powershade.theming.PresetThemes
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.ui.AppState
import com.ademesma.powershade.ui.components.Badge
import com.ademesma.powershade.ui.motion.HoldToConfirm
import com.ademesma.powershade.ui.motion.MorphActionButton
import com.ademesma.powershade.ui.motion.SharedMorphState
import com.ademesma.powershade.ui.motion.magnetic
import com.ademesma.powershade.ui.motion.pressScale
import com.ademesma.powershade.ui.motion.rememberRubberBand
import com.ademesma.powershade.ui.theme.GradientBrush
import com.ademesma.powershade.ui.components.ChoiceRow
import com.ademesma.powershade.ui.components.SectionCard
import com.ademesma.powershade.ui.components.SwitchRow
import com.ademesma.powershade.ui.theme.shadeColors
import kotlin.math.hypot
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
    onBack: () -> Unit,
    morph: SharedMorphState? = null
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get() }
    val colors = appState.theme.toShadeColors()
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf("all") }
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    var pointerLocal by remember { mutableStateOf<Offset?>(null) }
    var listRoot by remember { mutableStateOf(Offset.Zero) }
    val pointerRoot = pointerLocal?.let { listRoot + it }
    val rubber = rememberRubberBand()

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
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(rubber.connection)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.changedToUp()) pointerLocal = null
                        else pointerLocal = change.position
                    }
                }
            }
            .onGloballyPositioned { listRoot = it.boundsInRoot().topLeft },
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(rubber.spacing)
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
                    Button(onClick = onOpenBuilder, modifier = Modifier.weight(1f).magnetic()) {
                        Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Builder")
                    }
                    MorphActionButton(
                        label = "Export",
                        icon = Icons.Filled.CloudUpload,
                        onClick = { exportLauncher.launch("powershade-theme.json") },
                        modifier = Modifier.weight(1f),
                        container = colors.tileActive,
                        contentColor = colors.onAccent,
                        successColor = colors.onAccent
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MorphActionButton(
                        label = "Import",
                        icon = Icons.Filled.CloudDownload,
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.weight(1f),
                        container = colors.tileActive,
                        contentColor = colors.onAccent,
                        successColor = colors.onAccent
                    )
                    HoldToConfirm(
                        onConfirmed = {
                            prefs.activePresetId = "material_you"
                            prefs.customThemeJson = null
                            appState.applyPreset("material_you")
                            message = "Reset to Material You"
                        },
                        modifier = Modifier.weight(1f).height(36.dp),
                        holdMillis = 750,
                        fill = Color(0xFFEF4444).copy(alpha = 0.9f),
                        background = colors.tileInactive,
                        shape = RoundedCornerShape(10.dp)
                    ) { p ->
                        val on = p > 0.4f
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = if (on) Color.White else colors.tileLabel
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Reset",
                                color = if (on) Color.White else colors.tileLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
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

        item("filter") {
            SectionCard(title = "Filter") {
                ChoiceRow(
                    title = "",
                    options = listOf(
                        "all" to "All",
                        "dark" to "Dark",
                        "light" to "Light",
                        "pro" to "Pro"
                    ),
                    selected = filter,
                    onSelect = { filter = it }
                )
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

        itemsIndexed(PresetThemes.all, key = { _, preset -> preset.id }) { index, preset ->
            // Filter reflow: non-matching cards collapse their height so every
            // remaining card glides smoothly to its new coordinates instead of
            // teleporting; matching cards enter with a staggered cascade.
            val show = when (filter) {
                "dark" -> preset.isDark
                "light" -> !preset.isDark
                "pro" -> preset.premium
                else -> true
            }
            val delay = (index % 12) * 26
            AnimatedVisibility(
                visible = show,
                enter = fadeIn(tween(300, delayMillis = delay)) +
                    expandVertically(tween(360, delayMillis = delay)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(240))
            ) {
                ThemeCard(
                    theme = preset,
                    selected = prefs.activePresetId == preset.id,
                    locked = preset.premium && !prefs.premiumUnlocked,
                    glowPoint = pointerRoot,
                    onBounds = { rect -> bounds[preset.id] = rect },
                    onPreviewClick = {
                        if (preset.premium && !prefs.premiumUnlocked) {
                            message = "Premium theme — unlock from the About tab (free during beta)"
                        } else {
                            bounds[preset.id]?.let { rect -> morph?.capture(rect, preset) }
                            appState.applyPreset(preset.id)
                            message = null
                            onOpenBuilder()
                        }
                    },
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
    glowPoint: Offset?,
    onBounds: (Rect) -> Unit,
    onPreviewClick: () -> Unit,
    onClick: () -> Unit
) {
    val colors = shadeColors
    val shape = RoundedCornerShape(18.dp)
    val interaction = remember { MutableInteractionSource() }
    val previewInteraction = remember { MutableInteractionSource() }
    var myBounds by remember { mutableStateOf(Rect.Zero) }

    // Spotlight border glow: cards near the pointer light up as if a physical
    // flashlight were tracking across the grid.
    val accent = Color(theme.accentColor.toInt())
    val thresholdPx = with(LocalDensity.current) { 100.dp.toPx() }
    val glow = if (glowPoint == null) 0f else {
        val dx = maxOf(myBounds.left - glowPoint.x, 0f, glowPoint.x - myBounds.right)
        val dy = maxOf(myBounds.top - glowPoint.y, 0f, glowPoint.y - myBounds.bottom)
        (1f - hypot(dx, dy) / thresholdPx).coerceIn(0f, 1f)
    }
    val glowAnimated by animateFloatAsState(glow, tween(200), label = "cardGlow")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .graphicsLayer {
                scaleX = 1f + 0.012f * glowAnimated
                scaleY = 1f + 0.012f * glowAnimated
            }
            .clip(shape)
            .background(Color(theme.panelColor.toInt()))
            .border(
                width = if (selected) 2.dp else (1f + glowAnimated * 1.3f).dp,
                color = if (selected) accent
                else lerp(colors.border.copy(alpha = 0.6f), accent.copy(alpha = 0.95f), glowAnimated),
                shape = shape
            )
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .pressScale(interaction)
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInRoot()
                myBounds = rect
                onBounds(rect)
            }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Mini preview: header bar, two tiles, one notification card.
            Column(
                modifier = Modifier
                    .size(width = 54.dp, height = 54.dp)
                    .clickable(
                        interactionSource = previewInteraction,
                        indication = LocalIndication.current,
                        onClick = onPreviewClick
                    )
                    .pressScale(previewInteraction)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (theme.backgroundType == PowerTheme.BackgroundType.GRADIENT ||
                            theme.backgroundType == PowerTheme.BackgroundType.BLUR
                        ) {
                            GradientBrush.linearGradient(
                                listOf(
                                    Color(theme.gradientStart.toInt()),
                                    Color(theme.gradientEnd.toInt())
                                )
                            )
                        } else {
                            GradientBrush.linearGradient(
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
