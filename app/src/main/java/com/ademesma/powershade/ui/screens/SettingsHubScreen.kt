package com.ademesma.powershade.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedScroll.nestedScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.util.PermissionUtils
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.tiles.TileId
import com.ademesma.powershade.ui.AppState
import com.ademesma.powershade.ui.components.ChoiceRow
import com.ademesma.powershade.ui.motion.HoldToConfirm
import com.ademesma.powershade.ui.motion.rememberRubberBand
import com.ademesma.powershade.ui.motion.staggered
import com.ademesma.powershade.ui.components.SectionCard
import com.ademesma.powershade.ui.components.SliderRow
import com.ademesma.powershade.ui.components.SwitchRow
import com.ademesma.powershade.ui.theme.shadeColors

/** Categories shown on the settings hub. */
private data class Category(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

private val CATEGORIES = listOf(
    Category("general", "General", "Service, boot, permissions", Icons.Filled.Settings),
    Category("statusbar", "Status bar", "Clock, battery, signal, icons", Icons.Filled.Visibility),
    Category("panel", "Panel & header", "Density, radius, weather, background", Icons.Filled.Wallpaper),
    Category("notifications", "Notifications", "Grouping, timestamps, sorting", Icons.Filled.Notifications),
    Category("tiles", "Quick settings", "Grid, tiles, brightness, volume", Icons.Filled.Tune),
    Category("theme", "Theme & layout", "Density, blur, dim, wallpaper colours", Icons.Filled.Brightness7)
)

@Composable
fun SettingsHubScreen(
    appState: AppState,
    detail: String?,
    onOpenDetail: (String) -> Unit,
    onCloseDetail: () -> Unit
) {
    val colors = shadeColors
    AnimatedContent(targetState = detail, label = "settingsDetail") { current ->
        if (current == null) {
            val rubber = rememberRubberBand()
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(rubber.connection),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(rubber.spacing)
            ) {
                item("title") {
                    Text(
                        "Settings",
                        color = colors.cardTitle,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(start = 18.dp, bottom = 6.dp)
                            .staggered(0)
                    )
                }
                itemsIndexed(CATEGORIES) { index, category ->
                    Box(modifier = Modifier.fillMaxWidth().staggered(index + 1)) {
                        CategoryRow(category) { onOpenDetail(category.id) }
                    }
                }
                item("reset") {
                    SectionCard(title = "Danger zone", modifier = Modifier.staggered(7)) {
                        HoldToConfirm(
                            onConfirmed = {
                                appState.themeManager.resetToDefault()
                                appState.refreshTheme()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            holdMillis = 850,
                            fill = Color(0xFFEF4444).copy(alpha = 0.9f),
                            background = colors.cardSurface,
                            shape = RoundedCornerShape(12.dp)
                        ) { p ->
                            val onFill = p > 0.4f
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = if (onFill) Color.White else colors.cardBody,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "Reset every preference to defaults · hold",
                                    color = if (onFill) Color.White else colors.cardBody,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
                item("spacer") { Spacer(Modifier.height(20.dp)) }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCloseDetail) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = colors.cardTitle)
                    }
                    Text(
                        CATEGORIES.firstOrNull { it.id == current }?.title ?: "Settings",
                        color = colors.cardTitle,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                when (current) {
                    "general" -> GeneralSettings(appState)
                    "statusbar" -> StatusBarSettings(appState)
                    "panel" -> PanelSettings(appState)
                    "notifications" -> NotificationSettings()
                    "tiles" -> QuickSettingsSettings()
                    "theme" -> ThemeAndLayoutSettings(appState)
                    else -> GeneralSettings(appState)
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(category: Category, onClick: () -> Unit) {
    val colors = shadeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.cardSurface.copy(alpha = 0.9f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(colors.tileActive.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(category.icon, contentDescription = null, tint = colors.tileIconActive, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(category.title, color = colors.cardTitle, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(category.subtitle, color = colors.cardBody, fontSize = 11.sp)
        }
        Text("›", color = colors.cardTime, fontSize = 18.sp)
    }
}

// ---------------------------------------------------------------- General

@Composable
private fun GeneralSettings(appState: AppState) {
    val colors = shadeColors
    val context = LocalContext.current
    val prefs = remember { Prefs.get() }

    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp)) {
        item("master") {
            SectionCard(title = "Service") {
                SwitchRow(
                    title = "Power Shade enabled",
                    subtitle = "Master switch for the custom panel and status bar",
                    checked = prefs.masterEnabled,
                    onCheckedChange = {
                        prefs.masterEnabled = it
                        appState.setServiceEnabled(it)
                    }
                )
                SwitchRow(
                    title = "Start on boot",
                    subtitle = "Restore the shade automatically after a reboot",
                    checked = prefs.autoStartOnBoot,
                    onCheckedChange = { prefs.autoStartOnBoot = it }
                )
                SwitchRow(
                    title = "Allow on lock screen",
                    subtitle = "Show the panel above the keyguard",
                    checked = prefs.startOnLockScreen,
                    onCheckedChange = { prefs.startOnLockScreen = it }
                )
            }
        }

        item("features") {
            SectionCard(title = "Components") {
                SwitchRow(
                    title = "Custom status bar",
                    subtitle = "Draw the clock, battery and signal row",
                    checked = prefs.statusBarEnabled,
                    onCheckedChange = {
                        prefs.statusBarEnabled = it
                        com.ademesma.powershade.panel.ShadeWindowManager.current()
                            ?.refreshStatusBarVisibility(it)
                    }
                )
                SwitchRow(
                    title = "Notification panel",
                    subtitle = "Replace the swipe-down shade",
                    checked = prefs.panelEnabled,
                    onCheckedChange = { prefs.panelEnabled = it }
                )
                SwitchRow(
                    title = "Quick settings",
                    subtitle = "Show the tile grid inside the panel",
                    checked = prefs.quickSettingsEnabled,
                    onCheckedChange = { prefs.quickSettingsEnabled = it }
                )
            }
        }

        item("perm") {
            SectionCard(title = "Permissions", subtitle = "Tap any missing item to grant it.") {
                com.ademesma.powershade.ui.components.GrantRow(
                    "Display over other apps",
                    "Draw the overlay",
                    PermissionUtils.hasOverlay(context)
                ) { PermissionUtils.launch(context, PermissionUtils.overlayIntent(context)) }
                com.ademesma.powershade.ui.components.GrantRow(
                    "Notification access",
                    "Read notifications",
                    PermissionUtils.isNotificationListenerEnabled(context)
                ) { PermissionUtils.launch(context, PermissionUtils.notificationListenerIntent()) }
                com.ademesma.powershade.ui.components.GrantRow(
                    "Accessibility",
                    "Detect the swipe gesture",
                    PermissionUtils.isAccessibilityEnabled(context)
                ) { PermissionUtils.launch(context, PermissionUtils.accessibilityIntent()) }
                com.ademesma.powershade.ui.components.GrantRow(
                    "Modify system settings",
                    "Toggle Wi-Fi and brightness",
                    PermissionUtils.hasWriteSettings(context)
                ) { PermissionUtils.launch(context, PermissionUtils.writeSettingsIntent(context)) }
                com.ademesma.powershade.ui.components.GrantRow(
                    "Do not disturb access",
                    "Control the DND tile",
                    PermissionUtils.hasDndAccess(context)
                ) { PermissionUtils.launch(context, PermissionUtils.dndAccessIntent(context)) }
                com.ademesma.powershade.ui.components.GrantRow(
                    "Ignore battery optimisation",
                    "Survive background limits",
                    PermissionUtils.isIgnoringBatteryOptimizations(context)
                ) { PermissionUtils.launch(context, PermissionUtils.batteryOptimizationIntent(context)) }
            }
        }

        item("system") {
            SectionCard(title = "System") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { PermissionUtils.launch(context, com.ademesma.powershade.tiles.TileController.appDetailsIntent(context)) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text("App info & notification settings", color = colors.cardBody, fontSize = 12.sp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            PermissionUtils.launch(
                                context,
                                Intent(AndroidSettings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text("Developer options", color = colors.cardBody, fontSize = 12.sp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Status bar

@Composable
private fun StatusBarSettings(appState: AppState) {
    val colors = shadeColors
    val prefs = remember { Prefs.get() }
    var tick by remember { mutableStateOf(0) }

    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp)) {
        item("clock") {
            SectionCard(title = "Clock") {
                SwitchRow(
                    title = "24-hour clock",
                    checked = prefs.clock24h,
                    onCheckedChange = { prefs.clock24h = it; tick++ }
                )
                SwitchRow(
                    title = "Show seconds",
                    checked = prefs.clockSeconds,
                    onCheckedChange = { prefs.clockSeconds = it; tick++ }
                )
                ChoiceRow(
                    title = "Clock position",
                    options = listOf("left" to "Left", "center" to "Center", "right" to "Right"),
                    selected = prefs.clockPosition,
                    onSelect = { prefs.clockPosition = it; tick++ }
                )
                SliderRow(
                    title = "Clock size",
                    value = prefs.clockSizeSp.toFloat(),
                    range = 9f..20f,
                    onChange = { prefs.clockSizeSp = it.toInt(); tick++ },
                    valueLabel = { "${it.toInt()}sp" }
                )
            }
        }
        item("date") {
            SectionCard(title = "Date") {
                SwitchRow(
                    title = "Show date",
                    checked = prefs.showStatusDate,
                    onCheckedChange = { prefs.showStatusDate = it; tick++ }
                )
                ChoiceRow(
                    title = "Date format",
                    options = listOf(
                        "EEE, d MMM" to "Short",
                        "d MMMM" to "Medium",
                        "dd/MM/yyyy" to "Numeric"
                    ),
                    selected = prefs.dateFormat,
                    onSelect = { prefs.dateFormat = it; tick++ }
                )
            }
        }
        item("battery") {
            SectionCard(title = "Battery") {
                SwitchRow(
                    title = "Show battery",
                    checked = prefs.showBattery,
                    onCheckedChange = { prefs.showBattery = it; tick++ }
                )
                SwitchRow(
                    title = "Show percentage",
                    checked = prefs.showBatteryPercent,
                    onCheckedChange = { prefs.showBatteryPercent = it; tick++ }
                )
                SwitchRow(
                    title = "Percentage inside icon",
                    checked = prefs.batteryPercentInside,
                    onCheckedChange = { prefs.batteryPercentInside = it; tick++ }
                )
                ChoiceRow(
                    title = "Battery style",
                    options = listOf(
                        "horizontal" to "Bar",
                        "capsule" to "Capsule",
                        "circle" to "Circle",
                        "square" to "Square"
                    ),
                    selected = prefs.batteryStyle,
                    onSelect = { prefs.batteryStyle = it; tick++ }
                )
            }
        }
        item("signal") {
            SectionCard(title = "Signal & Wi-Fi") {
                SwitchRow(
                    title = "Show signal",
                    checked = prefs.showSignal,
                    onCheckedChange = { prefs.showSignal = it; tick++ }
                )
                ChoiceRow(
                    title = "Signal style",
                    options = listOf("bars" to "Bars", "triangle" to "Triangle"),
                    selected = prefs.signalStyle,
                    onSelect = { prefs.signalStyle = it; tick++ }
                )
                SwitchRow(
                    title = "Show Wi-Fi",
                    checked = prefs.showStatusWifi,
                    onCheckedChange = { prefs.showStatusWifi = it; tick++ }
                )
                ChoiceRow(
                    title = "Wi-Fi style",
                    options = listOf("waves" to "Waves", "dot" to "Dot"),
                    selected = prefs.wifiStyle,
                    onSelect = { prefs.wifiStyle = it; tick++ }
                )
                SwitchRow(
                    title = "Network speed",
                    subtitle = "Show live download rate in the bar",
                    checked = prefs.showNetworkSpeed,
                    onCheckedChange = { prefs.showNetworkSpeed = it; tick++ }
                )
            }
        }
        item("size") {
            SectionCard(title = "Bar size") {
                SliderRow(
                    title = "Status bar height",
                    value = prefs.statusBarHeightDp.toFloat(),
                    range = 22f..44f,
                    onChange = {
                        prefs.statusBarHeightDp = it.toInt()
                        com.ademesma.powershade.panel.ShadeWindowManager.current()?.updateStatusBarHeight()
                        tick++
                    },
                    valueLabel = { "${it.toInt()}dp" }
                )
            }
        }
    }
    if (tick < 0) appState.refreshTheme()
}

// ---------------------------------------------------------------- Panel

@Composable
private fun PanelSettings(appState: AppState) {
    val context = LocalContext.current
    val colors = shadeColors
    val prefs = remember { Prefs.get() }
    var tick by remember { mutableStateOf(0) }

    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp)) {
        item("layout") {
            SectionCard(title = "Layout") {
                ChoiceRow(
                    title = "Density",
                    options = listOf(
                        "compact" to "Compact",
                        "comfortable" to "Comfortable",
                        "spacious" to "Spacious"
                    ),
                    selected = prefs.panelLayoutDensity,
                    onSelect = {
                        prefs.panelLayoutDensity = it
                        appState.themeManager.refresh()
                        tick++
                    }
                )
                SliderRow(
                    title = "Panel corner radius",
                    value = prefs.panelCornerRadiusDp.toFloat(),
                    range = 0f..44f,
                    onChange = {
                        prefs.panelCornerRadiusDp = it.toInt()
                        appState.themeManager.refresh()
                        tick++
                    },
                    valueLabel = { "${it.toInt()}dp" }
                )
                SliderRow(
                    title = "Panel opacity",
                    value = prefs.panelOpacity.toFloat(),
                    range = 30f..100f,
                    onChange = {
                        prefs.panelOpacity = it.toInt()
                        appState.themeManager.refresh()
                        tick++
                    },
                    valueLabel = { "${it.toInt()}%" }
                )
            }
        }
        item("header") {
            SectionCard(title = "Header") {
                SwitchRow(
                    title = "Show date",
                    checked = prefs.showHeaderDate,
                    onCheckedChange = { prefs.showHeaderDate = it; tick++ }
                )
                SwitchRow(
                    title = "Show avatar",
                    checked = prefs.showHeaderAvatar,
                    onCheckedChange = { prefs.showHeaderAvatar = it; tick++ }
                )
                SwitchRow(
                    title = "Show search bar",
                    checked = prefs.showHeaderSearch,
                    onCheckedChange = { prefs.showHeaderSearch = it; tick++ }
                )
                SwitchRow(
                    title = "Weather widget",
                    subtitle = if (prefs.premiumUnlocked) "Uses Open-Meteo"
                    else "Uses Open-Meteo (premium in release builds)",
                    checked = prefs.showHeaderWeather,
                    onCheckedChange = { prefs.showHeaderWeather = it; tick++ }
                )
                com.ademesma.powershade.ui.components.ColorRow(
                    title = "Header tint",
                    color = appState.theme.headerColor
                ) { value ->
                    appState.setCustomTheme(appState.theme.copy(headerColor = value))
                    tick++
                }
            }
        }
        item("weather_city") {
            SectionCard(title = "Weather location") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    androidx.compose.material3.OutlinedTextField(
                        value = prefs.headerWeatherCity,
                        onValueChange = { prefs.headerWeatherCity = it },
                        label = { Text("City (blank = default)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        item("effects") {
            SectionCard(title = "Effects") {
                SliderRow(
                    title = "Background blur",
                    value = prefs.blurRadius.toFloat(),
                    range = 0f..25f,
                    onChange = {
                        prefs.blurRadius = it.toInt()
                        appState.themeManager.refresh()
                        tick++
                    },
                    valueLabel = { "${it.toInt()}" }
                )
                SliderRow(
                    title = "Dim behind panel",
                    value = prefs.dimBehindPanel.toFloat(),
                    range = 0f..100f,
                    onChange = {
                        prefs.dimBehindPanel = it.toInt()
                        appState.themeManager.refresh()
                        tick++
                    },
                    valueLabel = { "${it.toInt()}%" }
                )
                SliderRow(
                    title = "Background image dimming",
                    value = prefs.backgroundImageDim.toFloat(),
                    range = 0f..100f,
                    onChange = { prefs.backgroundImageDim = it.toInt(); tick++ },
                    valueLabel = { "${it.toInt()}%" }
                )
            }
        }
        item("background_image") {
            SectionCard(
                title = "Panel background image",
                subtitle = prefs.panelBackgroundPath?.let { "Custom image set" } ?: "Using the theme gradient"
            ) {
                val imagePicker = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                ) { uri: android.net.Uri? ->
                    if (uri != null) {
                        val stream = context.contentResolver.openInputStream(uri)
                        if (stream != null) {
                            com.ademesma.powershade.ui.shade.persistBackgroundImage(context, prefs, stream)
                            tick++
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    androidx.compose.material3.Button(
                        onClick = { imagePicker.launch(arrayOf("image/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Choose image") }
                    androidx.compose.material3.Button(
                        onClick = {
                            com.ademesma.powershade.ui.shade.clearBackgroundImage(prefs)
                            tick++
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Clear") }
                }
            }
        }

        item("sliders") {
            SectionCard(title = "Sliders in panel") {
                SwitchRow(
                    title = "Brightness slider",
                    checked = prefs.showBrightnessSlider,
                    onCheckedChange = { prefs.showBrightnessSlider = it; tick++ }
                )
                SwitchRow(
                    title = "Volume panel",
                    checked = prefs.showVolumePanel,
                    onCheckedChange = { prefs.showVolumePanel = it; tick++ }
                )
                SwitchRow(
                    title = "Auto-brightness",
                    checked = prefs.brightnessAuto,
                    onCheckedChange = { prefs.brightnessAuto = it; tick++ }
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Notifications

@Composable
private fun NotificationSettings() {
    val colors = shadeColors
    val prefs = remember { Prefs.get() }
    var tick by remember { mutableStateOf(0) }
    val repository = remember { com.ademesma.powershade.notifications.NotificationRepository.get() }

    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp)) {
        item("display") {
            SectionCard(title = "Display") {
                SwitchRow(
                    title = "Group by app",
                    subtitle = "Stack notifications from the same app",
                    checked = prefs.groupByApp,
                    onCheckedChange = { prefs.groupByApp = it; tick++ }
                )
                SwitchRow(
                    title = "Show timestamps",
                    checked = prefs.showTimestamps,
                    onCheckedChange = { prefs.showTimestamps = it; tick++ }
                )
                SwitchRow(
                    title = "Hide silent notifications",
                    checked = prefs.hideSilent,
                    onCheckedChange = { prefs.hideSilent = it; tick++ }
                )
                SwitchRow(
                    title = "Show ongoing notifications",
                    checked = prefs.showOngoing,
                    onCheckedChange = { prefs.showOngoing = it; tick++ }
                )
                ChoiceRow(
                    title = "Sort by",
                    options = listOf("time" to "Time", "app" to "App", "priority" to "Priority"),
                    selected = prefs.sortMode,
                    onSelect = { prefs.sortMode = it; tick++ }
                )
                SliderRow(
                    title = "Card corner radius",
                    value = prefs.notificationCornerRadiusDp.toFloat(),
                    range = 0f..30f,
                    onChange = {
                        prefs.notificationCornerRadiusDp = it.toInt()
                        tick++
                    },
                    valueLabel = { "${it.toInt()}dp" }
                )
                SliderRow(
                    title = "Maximum notifications",
                    value = prefs.maxNotifications.toFloat(),
                    range = 10f..100f,
                    onChange = { prefs.maxNotifications = it.toInt(); tick++ },
                    valueLabel = { "${it.toInt()}" }
                )
            }
        }
        item("live") {
            SectionCard(
                title = "Currently captured",
                subtitle = "${repository.all().size} notification(s) in the repository"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { repository.clearAll() }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text("Clear captured cache", color = colors.cardBody, fontSize = 12.sp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            PermissionUtils.launch(
                                com.ademesma.powershade.PowerShadeApp.instance,
                                PermissionUtils.notificationListenerIntent()
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text("Open notification access settings", color = colors.cardBody, fontSize = 12.sp)
                }
            }
        }
    }
    if (tick < 0) Unit
}

// ---------------------------------------------------------------- Quick settings

@Composable
private fun QuickSettingsSettings() {
    val colors = shadeColors
    val context = LocalContext.current
    val prefs = remember { Prefs.get() }
    var tick by remember { mutableStateOf(0) }

    val activeIds = prefs.activeTileIds?.mapNotNull(TileId::from)?.takeIf { it.isNotEmpty() }
        ?: TileId.defaultOrder.filter { it.defaultEnabled }
    val ordered = remember(tick) { activeIds }

    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp)) {
        item("grid") {
            SectionCard(title = "Grid") {
                ChoiceRow(
                    title = "Columns",
                    options = listOf("3" to "3", "4" to "4", "5" to "5", "6" to "6"),
                    selected = prefs.qsColumns.toString(),
                    onSelect = { prefs.qsColumns = it.toInt(); tick++ }
                )
                ChoiceRow(
                    title = "Rows",
                    options = listOf("1" to "1", "2" to "2", "3" to "3", "4" to "4"),
                    selected = prefs.qsRows.toString(),
                    onSelect = { prefs.qsRows = it.toInt(); tick++ }
                )
                ChoiceRow(
                    title = "Tile size",
                    options = listOf("small" to "S", "medium" to "M", "large" to "L"),
                    selected = prefs.tileSize,
                    onSelect = { prefs.tileSize = it; tick++ }
                )
                SliderRow(
                    title = "Tile corner radius",
                    value = prefs.tileCornerRadiusDp.toFloat(),
                    range = 0f..30f,
                    onChange = {
                        prefs.tileCornerRadiusDp = it.toInt()
                        tick++
                    },
                    valueLabel = { "${it.toInt()}dp" }
                )
                SwitchRow(
                    title = "Tile labels",
                    checked = prefs.tileLabelsVisible,
                    onCheckedChange = { prefs.tileLabelsVisible = it; tick++ }
                )
            }
        }

        item("active_title") {
            val activeCount = ordered.size
            Text(
                "Active tiles ($activeCount) — tap to remove",
                color = colors.cardTitle,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 18.dp, top = 8.dp, bottom = 4.dp)
            )
        }

        itemsIndexed(ordered) { index, tile ->
            TileEditorRow(
                tile = tile,
                index = index,
                onRemove = {
                    val updated = ordered.toMutableList().also { it.remove(tile) }
                    prefs.activeTileIds = updated.map { it.id }
                    tick++
                },
                onMoveUp = {
                    if (index > 0) {
                        val updated = ordered.toMutableList()
                        val item = updated.removeAt(index)
                        updated.add(index - 1, item)
                        prefs.activeTileIds = updated.map { it.id }
                        tick++
                    }
                },
                onMoveDown = {
                    if (index < ordered.size - 1) {
                        val updated = ordered.toMutableList()
                        val item = updated.removeAt(index)
                        updated.add(index + 1, item)
                        prefs.activeTileIds = updated.map { it.id }
                        tick++
                    }
                }
            )
        }

        item("available_title") {
            Text(
                "Available tiles — tap to add",
                color = colors.cardTitle,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 4.dp)
            )
        }

        items(TileId.entries.filterNot { it in ordered }) { tile ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 3.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.cardSurface.copy(alpha = 0.85f))
                    .clickable {
                        val updated = ordered + tile
                        prefs.activeTileIds = updated.map { it.id }
                        tick++
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    tint = colors.cardBody,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(tile.label, color = colors.cardBody, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("+", color = colors.sliderActive, fontSize = 16.sp)
            }
        }

        item("reset_tiles") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        prefs.activeTileIds = null
                        tick++
                    }
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text("Restore default tiles", color = colors.sliderActive, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun TileEditorRow(
    tile: TileId,
    index: Int,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val colors = shadeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.cardSurface.copy(alpha = 0.9f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.DragHandle, contentDescription = null, tint = colors.cardTime, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("${index + 1}", color = colors.cardTime, fontSize = 10.sp, modifier = Modifier.width(14.dp))
        Icon(tile.icon, contentDescription = null, tint = colors.cardBody, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(8.dp))
        Text(tile.label, color = colors.cardTitle, fontSize = 12.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onMoveUp) { Text("↑", color = colors.cardBody, fontSize = 14.sp) }
        IconButton(onClick = onMoveDown) { Text("↓", color = colors.cardBody, fontSize = 14.sp) }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = colors.cardTime, modifier = Modifier.size(15.dp))
        }
    }
}

// ---------------------------------------------------------------- Theme & layout

@Composable
private fun ThemeAndLayoutSettings(appState: AppState) {
    val colors = shadeColors
    val prefs = remember { Prefs.get() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var tick by remember { mutableStateOf(0) }

    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp)) {
        item("mode") {
            SectionCard(title = "Theme mode") {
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
                        appState.themeManager.refresh()
                        appState.refreshTheme()
                        tick++
                    }
                )
                SwitchRow(
                    title = "Material You dynamic colour",
                    checked = prefs.useDynamicColor,
                    onCheckedChange = {
                        prefs.useDynamicColor = it
                        appState.themeManager.refresh()
                        appState.refreshTheme()
                        tick++
                    }
                )
                SwitchRow(
                    title = "Extract accent from wallpaper",
                    checked = prefs.extractWallpaperColors,
                    onCheckedChange = {
                        prefs.extractWallpaperColors = it
                        if (it) {
                            scope.launch {
                                appState.themeManager.refreshWallpaperAccent()
                                appState.refreshTheme()
                            }
                        }
                        tick++
                    }
                )
            }
        }
        item("geometry") {
            SectionCard(title = "Geometry") {
                SliderRow(
                    title = "Panel corner radius",
                    value = prefs.panelCornerRadiusDp.toFloat(),
                    range = 0f..44f,
                    onChange = {
                        prefs.panelCornerRadiusDp = it.toInt()
                        appState.themeManager.refresh()
                        tick++
                    },
                    valueLabel = { "${it.toInt()}dp" }
                )
                SliderRow(
                    title = "Tile corner radius",
                    value = prefs.tileCornerRadiusDp.toFloat(),
                    range = 0f..30f,
                    onChange = {
                        prefs.tileCornerRadiusDp = it.toInt()
                        appState.themeManager.refresh()
                        tick++
                    },
                    valueLabel = { "${it.toInt()}dp" }
                )
                SliderRow(
                    title = "Notification corner radius",
                    value = prefs.notificationCornerRadiusDp.toFloat(),
                    range = 0f..30f,
                    onChange = {
                        prefs.notificationCornerRadiusDp = it.toInt()
                        appState.themeManager.refresh()
                        tick++
                    },
                    valueLabel = { "${it.toInt()}dp" }
                )
            }
        }
        item("density") {
            SectionCard(title = "Density") {
                ChoiceRow(
                    title = "",
                    options = listOf(
                        "compact" to "Compact",
                        "comfortable" to "Comfortable",
                        "spacious" to "Spacious"
                    ),
                    selected = prefs.panelLayoutDensity,
                    onSelect = {
                        prefs.panelLayoutDensity = it
                        appState.themeManager.refresh()
                        tick++
                    }
                )
            }
        }
        item("about_theme") {
            SectionCard(title = "Active theme") {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Column {
                        Text(appState.theme.name, color = colors.cardTitle, fontSize = 13.sp)
                        Text(
                            "id: ${appState.theme.id} · ${if (appState.theme.isDark) "dark" else "light"}",
                            color = colors.cardTime,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun colors = shadeColors
