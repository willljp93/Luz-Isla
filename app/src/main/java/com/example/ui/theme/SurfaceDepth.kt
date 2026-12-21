package com.example.ui.theme

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalAtmosphericBlurSupported = staticCompositionLocalOf { false }

@Composable
fun rememberAtmosphericBlurSupported(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            false
        } else {
            runCatching {
                val wm = context.getSystemService(WindowManager::class.java)
                wm?.isCrossWindowBlurEnabled ?: true
            }.getOrDefault(true)
        }
    }
}

fun Modifier.expressiveAtmosphericBlur(
    radius: Dp = 18.dp,
    enabled: Boolean = true
): Modifier = composed {
    val blurSupported = LocalAtmosphericBlurSupported.current
    if (enabled && blurSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.blur(radius = radius)
    } else {
        this
    }
}

fun expressiveSurfaceOverlayColor(
    base: Color,
    isDark: Boolean,
    blurSupported: Boolean,
    liteMode: Boolean = false
): Color {
    val alpha = when {
        liteMode -> 1f
        blurSupported && isDark -> 0.78f
        blurSupported && !isDark -> 0.82f
        isDark -> 0.94f
        else -> 0.96f
    }
    return base.copy(alpha = alpha)
}

@Composable
fun expressiveHairlineBorder(
    color: Color = MaterialTheme.colorScheme.outlineVariant,
    alpha: Float = 0.75f,
    width: Dp = 1.dp
): BorderStroke = BorderStroke(width, color.copy(alpha = alpha))
