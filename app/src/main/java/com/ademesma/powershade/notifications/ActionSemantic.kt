package com.ademesma.powershade.notifications

import android.os.Build

/**
 * Normalises the semantic meaning of notification actions.
 *
 * Why: the panel wants to show "Reply"/"Mark read"/"Open" affordances with the
 * right icon, but every app labels its actions differently. Android exposes a
 * hint (`Notification.Action#semanticAction`, API 28+) and many apps use
 * conventional titles, so we check both and otherwise fall back to the index.
 */
object ActionSemantic {

    /** Mirrors of the platform constants so we can reference them on API 24. */
    const val REPLY = 1
    const val MARK_AS_READ = 2
    const val MARK_AS_UNREAD = 3

    fun of(action: android.app.Notification.Action, index: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val semantic = runCatching { action.semanticAction }.getOrDefault(0)
            if (semantic != 0) return semantic
        }
        val title = action.title?.toString()?.lowercase().orEmpty()
        return when {
            action.remoteInputs?.isNotEmpty() == true -> REPLY
            title.contains("reply") || title.contains("respond") -> REPLY
            title.contains("mark as read") || title == "read" -> MARK_AS_READ
            else -> index
        }
    }

    /** Material icon name to use for an action button. */
    fun iconName(semantic: Int, isReply: Boolean): String = when {
        isReply || semantic == REPLY -> "reply"
        semantic == MARK_AS_READ -> "mark_email_read"
        else -> "chevron_right"
    }
}
