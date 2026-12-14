package com.ademesma.powershade.notifications

import android.app.Notification
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.ademesma.powershade.core.util.AppInfo

/**
 * Converts live [StatusBarNotification]s into the panel's immutable
 * [ShadeNotification] snapshots.
 *
 * Everything here is defensive: notification extras are user/app controlled and
 * regularly contain nulls, wrong types or malformed spans, so every read is
 * guarded. A single bad notification must never take down the listener.
 */
class NotificationMapper(private val context: Context) {

    private val appInfo = AppInfo(context)

    fun map(sbn: StatusBarNotification): ShadeNotification? {
        if (!sbn.isClearable && sbn.notification == null) return null
        val notification = sbn.notification ?: return null
        val extras = notification.extras

        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0 ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && sbn.isGroup && sbn.notification.flags
                .and(Notification.FLAG_GROUP_SUMMARY) != 0)

        val actions = notification.actions?.mapIndexed { index, action ->
            val replyKey = runCatching {
                action.remoteInputs?.firstOrNull()?.resultKey
            }.getOrNull()
            NotificationAction(
                title = action.title?.toString().orEmpty().ifBlank { "Action" },
                icon = action.icon,
                intent = action.actionIntent,
                semanticAction = ActionSemantic.of(action, index),
                isReply = replyKey != null,
                remoteInputKey = replyKey
            )
        } ?: emptyList()

        val priority = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            notification.priority
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }

        val time = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            notification.`when`.takeIf { it > 0 } ?: sbn.postTime
        } else {
            sbn.postTime
        }

        val isSilent = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 ||
                    notification.groupAlertBehaviors and Notification.GROUP_ALERT_SUMMARY != 0 ||
                    isNotifSilentChannel(notification)
            } else {
                (notification.defaults and Notification.DEFAULT_ALL) == 0 &&
                    notification.sound == null && notification.vibrate == null
            }
        }.getOrDefault(false)

        return ShadeNotification(
            key = sbn.key,
            id = sbn.id,
            tag = sbn.tag,
            packageName = sbn.packageName,
            appName = appInfo.label(sbn.packageName),
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { it.isNotBlank() },
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() },
            bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.takeIf { it.isNotBlank() },
            subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.takeIf { it.isNotBlank() },
            infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.takeIf { it.isNotBlank() },
            time = time,
            postTime = sbn.postTime,
            isOngoing = sbn.isOngoing,
            isClearable = sbn.isClearable,
            isGroupSummary = isGroupSummary,
            isGroupChild = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && sbn.groupKey != null && !isGroupSummary,
            groupKey = sbn.groupKey,
            isSilent = isSilent,
            category = notification.category,
            channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) notification.channelId else null,
            priority = priority,
            color = notification.color.takeIf { it != Notification.COLOR_DEFAULT }?.toLong()?.and(0xFFFFFFFFL),
            progress = extras.getInt(Notification.EXTRA_PROGRESS, -1),
            progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0),
            actions = actions,
            largeIcon = runCatching { notification.getLargeIcon() }.getOrNull(),
            smallIcon = runCatching { notification.smallIcon }.getOrNull(),
            hasMediaSession = false,
            isMissedCall = notification.category == Notification.CATEGORY_MISSED_CALL ||
                notification.category == Notification.CATEGORY_CALL,
            importance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                notification.priority
            } else {
                0
            },
            contentIntent = runCatching { notification.contentIntent }.getOrNull()
        )
    }

    private fun isNotifSilentChannel(notification: Notification): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = context.getSystemService(android.app.NotificationManager::class.java) ?: return false
        val channel = notification.channelId?.let { manager.getNotificationChannel(it) } ?: return false
        return channel.importance <= android.app.NotificationManager.IMPORTANCE_LOW
    }

    fun appLabel(packageName: String): String = appInfo.label(packageName)

    fun iconFor(icon: Icon?): android.graphics.drawable.Drawable? = runCatching {
        icon?.loadDrawable(context)
    }.getOrNull()

    fun appIcon(packageName: String): android.graphics.drawable.Drawable? = runCatching {
        context.packageManager.getApplicationIcon(packageName)
    }.getOrNull()
}
