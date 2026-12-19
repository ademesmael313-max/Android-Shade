package com.ademesma.powershade.ui.shade

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.core.util.AppInfo
import com.ademesma.powershade.core.util.Formatters
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.notifications.NotificationGroup
import com.ademesma.powershade.notifications.ShadeNotification
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.ui.theme.toShadeColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * One app's worth of notifications.
 *
 * Gestures mirror the system shade:
 *  - swipe left  → dismiss the group (all notifications)
 *  - swipe right → reveal actions without opening the app
 *  - tap         → send the notification's content intent
 *  - expand chip → show every notification in the group
 */
@Composable
fun NotificationGroupCard(
    group: NotificationGroup,
    theme: PowerTheme,
    onDismiss: (NotificationGroup) -> Unit,
    onDismissOne: (ShadeNotification) -> Unit,
    onSwipeCollapse: () -> Unit
) {
    val colors = theme.toShadeColors()
    val context = LocalContext.current
    val prefs = remember { Prefs.get() }
    val appInfo = remember { AppInfo(context) }
    val icon = remember(group.packageName) { appInfo.icon(group.packageName) }

    var expanded by remember(group.key) { mutableStateOf(false) }
    var replyAction by remember(group.key) { mutableStateOf<com.ademesma.powershade.notifications.NotificationAction?>(null) }
    var offsetX by remember(group.key) { mutableFloatStateOf(0f) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(group.key) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    // Animates the card out of the list before the repository removes it, which
    // avoids the row disappearing instantly under the user's finger.
    val removalOffset = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // Velocity tilt: the card leans with drag speed and springs upright again.
    var tilt by remember(group.key) { mutableFloatStateOf(0f) }
    var settleJob by remember(group.key) { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun settleUpright() {
        settleJob?.cancel()
        val startTilt = tilt
        settleJob = scope.launch {
            animate(
                startTilt, 0f,
                animationSpec = spring(
                    dampingRatio = 0.55f,
                    stiffness = Spring.StiffnessMedium
                )
            ) { value, _ -> tilt = value }
        }
    }

    fun settleOffset() {
        settleJob?.cancel()
        val start = offsetX
        settleJob = scope.launch {
            animate(
                start, 0f,
                animationSpec = spring(
                    dampingRatio = 0.65f,
                    stiffness = Spring.StiffnessMedium
                )
            ) { value, _ -> offsetX = value }
        }
    }
    var actionsRevealed by remember(group.key) { mutableStateOf(false) }


    val shape = RoundedCornerShape(colors.cardCornerRadiusDp.dp)
    val shown = if (expanded) group.children else group.children.take(1)
    val extra = group.children.size - shown.size

    Box(modifier = Modifier.fillMaxWidth()) {
        // Background affordances behind the card while it is being dragged.
        if (abs(offsetX) > 8f) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(shape)
                    .background(
                        if (offsetX < 0) Color(0xFFEF4444).copy(alpha = 0.22f)
                        else colors.tileActive.copy(alpha = 0.25f)
                    )
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (offsetX < 0) Arrangement.End else Arrangement.Start
            ) {
                Icon(
                    imageVector = if (offsetX < 0) Icons.Filled.Close else Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = if (offsetX < 0) Color(0xFFEF4444) else colors.cardTitle,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (offsetX < 0) "Dismiss" else "Actions",
                    color = if (offsetX < 0) Color(0xFFEF4444) else colors.cardTitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = offsetX + removalOffset.value
                    rotationZ = tilt
                    alpha = (1f - (abs(removalOffset.value) / 600f)).coerceIn(0f, 1f)
                }
                .pointerInput(group.key) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            settleUpright()
                            when {
                                offsetX < -size.width * 0.32f -> {
                                    val target = -size.width.toFloat()
                                    offsetX = 0f
                                    scope.launch {
                                        removalOffset.animateTo(
                                            target,
                                            androidx.compose.animation.core.tween(180)
                                        )
                                        onDismiss(group)
                                    }
                                }
                                offsetX > size.width * 0.22f -> {
                                    actionsRevealed = true
                                    settleOffset()
                                }
                                else -> settleOffset()
                            }
                        },
                        onDragCancel = {
                            settleUpright()
                            settleOffset()
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        settleJob?.cancel()
                        offsetX = (offsetX + dragAmount)
                        // Lean from displacement, plus a kick proportional to
                        // how fast the finger is moving.
                        val base = (offsetX / size.width) * 9f
                        val kick = (dragAmount * 0.155f).coerceIn(-4f, 4f)
                        tilt = (base + kick).coerceIn(-12f, 12f)
                    }
                }
                .clip(shape)
                .background(colors.cardSurface.copy(alpha = if (colors.isDark) 0.92f else 0.98f))
                .padding(horizontal = colors.cardPaddingDp.dp, vertical = (colors.cardPaddingDp - 3).dp)
        ) {
            shown.forEachIndexed { index, notification ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp)
                            .height(1.dp)
                            .background(colors.divider)
                    )
                }
                NotificationRow(
                    notification = notification,
                    theme = theme,
                    icon = icon,
                    showTimestamp = prefs.showTimestamps,
                    maxLines = colors.bodyLines,
                    now = now,
                    onOpen = {
                        notification.contentIntent?.let { intent ->
                            runCatching { intent.send() }
                        }
                    }
                )
            }

            AnimatedVisibility(
                visible = actionsRevealed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                NotificationActions(
                    notification = group.latest,
                    theme = theme,
                    onAction = { action ->
                        if (action.isReply) replyAction = action
                        else {
                            runCatching { action.intent?.send() }
                            onDismiss(group)
                        }
                    },
                    onDismiss = { onDismiss(group) }
                )
            }

            replyAction?.let { action ->
                InlineReplyRow(
                    action = action,
                    theme = theme,
                    onSent = {
                        replyAction = null
                        onDismiss(group)
                    }
                )
            }

            if (extra > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.tileInactive.copy(alpha = 0.55f))
                        .clickable { expanded = !expanded }
                        .padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = colors.cardBody,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (expanded) "Collapse" else "$extra more from ${group.appName}",
                        color = colors.cardBody,
                        fontSize = 10.sp
                    )
                }
            }

            if (!expanded && group.isCollapsedStack && extra == 0) {
                Text(
                    text = "${group.appName} · ${group.count} notifications",
                    color = colors.cardTime,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationRow(
    notification: ShadeNotification,
    theme: PowerTheme,
    icon: androidx.compose.ui.graphics.ImageBitmap?,
    showTimestamp: Boolean,
    maxLines: Int,
    now: Long,
    onOpen: () -> Unit
) {
    val colors = theme.toShadeColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(colors.tileInactive),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) {
                androidx.compose.foundation.Image(
                    bitmap = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(20.dp).clip(CircleShape)
                )
            } else {
                Text(
                    text = notification.appName.take(1).uppercase(),
                    color = colors.cardTitle,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.width(9.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = notification.appName,
                    color = colors.cardTime,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showTimestamp) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = Formatters.relative(notification.postTime, now),
                        color = colors.cardTime.copy(alpha = 0.85f),
                        fontSize = 9.5.sp
                    )
                }
                if (notification.isOngoing) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "ongoing",
                        color = colors.cardTime.copy(alpha = 0.8f),
                        fontSize = 9.sp
                    )
                }
            }
            if (!notification.title.isNullOrBlank()) {
                Text(
                    text = notification.title,
                    color = colors.cardTitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            notification.displayText?.let { body ->
                Text(
                    text = body,
                    color = colors.cardBody,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (notification.isProgress) {
                Spacer(Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { notification.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50)),
                    color = colors.sliderActive,
                    trackColor = colors.sliderTrack.copy(alpha = 0.4f)
                )
            }
        }
    }
}

@Composable
private fun NotificationActions(
    notification: ShadeNotification,
    theme: PowerTheme,
    onAction: (com.ademesma.powershade.notifications.NotificationAction) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = theme.toShadeColors()
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        notification.actions.take(3).forEach { action ->
            ActionChip(
                label = action.title,
                icon = actionIcon(action.isReply),
                theme = theme,
                onClick = { onAction(action) }
            )
        }
        ActionChip(
            label = "Dismiss",
            icon = Icons.Filled.Close,
            theme = theme,
            onClick = onDismiss
        )
    }
}

@Composable
private fun ActionChip(
    label: String,
    icon: ImageVector,
    theme: PowerTheme,
    onClick: () -> Unit
) {
    val colors = theme.toShadeColors()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.tileInactive.copy(alpha = 0.7f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.cardTitle,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = colors.cardTitle,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun actionIcon(isReply: Boolean): ImageVector =
    if (isReply) Icons.Filled.Reply else Icons.Filled.ChevronRight
