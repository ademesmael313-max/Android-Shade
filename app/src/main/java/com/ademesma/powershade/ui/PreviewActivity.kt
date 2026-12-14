package com.ademesma.powershade.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ademesma.powershade.theming.ThemeManager
import com.ademesma.powershade.ui.shade.ShadeContent
import com.ademesma.powershade.ui.shade.StatusBarContent
import com.ademesma.powershade.ui.theme.PowerShadeTheme
import com.ademesma.powershade.ui.theme.toShadeColors

/**
 * In-app preview of the current theme.
 *
 * This is how users (and reviewers) can see exactly what the shade looks like
 * without granting the overlay + accessibility permissions first, and it is the
 * fastest way to iterate on a custom theme: change a colour, close this, reopen.
 */
class PreviewActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val themeManager = remember { ThemeManager(context) }
            val theme by themeManager.current.collectAsState()

            PowerShadeTheme(theme = theme) {
                val colors = theme.toShadeColors()
                val progress = remember { Animatable(0f) }
                val panelOffset = remember { Animatable(60f) }

                LaunchedEffect(Unit) {
                    progress.animateTo(1f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow))
                    panelOffset.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0B0A10).copy(alpha = 0.6f + 0.3f * progress.value))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationY = panelOffset.value
                                alpha = progress.value
                            }
                            .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
                            .background(colors.panelSurface)
                    ) {
                        StatusBarContent(theme = theme, onExpandRequest = {})
                        Box(modifier = Modifier.weight(1f)) {
                            ShadeContent(theme = theme, onRequestClose = { finish() }, onExpand = {})
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(24.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.tileActive)
                            .clickable { finish() }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text(
                            "Close preview",
                            color = colors.tileIconActive,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = colors.cardTitle,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                            .clickable { finish() }
                    )
                }
            }
        }
    }

    companion object {
        fun launch(context: Context) {
            context.startActivity(
                Intent(context, PreviewActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
