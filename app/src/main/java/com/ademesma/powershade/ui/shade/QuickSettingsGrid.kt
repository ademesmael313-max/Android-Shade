package com.ademesma.powershade.ui.shade

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.ui.motion.pressScale
import com.ademesma.powershade.ui.motion.staggered
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.tiles.TileController
import com.ademesma.powershade.tiles.TileId
import com.ademesma.powershade.tiles.TileState
import com.ademesma.powershade.ui.theme.toShadeColors

/**
 * The quick settings grid.
 *
 * Layout is data-driven: columns come from preferences, the number of visible
 * rows is `qsRows`, and "show more" expands to the full tile list. A frozen row
 * grid (rather than a LazyVerticalGrid) keeps it inside the panel's single
 * LazyColumn, which is what makes the shade scroll as one surface.
 */
@Composable
fun QuickSettingsGrid(
    controller: TileController,
    theme: PowerTheme,
    expandedTile: TileId?,
    onLongPressTile: (TileId) -> Unit
) {
    val colors = theme.toShadeColors()
    val prefs = remember { Prefs.get() }
    val states by controller.states.collectAsState()
    var showAll by remember { mutableStateOf(false) }

    val columns = prefs.qsColumns.coerceIn(2, 6)
    val rows = prefs.qsRows.coerceIn(1, 4)
    val activeIds = remember(states) { controller.activeTileIds() }
    val orderedIds = remember(activeIds) {
        activeIds.filter { id -> states.any { it.id == id } }
    }

    val limit = columns * rows
    val visible = if (showAll) orderedIds else orderedIds.take(limit)
    val hidden = orderedIds.size - visible.size
    val indexOf = remember(visible) { visible.mapIndexed { i, id -> id to i }.toMap() }

    Column(modifier = Modifier.fillMaxWidth()) {
        visible.chunked(columns).forEach { rowTiles ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(colors.cardSpacingDp.dp)
            ) {
                rowTiles.forEach { id ->
                    val state = states.firstOrNull { it.id == id }
                    Box(modifier = Modifier.weight(1f)) {
                        if (state != null) {
                            TileItem(
                                state = state,
                                theme = theme,
                                isExpanded = expandedTile == id,
                                staggerIndex = indexOf[id] ?: 0,
                                onToggle = { controller.toggle(id) },
                                onLongPress = { onLongPressTile(id) }
                            )
                        } else {
                            Spacer(Modifier.height(1.dp))
                        }
                    }
                }
                // Keep the last row aligned when it is not full.
                repeat(columns - rowTiles.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(colors.cardSpacingDp.dp))
        }

        if (hidden > 0 || showAll) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(colors.tileInactive.copy(alpha = 0.6f))
                    .combinedClickable(
                        onClick = { showAll = !showAll }
                    )
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (showAll) "Show less" else "Show ${hidden} more",
                    color = colors.tileLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun TileItem(
    state: TileState,
    theme: PowerTheme,
    isExpanded: Boolean,
    staggerIndex: Int,
    onToggle: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = theme.toShadeColors()
    val prefs = remember { Prefs.get() }
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(colors.tileCornerRadiusDp.dp)

    val background by animateColorAsState(
        targetValue = when {
            !state.available -> colors.tileInactive.copy(alpha = 0.45f)
            state.active -> colors.tileActive
            else -> colors.tileInactive
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tileBackground"
    )
    val scale by animateFloatAsState(
        targetValue = if (isExpanded) 0.95f else 1f,
        label = "tileScale"
    )

    val iconTint = when {
        !state.available -> colors.tileIconInactive.copy(alpha = 0.45f)
        state.active -> colors.tileIconActive
        else -> colors.tileIconInactive
    }
    val labelColor = when {
        !state.available -> colors.tileLabel.copy(alpha = 0.45f)
        state.active -> colors.tileIconActive
        else -> colors.tileLabel
    }

    val sizeDp = when (prefs.tileSize) {
        "small" -> 46
        "large" -> 76
        else -> 60
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(sizeDp.dp)
            .staggered(staggerIndex)
            .pressScale(interaction)
            .scale(scale)
            .clip(shape)
            .background(background)
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onToggle,
                onLongClick = onLongPress
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (state.active) state.id.activeIcon else state.id.icon,
            contentDescription = state.id.label,
            tint = iconTint,
            modifier = Modifier.size(if (prefs.tileSize == "small") 18.dp else 21.dp)
        )
        if (prefs.tileLabelsVisible) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = state.id.label,
                color = labelColor,
                fontSize = if (prefs.tileSize == "small") 8.sp else 9.5.sp,
                lineHeight = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (state.active) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}
