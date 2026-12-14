package com.ademesma.powershade.notifications

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.services.PowerShadeNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth for every notification the listener has seen.
 *
 * The repository is process-wide because the notification listener service and
 * the overlay run in the same process but are started independently (and either
 * can be created first).
 */
class NotificationRepository private constructor() {

    private val lock = Any()
    private val byKey = LinkedHashMap<String, ShadeNotification>()

    private val _notifications = MutableStateFlow<List<ShadeNotification>>(emptyList())
    val notifications: StateFlow<List<ShadeNotification>> = _notifications.asStateFlow()

    private val _groups = MutableStateFlow<List<NotificationGroup>>(emptyList())
    val groups: StateFlow<List<NotificationGroup>> = _groups.asStateFlow()

    private val _unseenCount = MutableStateFlow(0)
    val unseenCount: StateFlow<Int> = _unseenCount.asStateFlow()

    fun upsert(notification: ShadeNotification) {
        synchronized(lock) {
            byKey[notification.key] = notification
        }
        publish()
    }

    fun upsertAll(items: List<ShadeNotification>) {
        synchronized(lock) {
            items.forEach { byKey[it.key] = it }
            // A full re-read (onListenerConnected) must also drop stale entries.
            val liveKeys = items.map { it.key }.toSet()
            byKey.keys.retainAll(liveKeys)
        }
        publish()
    }

    fun remove(key: String) {
        val removed = synchronized(lock) { byKey.remove(key) }
        if (removed != null) publish()
    }

    fun removeGroup(key: String) {
        synchronized(lock) {
            byKey.values.removeAll { it.groupIdentity == key }
        }
        publish()
    }

    fun clearAll() {
        synchronized(lock) { byKey.clear() }
        publish()
    }

    fun markSeen() {
        _unseenCount.value = 0
    }

    fun get(key: String): ShadeNotification? = synchronized(lock) { byKey[key] }

    fun all(): List<ShadeNotification> = synchronized(lock) { byKey.values.toList() }

    /** Groups + filtering + sorting applied for display. */
    fun visibleGroups(): List<NotificationGroup> {
        val prefs = Prefs.getOrNull()
        val hideSilent = prefs?.hideSilent ?: false
        val showOngoing = prefs?.showOngoing ?: true
        val groupByApp = prefs?.groupByApp ?: true
        val sort = NotificationSort.from(prefs?.sortMode ?: "time")

        val items = all().filter { notif ->
            (!hideSilent || !notif.isSilent) && (showOngoing || !notif.isOngoing)
        }

        val grouped = items.groupBy { if (groupByApp) it.packageName else it.groupIdentity }
        val groups = grouped.map { (key, list) ->
            val sorted = list.sortedByDescending { it.postTime }
            val summary = sorted.firstOrNull { it.isGroupSummary }
            val children = sorted.filterNot { it.isGroupSummary }
            NotificationGroup(
                key = key,
                packageName = sorted.first().packageName,
                appName = sorted.first().appName,
                children = if (children.isEmpty()) sorted else children,
                summary = summary
            )
        }
        return when (sort) {
            NotificationSort.TIME -> groups.sortedByDescending { it.latest.postTime }
            NotificationSort.APP -> groups.sortedBy { it.appName.lowercase() }
            NotificationSort.PRIORITY -> groups.sortedByDescending {
                it.children.maxOfOrNull { child -> child.priority + child.importance } ?: 0
            }
        }
    }

    private fun publish() {
        val snapshot: List<ShadeNotification>
        synchronized(lock) {
            snapshot = byKey.values.sortedByDescending { it.postTime }
        }
        _notifications.value = snapshot
        _groups.value = visibleGroups()
        _unseenCount.value = snapshot.count { !it.isOngoing }
    }

    /**
     * Dismisses through the system so the panel and the OS stay in sync.
     *
     * `NotificationListenerService.cancelNotification` is the documented way for
     * a listener to dismiss; [NotificationManagerCompat] is tried as a fallback
     * for devices that do not route the call back through the listener.
     * The optimistic local removal keeps the UI immediate either way.
     */
    fun dismiss(context: Context, notification: ShadeNotification) {
        val listener = PowerShadeNotificationListener.instance
        val dismissed = listener != null && runCatching {
            listener.cancelNotification(notification.key)
            true
        }.getOrDefault(false)
        if (!dismissed) {
            runCatching {
                NotificationManagerCompat.from(context)
                    .cancel(notification.tag, notification.id)
            }
        }
        remove(notification.key)
    }

    fun dismissGroup(context: Context, group: NotificationGroup) {
        group.children.forEach { dismiss(context, it) }
        group.summary?.let { dismiss(context, it) }
    }

    companion object {
        private val instance = NotificationRepository()

        fun get(): NotificationRepository = instance
    }
}
