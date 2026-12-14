package com.ademesma.powershade.panel

import android.view.WindowManager
import java.lang.reflect.Method

/**
 * The system's real status bar lives in its own process. Historically third-party
 * shade replacements collapse it by temporarily changing the window-manager
 * "overscan"/status-bar insets service. Those entry points are hidden APIs, so we
 * reach them reflectively and *silently do nothing* when the device refuses
 * (Android 11+ enforces the hidden-API blocklist for most of them).
 *
 * Result on modern devices: the custom status bar is drawn over the real one
 * (which is transparent on the lock screen / full-bleed apps) so it visually
 * replaces it, without requiring a system-level install.
 */
object OverscanController {

    private var applied = false

    /** @return true when the real status bar could actually be hidden. */
    fun hideSystemStatusBar(windowManager: WindowManager): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            // Blocked by the hidden-API policy; report failure so callers fall back.
            return false
        }
        return runCatching {
            val service = Class.forName("android.view.IWindowManager")
            val stub = Class.forName("android.view.WindowManagerGlobal")
                .getMethod("getWindowManagerService")
                .invoke(null) ?: return false
            val setOverscan: Method = service.getMethod(
                "setOverscan", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType, Int::class.javaPrimitiveType
            )
            setOverscan.isAccessible = true
            @Suppress("DEPRECATION")
            val height = windowManager.defaultDisplay.height
            setOverscan.invoke(stub, 0, height, 0, 0)
            applied = true
            true
        }.getOrDefault(false)
    }

    fun restore(windowManager: WindowManager) {
        if (!applied) return
        applied = false
        runCatching {
            val service = Class.forName("android.view.IWindowManager")
            val stub = Class.forName("android.view.WindowManagerGlobal")
                .getMethod("getWindowManagerService")
                .invoke(null) ?: return
            val setOverscan = service.getMethod(
                "setOverscan", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType, Int::class.javaPrimitiveType
            )
            setOverscan.isAccessible = true
            setOverscan.invoke(stub, 0, 0, 0, 0)
        }
    }
}
