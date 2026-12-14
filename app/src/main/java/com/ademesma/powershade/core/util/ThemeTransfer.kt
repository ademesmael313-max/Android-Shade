package com.ademesma.powershade.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.ademesma.powershade.theming.ThemeManager
import com.ademesma.powershade.theming.model.PowerTheme
import com.google.gson.GsonBuilder
import com.google.gson.JsonSyntaxException
import java.io.InputStreamReader
import java.io.OutputStreamWriter

/**
 * Import/export of themes as shareable `*.pshade` JSON files. The format is the
 * serialised [PowerTheme] plus a small header so we can reject foreign files.
 */
object ThemeTransfer {

    private const val HEADER = "POWERSHADE-THEME/1"
    private val gson = GsonBuilder().setPrettyPrinting().create()

    fun serialize(theme: PowerTheme): String = buildString {
        appendLine(HEADER)
        append(gson.toJson(theme))
    }

    fun deserialize(raw: String): PowerTheme? {
        val body = raw.substringAfter(HEADER, missingDelimiterValue = "").trim()
        if (body.isEmpty()) return null
        return try {
            val parsed = gson.fromJson(body, PowerTheme::class.java)
            parsed?.takeIf { it.id.isNotBlank() && it.name.isNotBlank() }
        } catch (e: JsonSyntaxException) {
            null
        }
    }

    /** Writes the active theme to a user-chosen document. Returns true on success. */
    fun exportTo(context: Context, uri: Uri, theme: PowerTheme): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            OutputStreamWriter(stream).use { it.write(serialize(theme)) }
        } != null
    }.getOrDefault(false)

    fun importFrom(context: Context, uri: Uri, themeManager: ThemeManager): PowerTheme? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val raw = InputStreamReader(stream).readText()
            deserialize(raw)?.let { theme ->
                themeManager.saveCustomTheme(theme.copy(id = "imported_${System.currentTimeMillis()}"))
                theme
            }
        }
    }.getOrNull()

    fun shareIntent(context: Context, theme: PowerTheme): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Power Shade theme: ${theme.name}")
            putExtra(Intent.EXTRA_TEXT, serialize(theme))
        }
        return Intent.createChooser(send, "Share theme").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
