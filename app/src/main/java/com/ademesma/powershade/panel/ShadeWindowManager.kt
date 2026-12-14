package com.ademesma.powershade.panel

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.core.util.ScreenUtils
import com.ademesma.powershade.theming.ThemeManager
import com.ademesma.powershade.ui.shade.ShadeExpandTrigger
import com.ademesma.powershade.ui.shade.ShadeHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Owns the two overlay windows that make up Power Shade:
 *
 *  1. **Status bar** — a thin, non-focusable strip pinned to the top of the
 *     screen that draws the custom clock/battery/signal row, plus the expand
 *     handle the accessibility service drags.
 *  2. **Shade** — a full-screen, focusable-when-open panel that hosts the
 *     Compose UI.
 *
 * Both windows are `TYPE_ACCESSIBILITY_OVERLAY`, added from within an
 * AccessibilityService. That window type is the only one that can sit above the
 * status bar / lock screen without the user re-granting "draw over other apps"
 * for every reboot, and it does not require the special-use FGS to be running.
 *
 * Compose inside a window added by a Service needs a synthetic lifecycle owner;
 * [OverlayLifecycleOwner] provides it.
 */
@SuppressLint("StaticFieldLeak")
class ShadeWindowManager(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
) {

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val prefs = Prefs.get()
    private val themeManager = ThemeManager(context)
    private val trigger = ShadeExpandTrigger()

    private var statusBarHolder: FrameLayout? = null
    private var shadeHolder: FrameLayout? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null

    private var statusBarParams: WindowManager.LayoutParams? = null
    private var shadeParams: WindowManager.LayoutParams? = null

    private var created = false

    val isExpanded: Boolean get() = shadeHolder?.visibility == android.view.View.VISIBLE

    // ------------------------------------------------------------------ create
    fun createWindows() {
        if (created) return
        val owner = OverlayLifecycleOwner().also { lifecycleOwner = it }
        owner.onCreate()
        created = true

        if (prefs.statusBarEnabled) addStatusBar(owner)
        addShade(owner)
        scope.launch { themeManager.refresh() }
    }

    private fun addStatusBar(owner: OverlayLifecycleOwner) {
        val width = ScreenUtils.panelWidth(context)
        val height = ScreenUtils.statusBarHeight(context, prefs.statusBarHeightDp)
        val params = WindowManager.LayoutParams(
            width,
            height,
            accessibilityOverlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = 0
            title = "PowerShade:StatusBar"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            // Keep taps on our strip out of the app underneath.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
            }
        }
        statusBarParams = params

        val holder = FrameLayout(context).apply { isClickable = true }
        val view = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                ShadeHost(
                    mode = ShadeHost.Mode.STATUS_BAR,
                    onExpandRequest = { expand() },
                    onCollapseRequest = { collapse() }
                )
            }
        }
        holder.addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeViewModelStoreOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        holder.setViewTreeLifecycleOwner(owner)

        runCatching { windowManager.addView(holder, params) }
            .onSuccess { statusBarHolder = holder }
            .onFailure { android.util.Log.w("ShadeWindowManager", "status bar overlay refused", it) }
    }

    private fun addShade(owner: OverlayLifecycleOwner) {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            accessibilityOverlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "PowerShade:Panel"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
            }
        }
        shadeParams = params

        val holder = FrameLayout(context).apply {
            visibility = android.view.View.GONE
            isClickable = true
            isFocusable = true
        }
        val view = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                ShadeHost(
                    mode = ShadeHost.Mode.PANEL,
                    trigger = trigger,
                    onExpandRequest = { expand() },
                    onCollapseRequest = { collapse() },
                    onSettled = { expanded -> onPanelSettled(expanded) }
                )
            }
        }
        holder.addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeViewModelStoreOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        holder.setViewTreeLifecycleOwner(owner)

        runCatching { windowManager.addView(holder, params) }
            .onSuccess { shadeHolder = holder }
            .onFailure { android.util.Log.w("ShadeWindowManager", "panel overlay refused", it) }
    }

    // ------------------------------------------------------------------ expand
    fun expand() {
        val holder = shadeHolder ?: return
        val params = shadeParams ?: return
        if (holder.visibility == android.view.View.VISIBLE) return

        holder.visibility = android.view.View.VISIBLE
        collapseGeneration++
        // Focusable while open so the search field and reply boxes can accept input.
        params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        applyParams(holder, params)
        trigger.requestExpand()
        prefs.shadeOpenCount = prefs.shadeOpenCount + 1
        prefs.lastExpandedAt = System.currentTimeMillis()
    }

    fun collapse() {
        val holder = shadeHolder ?: return
        val params = shadeParams ?: return
        if (holder.visibility != android.view.View.VISIBLE) return

        trigger.requestCollapse()
        // Hand focus straight back to the app underneath.
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        applyParams(holder, params)

        // Only hide if the user has not re-opened the panel in the meantime.
        val generation = ++collapseGeneration
        holder.postDelayed({
            if (generation == collapseGeneration &&
                holder.visibility == android.view.View.VISIBLE &&
                (params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0
            ) {
                holder.visibility = android.view.View.GONE
            }
        }, COLLAPSE_HIDE_DELAY_MS)
    }

    /** Guards against a pending "hide" runnable closing a panel the user reopened. */
    @Volatile
    private var collapseGeneration = 0

    /** Called by the Compose panel once the collapse animation has finished. */
    fun onPanelSettled(expanded: Boolean) {
        if (expanded) return
        val holder = shadeHolder ?: return
        val params = shadeParams ?: return
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        applyParams(holder, params)
        holder.visibility = android.view.View.GONE
    }

    fun toggle() {
        if (isExpanded) collapse() else expand()
    }

    private fun applyParams(view: android.view.View, params: WindowManager.LayoutParams) {
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    // ------------------------------------------------------------------- theme
    fun refreshTheme() {
        scope.launch { themeManager.refresh() }
    }

    /** Called when the status bar preference changes. */
    fun refreshStatusBarVisibility(enabled: Boolean) {
        val owner = lifecycleOwner ?: return
        if (enabled) {
            if (statusBarHolder == null) addStatusBar(owner)
        } else {
            statusBarHolder?.let { runCatching { windowManager.removeView(it) } }
            statusBarHolder = null
        }
    }

    fun updateStatusBarHeight() {
        val holder = statusBarHolder ?: return
        val params = statusBarParams ?: return
        params.height = ScreenUtils.statusBarHeight(context, prefs.statusBarHeightDp)
        applyParams(holder, params)
    }

    // ------------------------------------------------------------------ teardown
    fun removeWindows() {
        statusBarHolder?.let { runCatching { windowManager.removeView(it) } }
        shadeHolder?.let { runCatching { windowManager.removeView(it) } }
        statusBarHolder = null
        shadeHolder = null
        statusBarParams = null
        shadeParams = null
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        themeManager.dispose()
        trigger.cancel()
        scope.cancel()
        created = false
    }

    private fun accessibilityOverlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
        }

    /**
     * Minimal [LifecycleOwner]/[ViewModelStoreOwner]/[SavedStateRegistryOwner] for
     * hosting Compose in a Service-owned window.
     */
    private class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val controller = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore: ViewModelStore get() = store
        override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry

        fun onCreate() {
            controller.performRestore(null)
            registry.currentState = Lifecycle.State.CREATED
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun onDestroy() {
            registry.currentState = Lifecycle.State.DESTROYED
            store.clear()
        }
    }

    companion object {
        private const val COLLAPSE_HIDE_DELAY_MS = 260L

        @Volatile
        private var active: ShadeWindowManager? = null

        fun attach(manager: ShadeWindowManager) {
            active = manager
        }

        fun detach() {
            active = null
        }

        fun current(): ShadeWindowManager? = active

        fun expandIfPresent(): Boolean {
            val manager = active ?: return false
            manager.expand()
            return true
        }

        fun collapseIfPresent(): Boolean {
            val manager = active ?: return false
            manager.collapse()
            return true
        }
    }
}
