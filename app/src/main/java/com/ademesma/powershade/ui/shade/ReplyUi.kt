package com.ademesma.powershade.ui.shade

import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.notifications.NotificationAction
import com.ademesma.powershade.theming.model.PowerTheme
import com.ademesma.powershade.ui.theme.toShadeColors

/**
 * Inline reply composer.
 *
 * Uses `android.app.RemoteInput.addResultsToIntent` + the action's
 * `PendingIntent`, which is exactly the contract apps like messaging clients
 * expect for direct reply. The panel then dismisses itself so the user lands back
 * where they were.
 */
@Composable
fun InlineReplyRow(
    action: NotificationAction,
    theme: PowerTheme,
    onSent: () -> Unit
) {
    val context = LocalContext.current
    val colors = theme.toShadeColors()
    var text by remember { mutableStateOf("") }

    fun send() {
        val key = action.remoteInputKey ?: return
        val intent = Intent()
        val results = android.os.Bundle().apply { putCharSequence(key, text) }
        RemoteInput.addResultsToIntent(
            arrayOf(RemoteInput.Builder(key).setLabel("Reply").build()),
            intent,
            results
        )
        runCatching { action.intent?.send(context, 0, intent) }
        text = ""
        onSent()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.tileInactive.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            "Reply with ${action.title}",
            color = colors.cardTime,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Write a reply…", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            IconButton(onClick = { send() }, enabled = text.isNotBlank()) {
                Icon(
                    Icons.Filled.Send,
                    contentDescription = "Send reply",
                    tint = if (text.isNotBlank()) colors.sliderActive else colors.cardTime
                )
            }
        }
    }
}

/** Compact banner shown when the platform refuses a system action. */
@Composable
fun RestrictionBanner(message: String, theme: PowerTheme, onDismiss: () -> Unit) {
    val colors = theme.toShadeColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.tileInactive.copy(alpha = 0.65f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Text(
            text = message,
            color = colors.cardBody,
            fontSize = 10.5.sp,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(20.dp)) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Dismiss",
                tint = colors.cardTime,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}
