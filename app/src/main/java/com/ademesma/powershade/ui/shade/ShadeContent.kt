package com.ademesma.powershade.ui.shade

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.util.Prefs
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

    var notificationsExpanded by remember { mutableStateOf(true) }
    val visibleGroups = remember(groups) { groups }

    LaunchedEffect(Unit) { repository.markSeen() }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = colors.panelPaddingDp.dp,
            end = colors.panelPaddingDp.dp,
            top = 6.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(colors.cardSpacingDp.dp),
        modifier = Modifier.fillMaxWidth()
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

            if (expandedTile != null) {
                item(key = "qs_detail") {
                    AnimatedVisibility(
                        visible = expandedTile != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        TileDetailSheet(
                            controller = controller,
                            theme = theme,
                            onClose = { controller.collapseDetail() }
                        )
                    }
                }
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

        item(key = "notif_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
                    IconButton(onClick = {
                        groups.forEach { repository.dismissGroup(context, it) }
                    }) {
                        Icon(
                            Icons.Filled.ClearAll,
                            contentDescription = "Clear all notifications",
                            tint = colors.cardBody
                        )
                    }
                }
            }
        }

        if (!notificationsExpanded) {
            // Collapsed state: show a compact summary strip.
            if (groups.isNotEmpty()) {
                item(key = "notif_collapsed") {
                    CollapsedSummary(groups = groups, onExpand = { notificationsExpanded = true })
                }
            }
        } else if (visibleGroups.isEmpty()) {
            item(key = "empty") {
                EmptyNotifications(theme = theme)
            }
        } else {
            itemsIndexed(
                items = visibleGroups,
                key = { _, group -> group.key }
            ) { _, group ->
                NotificationGroupCard(
                    group = group,
                    theme = theme,
                    onDismiss = { repository.dismissGroup(context, it) },
                    onDismissOne = { repository.dismiss(context, it) },
                    onSwipeCollapse = onRequestClose
                )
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
}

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
