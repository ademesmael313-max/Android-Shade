package com.ademesma.powershade.ui.shade

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.FilterDrama
import androidx.compose.material.icons.filled.Foggy

import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.util.Formatters
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.ui.motion.RollingNumber
import com.ademesma.powershade.ui.motion.ShimmerBox
import com.ademesma.powershade.ui.motion.SkeletonHandoff
import com.ademesma.powershade.core.util.ScreenUtils
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.ui.theme.toShadeColors
import com.ademesma.powershade.weather.WeatherData
import com.ademesma.powershade.weather.WeatherRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The top of the panel: big clock, greeting, date, and the weather / avatar /
 * search affordances. Mirrors the layout of a modern system shade but every
 * element is independently toggleable from Settings → Panel.
 */
@Composable
fun ShadeHeader(
    theme: PowerTheme,
    onOpenSettings: () -> Unit
) {
    val colors = theme.toShadeColors()
    val prefs = remember { Prefs.get() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val weatherRepo = remember { WeatherRepository(prefs) }
    val weather by weatherRepo.weather.collectAsState()
    val weatherLoading by weatherRepo.loading.collectAsState()

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    LaunchedEffect(Unit) {
        runCatching { weatherRepo.refresh() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                RollingNumber(
                    text = Formatters.clock(now, prefs.clock24h, prefs.clockSeconds),
                    color = colors.cardTitle,
                    fontSize = if (ScreenUtils.isTablet(context)) 40.sp else 32.sp,
                    fontWeight = FontWeight.Light
                )
                Text(
                    text = buildString {
                        if (prefs.showHeaderDate) {
                            append(Formatters.date(now, "EEEE, d MMMM"))
                        } else {
                            append(Formatters.greeting(now))
                        }
                    },
                    color = colors.cardBody,
                    fontSize = 12.sp
                )
            }

            if (prefs.showHeaderWeather) {
                WeatherChip(weather = weather, loading = weatherLoading, theme = theme, onClick = {
                    scope.launch { runCatching { weatherRepo.refresh(force = true) } }
                })
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (prefs.showHeaderAvatar) {
                UserAvatar(theme = theme, onClick = onOpenSettings)
                Spacer(Modifier.width(10.dp))
            }
            if (prefs.showHeaderSearch) {
                SearchPill(theme = theme, onClick = onOpenSettings, modifier = Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = "Power Shade settings",
                    tint = colors.cardBody
                )
            }
        }
    }
}

@Composable
private fun WeatherChip(
    weather: WeatherData?,
    loading: Boolean,
    theme: PowerTheme,
    onClick: () -> Unit
) {
    val colors = theme.toShadeColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.headerTint)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Skeleton handoff: shimmer dissolves into the live weather.
        SkeletonHandoff(
            showSkeleton = weather == null && loading,
            skeleton = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ShimmerBox(
                        Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column {
                        ShimmerBox(
                            Modifier
                                .size(width = 46.dp, height = 13.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(Modifier.height(3.dp))
                        ShimmerBox(
                            Modifier
                                .size(width = 30.dp, height = 8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = weatherIcon(weather),
                    contentDescription = null,
                    tint = colors.cardTitle,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    RollingNumber(
                        text = weather?.let { "${it.temperatureC}°" } ?: "—",
                        color = colors.cardTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = weather?.let { it.city } ?: "Weather",
                        color = colors.cardBody,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun weatherIcon(weather: WeatherData?): ImageVector {
    val condition = weather?.condition?.lowercase().orEmpty()
    return when {
        condition.contains("clear") || condition.contains("sun") -> Icons.Filled.WbSunny
        condition.contains("thunder") || condition.contains("storm") -> Icons.Filled.Thunderstorm
        condition.contains("snow") -> Icons.Filled.AcUnit
        condition.contains("rain") || condition.contains("drizzle") -> Icons.Filled.WaterDrop
        condition.contains("fog") -> Icons.Filled.Foggy
        condition.contains("cloudy") -> Icons.Filled.Cloud
        condition.contains("partly") -> Icons.Filled.FilterDrama

        else -> Icons.Filled.WbCloudy
    }
}

@Composable
private fun UserAvatar(theme: PowerTheme, onClick: () -> Unit) {
    val colors = theme.toShadeColors()
    val initials = remember {
        runCatching {
            val name = android.os.Build.MODEL.replaceFirstChar { it.uppercase() }
            name.take(1)
        }.getOrDefault("P")
    }
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(Color(theme.accentColor.toInt()), Color(theme.tileActiveColor.toInt()))
                )
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = colors.onAccent,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SearchPill(theme: PowerTheme, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = theme.toShadeColors()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(colors.tileInactive.copy(alpha = 0.75f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.Search,
            contentDescription = null,
            tint = colors.cardTime,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text("Search notifications", color = colors.cardTime, fontSize = 12.sp)
    }
}
