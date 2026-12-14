package com.ademesma.powershade.core.util

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/**
 * Resolves human-readable labels and Compose bitmaps for notification source
 * packages. Lookups are cached because the panel rebinds on every notification
 * change and PackageManager calls are comparatively expensive.
 */
class AppInfo(private val context: Context) {

    private val labels = HashMap<String, String>()
    private val icons = HashMap<String, ImageBitmap?>()
    private val pm: PackageManager = context.packageManager

    fun label(packageName: String): String = labels.getOrPut(packageName) {
        runCatching {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrElse { packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() } }
    }

    fun icon(packageName: String): ImageBitmap? = icons.getOrPut(packageName) {
        runCatching {
            val info = pm.getApplicationInfo(packageName, 0)
            val drawable = pm.getApplicationIcon(info)
            drawable.toBitmap(width = 96, height = 96).asImageBitmap()
        }.getOrNull()
    }

    fun isSystemApp(packageName: String): Boolean = runCatching {
        val info = pm.getApplicationInfo(packageName, 0)
        (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    }.getOrDefault(false)

    fun installedAppsWithLauncher(): List<Pair<String, String>> =
        pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .let { apps ->
                apps.map { it.packageName to label(it.packageName) }
            }
            .sortedBy { it.second.lowercase() }

    fun clear() {
        labels.clear()
        icons.clear()
    }
}
