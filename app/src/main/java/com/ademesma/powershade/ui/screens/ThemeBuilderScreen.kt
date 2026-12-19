package com.ademesma.powershade.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.ui.AppState
import com.ademesma.powershade.ui.components.ColorRow
import com.ademesma.powershade.ui.motion.SharedMorphState
import com.ademesma.powershade.ui.components.SectionCard
import com.ademesma.powershade.ui.components.SliderRow
import com.ademesma.powershade.ui.theme.shadeColors

/**
 * Theme builder.
 *
 * The editor works on a local copy of the active theme and writes it as a *custom*
 * theme on save, so experimenting never destroys a preset. Every change also
 * updates the live panel immediately, which is the whole point of having the
 * overlay running.
 */
@Composable
fun ThemeBuilderScreen(
    appState: AppState,
    onBack: () -> Unit,
    morph: SharedMorphState? = null
) {
    val colors = shadeColors
    var draft by remember { mutableStateOf(appState.theme.copy(name = appState.theme.name)) }
    var nameField by remember { mutableStateOf(draft.name) }

    fun update(transform: (PowerTheme) -> PowerTheme) {
        draft = transform(draft)
        appState.setCustomTheme(draft)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.panelSurface)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = colors.cardTitle)
            }
            Text(
                "Theme builder",
                color = colors.cardTitle,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = {
                appState.setCustomTheme(draft.copy(name = nameField.ifBlank { "My theme" }))
                onBack()
            }) {
                Icon(Icons.Filled.Check, contentDescription = "Save", tint = colors.sliderActive)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)
        ) {
            item("preview") {
                // Shared-element destination: the gallery thumbnail lands here.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { loc -> morph?.target(loc.boundsInRoot()) }
                ) {
                    Box(
                        modifier = Modifier.alpha(if (morph?.pending == true) 0f else 1f)
                    ) {
                        LivePreview(draft)
                    }
                }
            }

            item("basics") {
                SectionCard(title = "Basics") {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                        OutlinedTextField(
                            value = nameField,
                            onValueChange = {
                                nameField = it
                                draft = draft.copy(name = it)
                            },
                            label = { Text("Theme name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    SliderRow(
                        title = "Panel opacity",
                        value = draft.panelOpacity.toFloat(),
                        range = 30f..100f,
                        onChange = { update { theme -> theme.copy(panelOpacity = it.toInt()) } },
                        valueLabel = { "${it.toInt()}%" }
                    )
                    SliderRow(
                        title = "Scrim dim behind panel",
                        value = draft.dimAmount.toFloat(),
                        range = 0f..100f,
                        onChange = { update { theme -> theme.copy(dimAmount = it.toInt()) } },
                        valueLabel = { "${it.toInt()}%" }
                    )
                    SliderRow(
                        title = "Panel corner radius",
                        value = draft.panelCornerRadiusDp.toFloat(),
                        range = 0f..44f,
                        onChange = { update { theme -> theme.copy(panelCornerRadiusDp = it.toInt()) } },
                        valueLabel = { "${it.toInt()}dp" }
                    )
                }
            }

            item("surfaces") {
                SectionCard(title = "Panel surface") {
                    ColorRow("Panel background", draft.panelColor) { value ->
                        update { it.copy(panelColor = value) }
                    }
                    ColorRow("Gradient start", draft.gradientStart) { value ->
                        update { it.copy(gradientStart = value) }
                    }
                    ColorRow("Gradient end", draft.gradientEnd) { value ->
                        update { it.copy(gradientEnd = value) }
                    }
                    ColorRow("Border", draft.borderColor) { value ->
                        update { it.copy(borderColor = value) }
                    }
                    SliderRow(
                        title = "Border width",
                        value = draft.borderWidthDp.toFloat(),
                        range = 0f..4f,
                        onChange = { update { theme -> theme.copy(borderWidthDp = it.toInt()) } },
                        valueLabel = { "${it.toInt()}dp" }
                    )
                }
            }

            item("accents") {
                SectionCard(title = "Accent & tiles") {
                    ColorRow("Accent colour", draft.accentColor) { value ->
                        update {
                            it.copy(
                                accentColor = value,
                                sliderThumbColor = value,
                                sliderActiveTrackColor = value,
                                tileActiveColor = com.ademesma.powershade.theming.ThemeManager
                                    .blendTileActive(value, it.isDark)
                            )
                        }
                    }
                    ColorRow("Tile active", draft.tileActiveColor) { value ->
                        update { it.copy(tileActiveColor = value) }
                    }
                    ColorRow("Tile inactive", draft.tileInactiveColor) { value ->
                        update { it.copy(tileInactiveColor = value) }
                    }
                    ColorRow("Tile label", draft.tileTextColor) { value ->
                        update { it.copy(tileTextColor = value) }
                    }
                    SliderRow(
                        title = "Tile corner radius",
                        value = draft.tileCornerRadiusDp.toFloat(),
                        range = 0f..30f,
                        onChange = { update { theme -> theme.copy(tileCornerRadiusDp = it.toInt()) } },
                        valueLabel = { "${it.toInt()}dp" }
                    )
                }
            }

            item("cards") {
                SectionCard(title = "Notification cards") {
                    ColorRow("Card background", draft.notificationCardColor) { value ->
                        update { it.copy(notificationCardColor = value) }
                    }
                    ColorRow("Title text", draft.notificationTitleColor) { value ->
                        update { it.copy(notificationTitleColor = value) }
                    }
                    ColorRow("Body text", draft.notificationBodyColor) { value ->
                        update { it.copy(notificationBodyColor = value) }
                    }
                    ColorRow("Timestamp", draft.notificationTimeColor) { value ->
                        update { it.copy(notificationTimeColor = value) }
                    }
                    SliderRow(
                        title = "Card corner radius",
                        value = draft.notificationCornerRadiusDp.toFloat(),
                        range = 0f..30f,
                        onChange = { update { theme -> theme.copy(notificationCornerRadiusDp = it.toInt()) } },
                        valueLabel = { "${it.toInt()}dp" }
                    )
                }
            }

            item("statusbar") {
                SectionCard(title = "Status bar") {
                    ColorRow("Bar background", draft.statusBarColor) { value ->
                        update { it.copy(statusBarColor = value) }
                    }
                    ColorRow("Icons", draft.statusBarIconColor) { value ->
                        update { it.copy(statusBarIconColor = value) }
                    }
                    ColorRow("Clock", draft.clockColor) { value ->
                        update { it.copy(clockColor = value) }
                    }
                }
            }

            item("sliders") {
                SectionCard(title = "Sliders") {
                    ColorRow("Track", draft.sliderTrackColor) { value ->
                        update { it.copy(sliderTrackColor = value) }
                    }
                    ColorRow("Active track", draft.sliderActiveTrackColor) { value ->
                        update { it.copy(sliderActiveTrackColor = value) }
                    }
                    ColorRow("Thumb", draft.sliderThumbColor) { value ->
                        update { it.copy(sliderThumbColor = value) }
                    }
                }
            }

            item("density") {
                SectionCard(title = "Layout density") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PowerTheme.LayoutDensity.entries.forEach { density ->
                            val active = draft.density == density
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) colors.sliderActive else colors.tileInactive)
                                    .clickable { update { it.copy(density = density) } }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    density.name.lowercase().replaceFirstChar { it.uppercase() },
                                    color = if (active) colors.onAccent else colors.tileLabel,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }

            item("actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = {
                        appState.setCustomTheme(draft)
                        onBack()
                    }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save theme")
                    }
                    Button(onClick = { draft = appState.theme; nameField = draft.name }, modifier = Modifier.weight(1f)) {
                        Text("Revert")
                    }
                }
            }
        }
    }
}

/** A live miniature of the panel reflecting the draft theme. */
@Composable
private fun LivePreview(theme: PowerTheme) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(theme.gradientStart.toInt()), Color(theme.gradientEnd.toInt()))
                )
            )
            .padding(14.dp)
    ) {
        Column {
            Text(
                "12:45",
                color = Color(theme.clockColor.toInt()),
                fontSize = 24.sp,
                fontWeight = FontWeight.Light
            )
            Text(
                theme.name,
                color = Color(theme.notificationBodyColor.toInt()),
                fontSize = 10.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(4) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(theme.tileCornerRadiusDp.dp))
                            .background(
                                if (index < 2) Color(theme.tileActiveColor.toInt())
                                else Color(theme.tileInactiveColor.toInt())
                            )
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(theme.notificationCornerRadiusDp.dp))
                    .background(Color(theme.notificationCardColor.toInt()))
                    .padding(8.dp)
            ) {
                Column {
                    Text(
                        "Notification title",
                        color = Color(theme.notificationTitleColor.toInt()),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    BasicTextField(
                        value = "Body text preview",
                        onValueChange = {},
                        readOnly = true,
                        textStyle = TextStyle(
                            color = Color(theme.notificationBodyColor.toInt()),
                            fontSize = 9.sp
                        )
                    )
                }
            }
        }
    }
}
