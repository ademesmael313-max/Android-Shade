package com.ademesma.powershade.ui.shade

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedScroll.nestedScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.util.Haptics
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.ui.motion.DetentSheet
import com.ademesma.powershade.ui.motion.HoldToConfirm
import com.ademesma.powershade.ui.motion.rememberRubberBand
import com.ademesma.powershade.ui.motion.staggered
import com.ademesma.powershade.notifications.NotificationGroup
import com.ademesma.powershade.notifications.NotificationRepository
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.tiles.TileController
import com.ademesma.powershade.tiles.TileId
import com.ademesma.powershade.ui.theme.shadeColors
import com.ademesma.powershade.ui.theme.toShadeColors

/**
 * The scrollable body of the panel: header → quick settings → sliders →
 * notifications. Kept as a single [LazyColumn] so the notification list can be
 * virtualised while everything above it scrolls away naturally (the "fast
 * shade" behaviour users expect).
 */
@Composable
fun ShadeContent(
    theme: PowerTheme,
    onRequestClose: () -> Unit,
    onExpand: () -> Unit
) {
    val context = LocalContext.current
    val colors = theme.toShadeColors()
    val prefs = remember { Prefs.get() }
    val repository = remember { NotificationRepository.get() }
    val groups by repository.groups.collectAsState()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var restrictionMessage by remember { mutableStateOf<String?>(null) }
    // Read through `rememberUpdatedState` so the controller (remembered once)
    // always sees the latest lambda instead of capturing the first composition's.
    val currentClose by rememberUpdatedState(onRequestClose)
    val controller = remember {
        TileController(
            context = context,
            scope = scope,
            onOpenDetail = { tile ->
                if (tile == TileId.SCREENSHOT) {
                    restrictionMessage =
                        "Screenshots need the accessibility service on Android 11+. " +
                            "Use Power + Volume Down for now."
                }
            },
            onOpenAppSettings = {
                currentClose()
                context.startActivity(TileController.appDetailsIntent(context))
            }
        )
    }
    val expandedTile by controller.expandedTile.collectAsState()
    val rubber = rememberRubberBand()

    var notificationsExpanded by remember { mutableStateOf(true) }
    val visibleGroups = remember(groups) { groups }

    LaunchedEffect(Unit) { repository.markSeen() }

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = colors.panelPaddingDp.dp,
            end = colors.panelPaddingDp.dp,
            top = 6.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(colors.cardSpacingDp.dp + rubber.spacing),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(rubber.connection)
    ) {
        item(key = "header") {
            ShadeHeader(theme = theme, onOpenSettings = {
                onRequestClose()
                context.startActivity(TileController.appDetailsIntent(context))
            })
        }

        restrictionMessage?.let { message ->
            item(key = "restriction") {
                RestrictionBanner(
                    message = message,
                    theme = theme,
                    onDismiss = { restrictionMessage = null }
                )
            }
        }

        if (prefs.quickSettingsEnabled) {
            item(key = "qs") {
                QuickSettingsGrid(
                    controller = controller,
                    theme = theme,
                    expandedTile = expandedTile,
                    onLongPressTile = { controller.longPress(it) }
                )
            }

        }

        if (prefs.showBrightnessSlider) {
            item(key = "brightness") {
                BrightnessRow(theme = theme)
            }
        }

        if (prefs.showVolumePanel) {
            item(key = "volume") {
                VolumeRow(theme = theme)
            }
        }

        item(key = "media") {
            MediaCard(theme = theme, notifications = repository.all())
        }

        // Progressive blur header: as content scrolls underneath, the pinned
        // bar's veil and hairline border ramp up with scroll depth.
        stickyHeader(key = "notif_header") {
            val layoutInfo = listState.layoutInfo
            val headerOffset = layoutInfo.visibleItemsInfo
                .firstOrNull { it.key == "notif_header" }?.offset ?: 0
            val ramp = (layoutInfo.viewportEndOffset * 0.45f).coerceAtLeast(1f)
            val target = (1f - (headerOffset.coerceAtLeast(0) / ramp)).coerceIn(0f, 1f)
            val veil by animateFloatAsState(target, tween(140), label = "headerVeil")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.panelSurface.copy(alpha = 0.16f + 0.80f * veil))
                    .drawBehind {
                        if (veil > 0.02f) {
                            val stroke = 1.dp.toPx()
                            drawLine(
                                color = colors.border.copy(alpha = 0.55f * veil),
                                start = Offset(0f, size.height - stroke),
                                end = Offset(size.width, size.height - stroke),
                                strokeWidth = stroke
                            )
                        }
                    }
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Notifications",
                    color = colors.cardTitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { notificationsExpanded = !notificationsExpanded }) {
                    Icon(
                        imageVector = if (notificationsExpanded) Icons.Filled.ExpandLess
                        else Icons.Filled.ExpandMore,
                        contentDescription = if (notificationsExpanded) "Collapse" else "Expand",
                        tint = colors.cardBody
                    )
                }
                if (groups.isNotEmpty()) {
                    HoldToConfirm(
                        onConfirmed = {
                            Haptics.tap(context)
                            groups.forEach { repository.dismissGroup(context, it) }
                        },
                        holdMillis = 750,
                        fill = Color(0xFFEF4444).copy(alpha = 0.9f),
                        background = Color.Transparent,
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            Icons.Filled.ClearAll,
                            contentDescription = "Hold to clear all notifications",
                            tint = colors.cardBody,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Dynamic Island morph: the compact pill and the full list are one
        // section that stretches between states instead of swapping layouts.
        item(key = "notif_section") {
            AnimatedContent(
                targetState = when {
                    !notificationsExpanded && groups.isNotEmpty() -> NotifSection.PILL
                    notificationsExpanded && visibleGroups.isEmpty() -> NotifSection.EMPTY
                    else -> NotifSection.LIST
                },
                transitionSpec = {
                    val toList = targetState == NotifSection.LIST
                    val enter = if (toList) {
                        fadeIn(tween(240, delayMillis = 70)) + expandVertically(tween(430))
                    } else {
                        fadeIn(tween(240)) + expandVertically(tween(360))
                    }
                    val exit = if (toList) {
                        fadeOut(tween(140)) + shrinkVertically(tween(300))
                    } else {
                        fadeOut(tween(160)) + shrinkVertically(tween(330))
                    }
                    enter togetherWith exit
                },
                label = "notifIsland"
            ) { section ->
                when (section) {
                    NotifSection.PILL ->
                        CollapsedSummary(groups = groups, onExpand = { notificationsExpanded = true })
                    NotifSection.EMPTY -> EmptyNotifications(theme = theme)
                    NotifSection.LIST -> Column {
                        visibleGroups.forEachIndexed { index, group ->
                            key(group.key) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .staggered(index)
                                ) {
                                    NotificationGroupCard(
                                        group = group,
                                        theme = theme,
                                        onDismiss = { repository.dismissGroup(context, it) },
                                        onDismissOne = { repository.dismiss(context, it) },
                                        onSwipeCollapse = onRequestClose
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "footer") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 96.dp, height = 4.dp)
                        .background(colors.cardBody.copy(alpha = 0.35f), RoundedCornerShape(50))
                )
            }
        }
    }

    // Interactive detent sheet for long-pressed tiles: 1:1 drag with
    // velocity-based snapping between half, full, and dismiss.
    if (expandedTile != null) {
        DetentSheet(
            onDismiss = { controller.collapseDetail() },
            containerColor = colors.cardSurface,
            grabberColor = colors.cardBody
        ) {
            TileDetailSheet(
                controller = controller,
                theme = theme,
                onClose = { controller.collapseDetail() }
            )
        }
    }
    } // end root Box
}

/** Island states for the notifications section. */
private enum class NotifSection { PILL, EMPTY, LIST }

@Composable
private fun CollapsedSummary(groups: List<NotificationGroup>, onExpand: () -> Unit) {
    val colors = shadeColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.cardSurface.copy(alpha = 0.7f), RoundedCornerShape(colors.cardCornerRadiusDp.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${groups.size} ${if (groups.size == 1) "app" else "apps"} with notifications",
            color = colors.cardTitle,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onExpand) {
            Icon(Icons.Filled.ExpandMore, contentDescription = "Expand notifications", tint = colors.cardBody)
        }
    }
}

@Composable
private fun EmptyNotifications(theme: PowerTheme) {
    val colors = theme.toShadeColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Filled.NotificationsOff,
            contentDescription = null,
            tint = colors.cardTime.copy(alpha = 0.7f),
            modifier = Modifier.size(38.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "No notifications",
            color = colors.cardBody,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            "You're all caught up.",
            color = colors.cardTime,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}
