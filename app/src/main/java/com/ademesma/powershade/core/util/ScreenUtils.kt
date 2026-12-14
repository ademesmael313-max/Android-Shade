package com.ademesma.powershade.core.util

import android.content.Context
import android.graphics.Point
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager
import kotlin.math.min

/** Display-size helpers for positioning the overlay windows and status bar. */
object ScreenUtils {

    fun screenSize(context: Context): Point {
        val wm = context.getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm?.maximumWindowMetrics?.bounds
            if (bounds != null) Point(bounds.width(), bounds.height()) else fallback(context)
        } else {
            @Suppress("DEPRECATION")
            val display = wm?.defaultDisplay ?: return fallback(context)
            @Suppress("DEPRECATION")
            Point().also { display.getRealSize(it) }
        }
    }

    private fun fallback(context: Context): Point {
        val metrics = DisplayMetrics()
        val wm = context.getSystemService(WindowManager::class.java)
        @Suppress("DEPRECATION")
        wm?.defaultDisplay?.getRealMetrics(metrics)
        return Point(metrics.widthPixels, metrics.heightPixels)
    }

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun dp(context: Context, value: Float): Float =
        value * context.resources.displayMetrics.density

    /** Preferred panel width: full-bleed on phones, a comfortable column on tablets. */
    fun panelWidth(context: Context): Int {
        val size = screenSize(context)
        val maxTabletWidth = dp(context, 560)
        return min(size.x, maxTabletWidth)
    }

    fun isTablet(context: Context): Boolean {
        val metrics = context.resources.displayMetrics
        val widthDp = metrics.widthPixels / metrics.density
        return widthDp >= 600
    }

    /** Width and height in dp, handy for laying out the panel across form factors. */
    fun dimensionsDp(context: Context): Pair<Float, Float> {
        val metrics = context.resources.displayMetrics
        return (metrics.widthPixels / metrics.density) to
            (metrics.heightPixels / metrics.density)
    }

    fun statusBarHeight(context: Context, configuredDp: Int): Int {
        val resourceId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        val system = if (resourceId > 0) context.resources.getDimensionPixelSize(resourceId) else 0
        return maxOf(system, dp(context, configuredDp))
    }

    /** Approximate usable height below the status bar. */
    fun contentHeight(context: Context, statusBarHeight: Int): Int =
        screenSize(context).y - statusBarHeight

    fun refreshRate(context: Context): Float {
        val wm = context.getSystemService(WindowManager::class.java) ?: return 60f
        @Suppress("DEPRECATION")
        return wm.defaultDisplay?.refreshRate ?: 60f
    }
}
