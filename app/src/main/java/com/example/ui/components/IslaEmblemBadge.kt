package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ScheduledState
import com.example.ui.theme.LocalElectricAnimationsEnabled
import com.example.ui.theme.LocalElectricStatusColors
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LocalLiteMode
import com.example.ui.theme.LuzIslaExpressiveShapes
import com.example.ui.theme.rememberMorphPolygonShape

@Composable
fun IslaEmblemBadge(
    state: ScheduledState?,
    enableAnimation: Boolean = true,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalElectricStatusColors.current
    val liteMode = LocalLiteMode.current
    val motionEnabled = LocalExpressiveMotionEnabled.current &&
        LocalElectricAnimationsEnabled.current &&
        enableAnimation
    val (drawableRes, ringColor, desc) = when (state) {
        ScheduledState.SERVICE_SCHEDULED -> Triple(
            R.drawable.luz_isla_service,
            statusColors.service,
            "Mi vivienda con servicio programado"
        )
        ScheduledState.OUTAGE_SCHEDULED -> Triple(
            R.drawable.luz_isla_outage,
            statusColors.outage,
            "Mi vivienda sin servicio programado"
        )
        ScheduledState.UNKNOWN, null -> Triple(
            R.drawable.luz_isla_base,
            Color(0xFF60A5FA),
            "Emblema Luz Isla"
        )
    }

    val isServiceActive = state == ScheduledState.SERVICE_SCHEDULED
    val haloShape = if (isServiceActive && !liteMode) {
        rememberMorphPolygonShape(
            morph = LuzIslaExpressiveShapes.EmblemMorph,
            active = motionEnabled,
            motionEnabled = motionEnabled
        )
    } else {
        CircleShape
    }

    val pulseScale: Float
    val haloRotation: Float
    if (motionEnabled && isServiceActive) {
        val transition = rememberInfiniteTransition(label = "isla_emblem_pulse")
        val pulse by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_scale"
        )
        val spin by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "halo_rotation"
        )
        pulseScale = pulse
        haloRotation = spin
    } else {
        pulseScale = 1f
        haloRotation = 0f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        if (isServiceActive && !liteMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = haloRotation
                        scaleX = pulseScale * 1.04f
                        scaleY = pulseScale * 1.04f
                    }
                    .clip(haloShape)
                    .background(ringColor.copy(alpha = 0.24f))
            )
        }
        Surface(
            shape = CircleShape,
            color = Color(0xFF0E283D),
            border = BorderStroke(1.8.dp, ringColor.copy(alpha = 0.85f)),
            shadowElevation = if (liteMode) 0.dp else 3.dp,
            modifier = Modifier
                .size(if (isServiceActive && !liteMode) size * 0.92f else size)
                .then(
                    if (motionEnabled && isServiceActive) {
                        Modifier.graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color(0xFF0E283D))
                    .padding(1.5.dp)
            ) {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = desc,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
        }
    }
}
