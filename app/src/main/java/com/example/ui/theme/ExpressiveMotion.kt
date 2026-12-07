package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

/**
 * Global motion toggle combining user app preferences (`enableElectricAnimations`, `!liteMode`)
 * and OS accessibility setting (`ANIMATOR_DURATION_SCALE`).
 */
val LocalExpressiveMotionEnabled = staticCompositionLocalOf { true }
val LocalElectricAnimationsEnabled = staticCompositionLocalOf { true }
val LocalLiteMode = staticCompositionLocalOf { false }

@Composable
fun rememberSystemAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        }.getOrDefault(true)
    }
}

object LuzIslaMotion {
    fun <T> spatialSpring(
        enabled: Boolean,
        dampingRatio: Float = 0.76f,
        stiffness: Float = 420f,
        visibilityThreshold: T? = null
    ): FiniteAnimationSpec<T> = if (enabled) {
        spring(
            dampingRatio = dampingRatio,
            stiffness = stiffness,
            visibilityThreshold = visibilityThreshold
        )
    } else {
        snap()
    }

    fun <T> snappySpring(
        enabled: Boolean,
        visibilityThreshold: T? = null
    ): FiniteAnimationSpec<T> = if (enabled) {
        spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMedium,
            visibilityThreshold = visibilityThreshold
        )
    } else {
        snap()
    }

    fun <T> bouncySpring(
        enabled: Boolean,
        visibilityThreshold: T? = null
    ): FiniteAnimationSpec<T> = if (enabled) {
        spring(
            dampingRatio = 0.68f,
            stiffness = 380f,
            visibilityThreshold = visibilityThreshold
        )
    } else {
        snap()
    }

    fun <T> effectTween(
        enabled: Boolean,
        durationMillis: Int = 240
    ): FiniteAnimationSpec<T> = if (enabled) {
        tween(durationMillis = durationMillis)
    } else {
        snap()
    }
}

fun Modifier.expressivePressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.968f,
    enabled: Boolean = true
): Modifier = composed {
    val motionEnabled = LocalExpressiveMotionEnabled.current && enabled
    if (!motionEnabled) {
        return@composed this
    }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = LuzIslaMotion.snappySpring(true),
        label = "expressive_press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
