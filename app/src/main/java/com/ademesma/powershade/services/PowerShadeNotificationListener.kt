package com.ademesma.powershade.services

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.ademesma.powershade.notifications.NotificationMapper
import com.ademesma.powershade.notifications.NotificationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Captures every notification the system posts and mirrors it into
 * [NotificationRepository] for the custom panel.
 *
 * The listener is intentionally *read-only*: it never modifies or blocks
 * notifications, never sends `snoozeNotification`, and never touches the
 * sensitive extras (`EXTRA_PEOPLE`, `EXTRA_TEMPLATE`) that are not needed to
 * draw a card.
 */
class PowerShadeNotificationListener : NotificationListenerService() {

    private lateinit var mapper: NotificationMapper
    private val repository = NotificationRepository.get()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        mapper = NotificationMapper(applicationContext)
        instance = this
    }

    override fun onDestroy() {
        connected = false
        if (instance === this) instance = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
        // Repopulate from whatever the system already has (e.g. after a reboot).
        scope.launch {
            val current = runCatching { activeNotifications }.getOrNull() ?: return@launch
            val mapped = current.mapNotNull { runCatching { mapper.map(it) }.getOrNull() }
            repository.upsertAll(mapped)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        connected = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        val notification = sbn ?: return
        if (notification.packageName == packageName) return
        val mapped = runCatching { mapper.map(notification) }.getOrNull() ?: return
        scope.launch { repository.upsert(mapped) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        onNotificationPosted(sbn, null)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        scope.launch { repository.remove(notification.key) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        onNotificationRemoved(sbn)
    }

    companion object {
        @Volatile
        var connected: Boolean = false
            private set

        /** Needed so the panel can dismiss notifications through the listener API. */
        @Volatile
        var instance: PowerShadeNotificationListener? = null
            private set
    }
}
