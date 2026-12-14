package com.ademesma.powershade.core.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Date / time / size formatting shared by the status bar, panel and settings UI. */
object Formatters {

    fun clock(now: Long, use24h: Boolean, showSeconds: Boolean): String {
        val pattern = when {
            use24h && showSeconds -> "HH:mm:ss"
            use24h -> "HH:mm"
            showSeconds -> "h:mm:ss"
            else -> "h:mm"
        }
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now))
    }

    fun amPm(now: Long): String =
        SimpleDateFormat("a", Locale.getDefault()).format(Date(now))

    fun date(now: Long, pattern: String): String =
        runCatching { SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now)) }
            .getOrDefault(SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(now)))

    fun longDate(now: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(now))

    /** "now", "5m", "2h", "Yesterday", "12 Mar" */
    fun relative(timestamp: Long, now: Long = System.currentTimeMillis()): String {
        val delta = (now - timestamp).coerceAtLeast(0)
        val minutes = delta / 60_000
        val hours = delta / 3_600_000
        val days = delta / 86_400_000
        return when {
            minutes < 1 -> "now"
            minutes < 60 -> "${minutes}m"
            hours < 24 -> "${hours}h"
            days == 1L -> "Yesterday"
            days < 7 -> "${days}d"
            else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(timestamp))
        }
    }

    fun greeting(now: Long = System.currentTimeMillis()): String {
        val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return when {
            hour < 5 -> "Good night"
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            hour < 21 -> "Good evening"
            else -> "Good night"
        }
    }

    fun bytesPerSecond(bytes: Long): String = when {
        bytes < 1_000 -> "$bytes B/s"
        bytes < 1_000_000 -> "${bytes / 1_000} KB/s"
        else -> String.format(Locale.US, "%.1f MB/s", bytes / 1_000_000f)
    }

    fun time12h(now: Long): String =
        SimpleDateFormat("h:mm", Locale.getDefault()).format(Date(now))
}
