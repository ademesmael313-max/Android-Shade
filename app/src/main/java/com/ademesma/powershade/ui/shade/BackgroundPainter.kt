package com.ademesma.powershade.ui.shade

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.ui.theme.ShadeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Renders the panel background according to the theme's background type plus the
 * user's optional custom image.
 *
 * The image is copied into the app's private files directory when picked, so the
 * overlay can keep reading it after the URI permission grant expires (which is
 * what happens to `ACTION_OPEN_DOCUMENT` grants after a reboot on some ROMs).
 */
@Composable
fun PanelBackground(
    colors: ShadeColors,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val prefs = Prefs.getOrNull()
    val imagePath = prefs?.panelBackgroundPath
    val imageDim = (prefs?.backgroundImageDim ?: 35) / 100f

    val bitmap by produceState<Bitmap?>(initialValue = null, imagePath) {
        value = if (imagePath == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    BitmapFactory.decodeFile(imagePath)?.let { original ->
                        // Downscale: the panel never needs more than ~1080 px wide.
                        val scale = 1080f / original.width
                        if (scale < 1f) {
                            Bitmap.createScaledBitmap(
                                original,
                                1080,
                                (original.height * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        } else {
                            original
                        }
                    }
                }.getOrNull()
            }
        }
    }

    Box(modifier = modifier) {
        val brush = if (colors.panelGradientStart != colors.panelGradientEnd) {
            // 135° diagonal gradient, matching the theme angle default.
            Brush.linearGradient(
                colors = listOf(colors.panelGradientStart, colors.panelGradientEnd)
            )
        } else {
            Brush.linearGradient(listOf(colors.panelSurface, colors.panelSurface))
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(brush, alpha = colors.panelOpacity)
        )

        bitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = imageDim * 0.7f))
            )
        }

        content()
    }
}

/**
 * Copies a picked image into app-private storage and remembers the new path.
 * Copying (rather than keeping the content URI) means the overlay can still read
 * the file after the persistable URI grant is dropped.
 */
fun persistBackgroundImage(context: android.content.Context, prefs: Prefs, source: java.io.InputStream): String? =
    runCatching {
        val dir = File(context.filesDir, "backgrounds").apply { mkdirs() }
        // Drop any previous image so the folder never accumulates wallpapers.
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "panel_${System.currentTimeMillis()}.jpg")
        source.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        prefs.panelBackgroundPath = target.absolutePath
        target.absolutePath
    }.getOrNull()

fun clearBackgroundImage(prefs: Prefs) {
    prefs.panelBackgroundPath?.let { path ->
        runCatching { File(path).delete() }
    }
    prefs.panelBackgroundPath = null
}
