package com.ademesma.powershade.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.BuildConfig
import com.ademesma.powershade.core.util.PermissionUtils
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.theming.PresetThemes
import com.ademesma.powershade.ui.AppState
import com.ademesma.powershade.ui.components.SectionCard
import com.ademesma.powershade.ui.components.SwitchRow
import com.ademesma.powershade.ui.theme.toShadeColors

/**
 * About: version, premium unlock, legal documents, and the honest "what this app
 * can and cannot do" list. Being explicit about platform limits here saves a lot
 * of confused one-star reviews.
 */
@Composable
fun AboutScreen(
    appState: AppState,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get() }
    val theme = appState.theme
    val colors = theme.toShadeColors()
    var dialog by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp)
    ) {
        item("hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(theme.accentColor.toInt()),
                                Color(theme.gradientEnd.toInt())
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Text(
                    "Power Shade",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "A fully customisable replacement for the Android notification panel, " +
                        "quick settings and status bar.",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }
        }

        item("premium") {
            SectionCard(title = "Power Shade Pro") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Verified, contentDescription = null, tint = colors.sliderActive)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (prefs.premiumUnlocked) "Pro unlocked" else "Unlock all ${PresetThemes.all.size} themes",
                            color = colors.cardTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "Premium themes, wallpaper colour sync and advanced blur. " +
                                "No billing is wired up in this build — the toggle is local.",
                            color = colors.cardBody,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
                SwitchRow(
                    title = "Premium features",
                    subtitle = "Local toggle for development and beta builds",
                    checked = prefs.premiumUnlocked,
                    onCheckedChange = {
                        prefs.premiumUnlocked = it
                        appState.refreshTheme()
                    }
                )
            }
        }

        item("links") {
            SectionCard(title = "Links") {
                LinkRow(Icons.Filled.StarRate, "Rate Power Shade") {
                    PermissionUtils.launch(
                        context,
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=${context.packageName}")
                        )
                    )
                }
                LinkRow(Icons.Filled.Share, "Share app") {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Power Shade — a fully customisable notification panel: " +
                                "https://play.google.com/store/apps/details?id=${context.packageName}"
                        )
                    }
                    PermissionUtils.launch(
                        context,
                        Intent.createChooser(send, "Share via")
                    )
                }
                LinkRow(Icons.Filled.Description, "Changelog") { dialog = "changelog" }
                LinkRow(Icons.Filled.Security, "Privacy policy") { dialog = "privacy" }
                LinkRow(Icons.Filled.Payment, "Licenses") { dialog = "licenses" }
                LinkRow(Icons.Filled.Favorite, "Credits") { dialog = "credits" }
            }
        }

        item("limits") {
            SectionCard(
                title = "What this app can't do",
                subtitle = "Android restricts these for every third-party app."
            ) {
                LimitNote("Toggle mobile data, NFC and airplane mode directly")
                LimitNote("Fully hide the system status bar without a privileged install")
                LimitNote("Make Wi-Fi/Bluetooth switches work on Android 13+ for non-system apps")
                LimitNote("Take real screenshots without the accessibility screenshot API (Android 11+)")
            }
        }

        item("permissions") {
            SectionCard(title = "Permissions in use") {
                Text(
                    "• Display over other apps — draw the overlay\n" +
                        "• Notification access — read notifications to display them\n" +
                        "• Accessibility — detect the swipe-down gesture\n" +
                        "• Modify system settings — brightness and rotation toggles\n" +
                        "• Internet — weather widget (Open-Meteo, no account)\n" +
                        "• Bluetooth / Wi-Fi / NFC state — read tile status\n\n" +
                        "No analytics, no ads, no data leaves the device except the " +
                        "weather request for the city you configure.",
                    color = colors.cardBody,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        item("footer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Made with Kotlin + Jetpack Compose",
                    color = colors.cardTime,
                    fontSize = 10.sp
                )
                Text(
                    "Open source under the Apache License 2.0",
                    color = colors.cardTime,
                    fontSize = 10.sp
                )
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.Button(onClick = onFinish) { Text("Close app") }
            }
        }
    }

    dialog?.let { which ->
        val (title, body) = when (which) {
            "changelog" -> "Changelog" to CHANGELOG
            "privacy" -> "Privacy policy" to PRIVACY
            "licenses" -> "Open source licenses" to LICENSES
            else -> "Credits" to CREDITS
        }
        AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = colors.cardSurface,
            title = { Text(title, color = colors.cardTitle) },
            text = {
                androidx.compose.foundation.lazy.LazyColumn {
                    item { Text(body, color = colors.cardBody, fontSize = 11.5.sp, lineHeight = 16.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = { dialog = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun LinkRow(icon: ImageVector, label: String, onClick: () -> Unit) {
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
                .size(28.dp)
                .clip(CircleShape)
                .background(colors.tileInactive),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.cardBody, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(label, color = colors.cardTitle, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
        Text("›", color = colors.cardTime, fontSize = 16.sp)
    }
}

@Composable
private fun LimitNote(text: String) {
    val colors = com.ademesma.powershade.ui.theme.shadeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            Icons.Filled.Bolt,
            contentDescription = null,
            tint = colors.cardTime,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text, color = colors.cardBody, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

private const val CHANGELOG = """1.0.0
• Custom sliding notification panel with spring animations
• 20 quick setting tiles, configurable grid (2–6 columns, 1–4 rows)
• Themed status bar: clock, battery, signal, Wi-Fi, network speed
• 16 built-in themes plus a full theme builder and import/export
• Brightness and per-stream volume sliders
• Weather widget (Open-Meteo, no API key)
• Material You dynamic colour on Android 12+
"""

private const val PRIVACY = """Power Shade keeps everything on your device.

Collected data: none.
Analytics: none.
Ads: none.

Notification content is read only to render it in the custom panel. It is held in
memory for the lifetime of the process and is never written to disk, uploaded, or
shared with any third party.

The optional weather widget sends a single HTTPS request to Open-Meteo containing
the city you configure (or a default city) to fetch current conditions. No device
identifier is attached. Open-Meteo's own privacy policy applies to that request.

Permissions are used exclusively for the features described on the About screen.
Uninstalling the app removes all stored preferences.
"""

private const val LICENSES = """This app is licensed under the Apache License, Version 2.0.

Third-party components:
• AndroidX / Jetpack Compose — Apache 2.0
• Kotlin & kotlinx.coroutines — Apache 2.0
• Gson — Apache 2.0
• Material Design Icons — Apache 2.0
• Open-Meteo weather API — CC-BY 4.0 (data attribution)

You may obtain a copy of the Apache License at
http://www.apache.org/licenses/LICENSE-2.0
"""

private const val CREDITS = """Design and implementation: Power Shade contributors.

Iconography: Google Material Symbols.
Weather data: Open-Meteo (open-meteo.com).
Typography: system default (Roboto / device font).

Inspired by the customisable shade experience users have asked for since
Android 5.0 — and by every OEM that already does it.
"""
