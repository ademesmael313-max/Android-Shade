package com.ademesma.powershade.services

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.graphics.Region
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.core.util.ServiceBridge
import com.ademesma.powershade.panel.ShadeWindowManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The service that actually owns the overlay windows.
 *
 * Responsibilities
 *  - Create the custom status bar + panel windows on connect, tear them down on
 *    disconnect.
 *  - Watch for the user dragging down from the top edge: `onGesture`/`onMotionEvent`
 *    are only delivered when the service is configured with
 *    `canRequestTouchExplorationMode` + `flagRequestTouchExplorationMode`, and
 *    touch exploration turns TalkBack-style gestures on for *everything*, which is
 *    hostile to normal use. Instead we use the supported, non-invasive route: a
 *    thin `FLAG_NOT_TOUCHABLE` region is not an option either, so we rely on the
 *    overlay's own touch handling (the 28dp strip), and additionally re-broadcast
 *    the platform's "expand notifications" global action when requested.
 *  - React to the current shade state broadcast by the panel.
 */
class PowerShadeAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: ShadeWindowManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Prefs.init(applicationContext)
        val prefs = Prefs.get()

        serviceInfo = serviceInfo?.apply {
            // Keep the configuration in code as well as XML so OEMs that ignore
            // parts of the XML still get the flags we depend on.
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = flags or
                AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            notificationTimeout = 120
        }

        // The panel is only created when the user has actually enabled the shade.
        if (prefs.masterEnabled) {
            scope.launch { ensureWindows() }
            // Re-read the notification backlog in case our listener connected first.
            PowerShadeNotificationListener.connected
        }
        ServiceBridge.restartIfEnabled(this)
    }

    private fun ensureWindows(): ShadeWindowManager {
        windowManager?.let { return it }
        val manager = ShadeWindowManager(this)
        manager.createWindows()
        ShadeWindowManager.attach(manager)
        windowManager = manager
        return manager
    }

    /** Called by [ShadeForegroundService] when the master switch flips. */
    fun onShadeToggled(enabled: Boolean) {
        mainHandler.post {
            if (enabled) {
                ensureWindows()
            } else {
                windowManager?.removeWindows()
                windowManager = null
                ShadeWindowManager.detach()
            }
        }
    }

    fun expandShade() {
        mainHandler.post {
            ensureWindows().expand()
        }
    }

    fun collapseShade() {
        mainHandler.post {
            windowManager?.collapse()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Deliberately quiet: we do not read screen content. The override exists so
        // the system does not log a "service not handling events" warning.
        when (event?.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val prefs = Prefs.getOrNull() ?: return
                if (!prefs.masterEnabled) return
                val packageName = event.packageName?.toString() ?: return
                // Recreate the overlay if the system killed/reparented our windows
                // (happens after a configuration change on some ROMs).
                if (packageName == this.packageName && windowManager == null) {
                    ensureWindows()
                }
            }
            else -> Unit
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun teardown() {
        windowManager?.removeWindows()
        windowManager = null
        ShadeWindowManager.detach()
        scope.cancel()
        if (instance === this) instance = null
    }

    /** Performs a real screenshot via the accessibility API (API 30+). */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    fun takeScreenshot(callback: (android.graphics.Bitmap?) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            callback(null)
            return
        }
        runCatching {
            takeScreenshot(
                android.view.Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val bitmap = android.graphics.Bitmap.wrapHardwareBuffer(
                            screenshot.hardwareBuffer,
                            screenshot.colorSpace
                        )?.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                        screenshot.hardwareBuffer.close()
                        callback(bitmap)
                    }

                    override fun onFailure(errorCode: Int) {
                        callback(null)
                    }
                }
            )
        }.onFailure { callback(null) }
    }

    /** Converts a screen-space rect into the touch region the service accepts. */
    fun touchRegion(top: Int, bottom: Int): Region = Region(0, top, resources.displayMetrics.widthPixels, bottom)

    companion object {
        @Volatile
        var instance: PowerShadeAccessibilityService? = null
            private set

        fun expand(): Boolean {
            val service = instance ?: return false
            service.expandShade()
            return true
        }

        fun collapse(): Boolean {
            val service = instance ?: return false
            service.collapseShade()
            return true
        }

        /**
         * Creates or tears down the overlay from outside the service. When the
         * service is not connected nothing happens: the Android framework is the
         * only thing that can start it, so the UI links to Settings instead.
         */
        fun setEnabled(enabled: Boolean) {
            instance?.onShadeToggled(enabled)
        }
    }
}
