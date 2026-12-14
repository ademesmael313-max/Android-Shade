package com.ademesma.powershade.notifications

import android.app.PendingIntent
import android.graphics.drawable.Icon

/** A single notification action button (reply, mark as read, archive…). */
data class NotificationAction(
    val title: String,
    val icon: Icon?,
    val intent: PendingIntent?,
    val semanticAction: Int = 0,
    val isReply: Boolean = false,
    /** Extra key used by `Notification.Action` for inline reply text. */
    val remoteInputKey: String? = null
)

/**
 * Immutable snapshot of one [android.service.notification.StatusBarNotification].
 *
 * We copy everything the panel needs out of the live notification because the
 * `Notification` object is mutated/revoked by the system as the shade is open;
 * referencing it directly produces flicker and StaleDataException crashes.
 */
data class ShadeNotification(
    val key: String,
    val id: Int,
    val tag: String?,
    val packageName: String,
    val appName: String,
    val title: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    val infoText: String?,
    val time: Long,
    val postTime: Long,
    val isOngoing: Boolean,
    val isClearable: Boolean,
    val isGroupSummary: Boolean,
    val isGroupChild: Boolean,
    val groupKey: String?,
    val isSilent: Boolean,
    val category: String?,
    val channelId: String?,
    val priority: Int,
    val color: Long?,
    val progress: Int,
    val progressMax: Int,
    val actions: List<NotificationAction>,
    val largeIcon: Icon?,
    val smallIcon: Icon?,
    val hasMediaSession: Boolean,
    val isMissedCall: Boolean,
    val importance: Int,
    val contentIntent: PendingIntent? = null
) {
    /** Text the panel should display: big text wins when present. */
    val displayText: String?
        get() = bigText?.takeIf { it.isNotBlank() } ?: text

    val isProgress: Boolean
        get() = progressMax > 0 && progress in 0..progressMax

    val progressFraction: Float
        get() = if (progressMax <= 0) 0f else progress.toFloat() / progressMax

    val isHeadsUpWorthy: Boolean
        get() = priority >= android.app.Notification.PRIORITY_HIGH || importance >= 4

    /** Stable key used for grouping in the UI and for swipe-dismiss accounting. */
    val groupIdentity: String
        get() = groupKey ?: packageName

}

/** A group of notifications from one app (or one notification group key). */
data class NotificationGroup(
    val key: String,
    val packageName: String,
    val appName: String,
    val children: List<ShadeNotification>,
    val summary: ShadeNotification?
) {
    val latest: ShadeNotification
        get() = summary ?: children.maxByOrNull { it.postTime } ?: children.first()

    val count: Int
        get() = children.size

    val isCollapsedStack: Boolean
        get() = children.size > 1
}

enum class NotificationSort {
    TIME, APP, PRIORITY;

    companion object {
        fun from(value: String): NotificationSort = when (value) {
            "app" -> APP
            "priority" -> PRIORITY
            else -> TIME
        }
    }
}

/** Which notification "page" the panel is showing. */
enum class ShadeTab(val label: String) {
    NOTIFICATIONS("Notifications"),
    QUICK_SETTINGS("Quick settings"),
    MEDIA("Media")
}
