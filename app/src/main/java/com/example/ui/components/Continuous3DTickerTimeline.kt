package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduledState
import com.example.domain.model.TimelineSegment
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LocalLiteMode
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

private const val MILLIS_PER_HOUR = 3_600_000L
private const val HALF_RING_HOURS = 18.0 // Front hemisphere covers -18h .. +18h (36h visible)

@Composable
fun Continuous3DTickerTimeline(
    circuitCode: String,
    snapshot: ScheduleSnapshot,
    nowMillis: Long,
    use24h: Boolean,
    zoneId: ZoneId,
    modifier: Modifier = Modifier,
    initialFocusMillis: Long = nowMillis,
    targetDate: LocalDate? = null,
    snapToNowTrigger: Int = 0,
    onFocusedDateChanged: ((LocalDate) -> Unit)? = null,
    onSegmentFocused: ((TimelineSegment) -> Unit)? = null,
    minMillis: Long? = null
) {
    val scope = rememberCoroutineScope()
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val liteMode = LocalLiteMode.current
    val currentMotionEnabled by androidx.compose.runtime.rememberUpdatedState(motionEnabled)
    val currentOnFocusedDateChanged by androidx.compose.runtime.rememberUpdatedState(onFocusedDateChanged)
    val currentTargetDate by androidx.compose.runtime.rememberUpdatedState(targetDate)

    var anchorMillis by remember(circuitCode) { mutableLongStateOf(nowMillis) }
    val clampedInitialMillis = minMillis?.let { maxOf(initialFocusMillis, it) } ?: initialFocusMillis
    val offsetHoursAnim = remember(circuitCode) {
        Animatable(((clampedInitialMillis - anchorMillis).toDouble() / MILLIS_PER_HOUR).toFloat())
    }
    val minOffsetHours = minMillis?.let { ((it - anchorMillis).toDouble() / MILLIS_PER_HOUR).toFloat() }

    LaunchedEffect(minOffsetHours, circuitCode) {
        offsetHoursAnim.updateBounds(lowerBound = minOffsetHours)
        if (minOffsetHours != null && offsetHoursAnim.value < minOffsetHours) {
            offsetHoursAnim.snapTo(minOffsetHours)
        }
    }

    val centerMillis by remember(anchorMillis) {
        derivedStateOf {
            val raw = anchorMillis + (offsetHoursAnim.value.toDouble() * MILLIS_PER_HOUR).roundToLong()
            (raw / 60_000L) * 60_000L
        }
    }

    val centerZdt = remember(centerMillis, zoneId) {
        Instant.ofEpochMilli(centerMillis).atZone(zoneId)
    }
    val todayDate = remember(nowMillis, zoneId) {
        Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    }
    val minDateBound = remember(minMillis, zoneId) {
        minMillis?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
    }
    val centerDate = centerZdt.toLocalDate()
    var lastReportedDate by remember(circuitCode) { mutableStateOf(centerDate) }
    var isProgrammaticTransition by remember(circuitCode) { mutableStateOf(false) }
    var internalNowTrigger by remember(circuitCode) { androidx.compose.runtime.mutableIntStateOf(0) }
    var lastHandledSnapTrigger by remember(circuitCode) { androidx.compose.runtime.mutableIntStateOf(snapToNowTrigger) }
    var lastHandledInternalNowTrigger by remember(circuitCode) { androidx.compose.runtime.mutableIntStateOf(0) }

    LaunchedEffect(centerDate, minDateBound) {
        val reportedDate = if (minDateBound != null && centerDate.isBefore(minDateBound)) {
            minDateBound
        } else {
            centerDate
        }
        if (!isProgrammaticTransition && lastReportedDate != reportedDate) {
            lastReportedDate = reportedDate
            currentOnFocusedDateChanged?.invoke(reportedDate)
        }
    }

    LaunchedEffect(targetDate, snapToNowTrigger, internalNowTrigger, circuitCode) {
        val isExternalNowSnap = snapToNowTrigger != lastHandledSnapTrigger
        val isInternalNowSnap = internalNowTrigger != lastHandledInternalNowTrigger
        if (isExternalNowSnap || isInternalNowSnap) {
            lastHandledSnapTrigger = snapToNowTrigger
            lastHandledInternalNowTrigger = internalNowTrigger
            isProgrammaticTransition = true
            try {
                lastReportedDate = todayDate
                val desiredOffsetHours = ((nowMillis - anchorMillis).toDouble() / MILLIS_PER_HOUR).toFloat()
                if (currentMotionEnabled) {
                    offsetHoursAnim.animateTo(
                        targetValue = desiredOffsetHours,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
                } else {
                    offsetHoursAnim.snapTo(desiredOffsetHours)
                }
            } finally {
                val settledDate = Instant.ofEpochMilli(
                    anchorMillis + (offsetHoursAnim.value.toDouble() * MILLIS_PER_HOUR).roundToLong()
                ).atZone(zoneId).toLocalDate()
                lastReportedDate = settledDate
                isProgrammaticTransition = false
                if (settledDate != currentTargetDate) {
                    currentOnFocusedDateChanged?.invoke(settledDate)
                }
            }
        } else if (targetDate != null && targetDate != lastReportedDate && targetDate != centerDate) {
            isProgrammaticTransition = true
            try {
                lastReportedDate = targetDate
                val targetMillis = if (targetDate == todayDate) {
                    nowMillis
                } else {
                    targetDate.atTime(centerZdt.toLocalTime()).atZone(zoneId).toInstant().toEpochMilli()
                }
                val desiredMillis = minMillis?.let { maxOf(targetMillis, it) } ?: targetMillis
                val desiredOffsetHours = ((desiredMillis - anchorMillis).toDouble() / MILLIS_PER_HOUR).toFloat()
                if (currentMotionEnabled) {
                    offsetHoursAnim.animateTo(
                        targetValue = desiredOffsetHours,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
                } else {
                    offsetHoursAnim.snapTo(desiredOffsetHours)
                }
            } finally {
                val settledDate = Instant.ofEpochMilli(
                    anchorMillis + (offsetHoursAnim.value.toDouble() * MILLIS_PER_HOUR).roundToLong()
                ).atZone(zoneId).toLocalDate()
                lastReportedDate = settledDate
                isProgrammaticTransition = false
            }
        }
    }

    // Fetch a 96h window around centerMillis so both front and back ring arcs render seamlessly
    val centerBucketHour = centerMillis / (4 * MILLIS_PER_HOUR)
    val segments = remember(circuitCode, snapshot, centerBucketHour, zoneId) {
        val spanMillis = 48L * MILLIS_PER_HOUR
        ScheduleEngine.getTimelineForRange(
            circuitCode = circuitCode,
            snapshot = snapshot,
            rangeStartMillis = centerMillis - spanMillis,
            rangeEndMillis = centerMillis + spanMillis,
            zoneId = zoneId
        )
    }

    val focusedSegment = remember(segments, centerMillis) {
        segments.firstOrNull { centerMillis >= it.startMillis && centerMillis < it.endMillis }
    }

    LaunchedEffect(focusedSegment) {
        if (focusedSegment != null) {
            onSegmentFocused?.invoke(focusedSegment)
        }
    }

    val isNearNow = abs(centerMillis - nowMillis) < 90_000L
    val pillLabel = remember(centerMillis, isNearNow, use24h, zoneId, todayDate) {
        val timeText = ScheduleEngine.formatTime(centerMillis, use24h, zoneId)
        if (isNearNow) {
            "AHORA • $timeText"
        } else {
            val d = centerZdt.toLocalDate()
            val dayPrefix = when (d) {
                todayDate -> "Hoy"
                todayDate.minusDays(1) -> "Ayer"
                todayDate.plusDays(1) -> "Mañana"
                else -> d.format(DateTimeFormatter.ofPattern("EEE dd/MM", Locale.forLanguageTag("es-CU")))
                    .replaceFirstChar { it.uppercase() }
            }
            "$dayPrefix • $timeText"
        }
    }

    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val containerColor = if (isDarkTheme) Color(0xFF0C1715) else MaterialTheme.colorScheme.surfaceContainerLow
    val containerBorder = if (isDarkTheme) Color(0xFF28413B) else MaterialTheme.colorScheme.outlineVariant
    val radialColors = if (isDarkTheme) {
        listOf(Color(0xFF172C27), Color(0xFF0A1412))
    } else {
        listOf(Color(0xFFF6FAF8), Color(0xFFE4EFEA))
    }
    val pillContainerColor = if (liteMode) {
        if (isDarkTheme) Color(0xFF1A2F2A) else MaterialTheme.colorScheme.surfaceContainerHigh
    } else if (isDarkTheme) {
        Color(0xFF1A2F2A).copy(alpha = 0.92f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
    }
    val pillBorderColor = if (liteMode) {
        if (isDarkTheme) Color(0xFF6CE5B8) else MaterialTheme.colorScheme.primary
    } else if (isDarkTheme) {
        Color(0xFF6CE5B8).copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
    }
    val pillTextColor = if (isDarkTheme) Color(0xFFEAFBF4) else MaterialTheme.colorScheme.onSurface
    val stepButtonBg = if (liteMode) {
        if (isDarkTheme) Color(0xFF182925) else MaterialTheme.colorScheme.surfaceContainerHighest
    } else if (isDarkTheme) {
        Color(0xFF182925).copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f)
    }
    val stepButtonDisabledBg = if (liteMode) {
        if (isDarkTheme) Color(0xFF111C19) else MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        stepButtonBg.copy(alpha = 0.45f)
    }
    val stepButtonBorder = if (liteMode) {
        if (isDarkTheme) Color(0xFF3E5A53) else MaterialTheme.colorScheme.outlineVariant
    } else if (isDarkTheme) {
        Color.White.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val stepButtonIconTint = if (isDarkTheme) Color(0xFFE0ECE7) else MaterialTheme.colorScheme.onSurface
    val nowButtonBg = if (liteMode) {
        if (isDarkTheme) {
            if (isNearNow) Color(0xFF172D28) else Color(0xFF1F5445)
        } else {
            if (isNearNow) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primaryContainer
        }
    } else if (isDarkTheme) {
        if (isNearNow) Color(0xFF172D28).copy(alpha = 0.82f) else Color(0xFF1F5445).copy(alpha = 0.96f)
    } else {
        if (isNearNow) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
        }
    }
    val nowButtonBorder = if (liteMode) {
        if (isDarkTheme) Color(0xFF6CE5B8) else MaterialTheme.colorScheme.primary
    } else if (isDarkTheme) {
        Color(0xFF6CE5B8).copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
    }
    val nowButtonIconTint = if (isDarkTheme) Color(0xFFBDF7DF) else MaterialTheme.colorScheme.primary
    val nowButtonTextTint = if (isDarkTheme) Color(0xFFEAFBF4) else MaterialTheme.colorScheme.onPrimaryContainer

    val reusablePath = remember { Path() }
    val reusableTextPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val reusableDatePaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Desliza horizontalmente para explorar fechas y horas",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = containerColor,
            border = BorderStroke(1.dp, containerBorder),
            shadowElevation = if (liteMode) 0.dp else if (isDarkTheme) 4.dp else 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(242.dp)
                .testTag("timeline_3d_wheel")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (liteMode) {
                            Modifier.background(containerColor)
                        } else {
                            Modifier.background(Brush.radialGradient(colors = radialColors))
                        }
                    )
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(circuitCode, motionEnabled) {
                            val velocityTracker = VelocityTracker()
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    isProgrammaticTransition = false
                                    velocityTracker.resetTracking()
                                    scope.launch { offsetHoursAnim.stop() }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val hoursPerPx = 28f / size.width.coerceAtLeast(1)
                                    val deltaHours = -dragAmount * hoursPerPx
                                    scope.launch {
                                        offsetHoursAnim.snapTo(offsetHoursAnim.value + deltaHours)
                                    }
                                },
                                onDragEnd = {
                                    if (!motionEnabled) return@detectHorizontalDragGestures
                                    val vx = velocityTracker.calculateVelocity().x
                                    val hoursPerPx = 28f / size.width.coerceAtLeast(1)
                                    val velocityHoursPerSec = -vx * hoursPerPx
                                    scope.launch {
                                        offsetHoursAnim.animateDecay(
                                            initialVelocity = velocityHoursPerSec,
                                            animationSpec = exponentialDecay(frictionMultiplier = 1.9f)
                                        )
                                    }
                                }
                            )
                        }
                ) {
                    val liveCenterMillis = anchorMillis + (offsetHoursAnim.value.toDouble() * MILLIS_PER_HOUR).roundToLong()
                    draw3DCylindricalRing(
                        centerMillis = liveCenterMillis,
                        nowMillis = nowMillis,
                        segments = segments,
                        todayDate = todayDate,
                        use24h = use24h,
                        zoneId = zoneId,
                        isDarkTheme = isDarkTheme,
                        liteMode = liteMode,
                        reusablePath = reusablePath,
                        textPaint = reusableTextPaint,
                        datePaint = reusableDatePaint
                    )
                }

                // Top centered floating timestamp pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = pillContainerColor,
                    border = BorderStroke(1.dp, pillBorderColor),
                    tonalElevation = 0.dp,
                    shadowElevation = if (liteMode) 0.dp else if (isDarkTheme) 4.dp else 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                ) {
                    Text(
                        text = pillLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = pillTextColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }

                // Left & Right quick step buttons
                val canStepPrev = minMillis == null || centerMillis > minMillis + 60_000L
                Surface(
                    shape = CircleShape,
                    color = if (canStepPrev) stepButtonBg else stepButtonDisabledBg,
                    border = BorderStroke(1.dp, stepButtonBorder),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 8.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canStepPrev) {
                            scope.launch {
                                val nextTarget = (offsetHoursAnim.value - 4f).let { candidate ->
                                    minOffsetHours?.let { maxOf(candidate, it) } ?: candidate
                                }
                                if (motionEnabled) {
                                    offsetHoursAnim.animateTo(
                                        nextTarget,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                } else {
                                    offsetHoursAnim.snapTo(nextTarget)
                                }
                            }
                        }
                        .testTag("timeline_3d_prev")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Retroceder 4 horas",
                            tint = if (canStepPrev) stepButtonIconTint else stepButtonIconTint.copy(alpha = 0.35f)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = stepButtonBg,
                    border = BorderStroke(1.dp, stepButtonBorder),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable {
                            scope.launch {
                                if (motionEnabled) {
                                    offsetHoursAnim.animateTo(
                                        offsetHoursAnim.value + 4f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                } else {
                                    offsetHoursAnim.snapTo(offsetHoursAnim.value + 4f)
                                }
                            }
                        }
                        .testTag("timeline_3d_next")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Avanzar 4 horas",
                            tint = stepButtonIconTint
                        )
                    }
                }

                // Bottom-left "Ir a Ahora" button
                Surface(
                    shape = RoundedCornerShape(50),
                    color = nowButtonBg,
                    border = BorderStroke(1.dp, nowButtonBorder),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 10.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            internalNowTrigger++
                        }
                        .testTag("timeline_3d_now")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Filled.History,
                            contentDescription = "Ir a Ahora",
                            tint = nowButtonIconTint,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Ir a Ahora",
                            style = MaterialTheme.typography.labelMedium,
                            color = nowButtonTextTint,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Focused interval card under the 3D drum
        focusedSegment?.let { seg ->
            TimelineSegmentDetailCard(
                segment = seg,
                use24h = use24h,
                zoneId = zoneId
            )
        }
    }
}

private fun DrawScope.draw3DCylindricalRing(
    centerMillis: Long,
    nowMillis: Long,
    segments: List<TimelineSegment>,
    todayDate: LocalDate,
    use24h: Boolean,
    zoneId: ZoneId,
    isDarkTheme: Boolean,
    liteMode: Boolean = false,
    reusablePath: Path = Path(),
    textPaint: Paint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    },
    datePaint: Paint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h * 0.50f
    val rx = w * 0.43f
    val ry = h * 0.145f
    val bandHeight = h * 0.21f
    val tickBandHeight = h * 0.10f

    fun millisToAngle(tMillis: Long): Double {
        val diffHours = (tMillis - centerMillis).toDouble() / MILLIS_PER_HOUR
        return (diffHours / HALF_RING_HOURS) * (PI / 2.0)
    }

    fun ringPoint(theta: Double, yOffset: Float = 0f): Offset {
        val x = cx + (rx * sin(theta)).toFloat()
        val y = cy + (ry * cos(theta)).toFloat() + yOffset
        return Offset(x, y)
    }

    if (!liteMode) {
        drawOvalRingRim(cx, cy, rx, ry, bandHeight, isDarkTheme)
    }

    val serviceBase = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF10B981)
    val outageBase = if (isDarkTheme) Color(0xFFF87171) else Color(0xFFEF4444)
    val unknownBase = if (isDarkTheme) Color(0xFF52626B) else Color(0xFF94A3B8)
    val lightBackTint = Color(0xFFD6E3DE)
    val skirtBaseColor = if (isDarkTheme) Color(0xFF0D1716) else Color(0xFFF3F8F6)
    val dividerColor = if (liteMode) {
        if (isDarkTheme) Color(0xFF0A1412) else Color.White
    } else if (isDarkTheme) {
        Color(0xFF0A1412).copy(alpha = 0.85f)
    } else {
        Color.White.copy(alpha = 0.85f)
    }

    val passes = if (liteMode) listOf(true) else listOf(false, true)
    val maxStepsPerSegment = if (liteMode) 12 else 72
    val stepRadians = if (liteMode) 0.22 else 0.06
    for (passIsFront in passes) {
        segments.forEach { seg ->
            val startTheta = millisToAngle(seg.startMillis)
            val endTheta = millisToAngle(seg.endMillis)
            val clampedStart = maxOf(startTheta, -PI)
            val clampedEnd = minOf(endTheta, PI)
            if (clampedEnd <= clampedStart) return@forEach

            val baseColor = when (seg.state) {
                ScheduledState.SERVICE_SCHEDULED -> serviceBase
                ScheduledState.OUTAGE_SCHEDULED -> outageBase
                ScheduledState.UNKNOWN -> unknownBase
            }

            val totalSpan = clampedEnd - clampedStart
            val steps = (totalSpan / stepRadians).toInt().coerceIn(1, maxStepsPerSegment)
            val stepSize = totalSpan / steps

            for (i in 0 until steps) {
                val a0 = clampedStart + i * stepSize
                val a1 = a0 + stepSize
                val midA = (a0 + a1) * 0.5
                val depth = cos(midA) // +1 front, -1 back
                val isFront = depth >= 0.0
                if (isFront != passIsFront) continue

                val sliceColor = if (liteMode) {
                    baseColor
                } else if (isDarkTheme) {
                    val shadeFactor = if (isFront) {
                        (0.58 + 0.42 * depth).toFloat()
                    } else {
                        (0.18 + 0.14 * (depth + 1.0)).toFloat()
                    }
                    shadeColor(baseColor, shadeFactor, alpha = if (isFront) 0.96f else 0.34f)
                } else {
                    if (isFront) {
                        val edgeMix = (0.76 + 0.24 * depth).toFloat()
                        lerp(Color(0xFFEDF5F2), baseColor, edgeMix).copy(alpha = 0.96f)
                    } else {
                        val backMix = (0.28 + 0.16 * (depth + 1.0)).toFloat()
                        lerp(lightBackTint, baseColor, backMix).copy(alpha = 0.38f)
                    }
                }

                val p0Top = ringPoint(a0, -bandHeight * 0.5f)
                val p1Top = ringPoint(a1, -bandHeight * 0.5f)
                val p1Bot = ringPoint(a1, bandHeight * 0.5f)
                val p0Bot = ringPoint(a0, bandHeight * 0.5f)

                reusablePath.reset()
                reusablePath.moveTo(p0Top.x, p0Top.y)
                reusablePath.lineTo(p1Top.x, p1Top.y)
                reusablePath.lineTo(p1Bot.x, p1Bot.y)
                reusablePath.lineTo(p0Bot.x, p0Bot.y)
                reusablePath.close()
                drawPath(reusablePath, color = sliceColor)

                if (isFront && !liteMode) {
                    val skirtColor = skirtBaseColor.copy(alpha = (0.78f * (0.45f + 0.55f * depth.toFloat())).coerceIn(0f, 0.90f))
                    val s0Bot = ringPoint(a0, bandHeight * 0.5f + tickBandHeight)
                    val s1Bot = ringPoint(a1, bandHeight * 0.5f + tickBandHeight)
                    reusablePath.reset()
                    reusablePath.moveTo(p0Bot.x, p0Bot.y)
                    reusablePath.lineTo(p1Bot.x, p1Bot.y)
                    reusablePath.lineTo(s1Bot.x, s1Bot.y)
                    reusablePath.lineTo(s0Bot.x, s0Bot.y)
                    reusablePath.close()
                    drawPath(reusablePath, color = skirtColor)
                }
            }

            val midBoundaryCos = cos(clampedStart)
            if (passIsFront && midBoundaryCos > 0.05 && clampedStart > -PI * 0.95) {
                val bTop = ringPoint(clampedStart, -bandHeight * 0.5f)
                val bBot = ringPoint(clampedStart, bandHeight * 0.5f)
                drawLine(
                    color = dividerColor,
                    start = bTop,
                    end = bBot,
                    strokeWidth = 2.5f
                )
            }
        }
    }

    val startZdt = Instant.ofEpochMilli(centerMillis - (HALF_RING_HOURS * 1.35 * MILLIS_PER_HOUR).toLong())
        .atZone(zoneId)
    val firstTickDay = startZdt.toLocalDate()
    val tickHours = if (liteMode) listOf(0, 8, 16) else listOf(0, 4, 8, 12, 16, 20)
    val dayRangeEnd = if (liteMode) 2 else 3
    val maxDayTheta = if (liteMode) PI * 0.55 else PI * 0.85

    for (dayOffset in 0..dayRangeEnd) {
        val day = firstTickDay.plusDays(dayOffset.toLong())

        val dayNoonMillis = day.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()
        val dayTheta = millisToAngle(dayNoonMillis)
        if (abs(dayTheta) <= maxDayTheta) {
            val cosD = cos(dayTheta)
            val labelPos = ringPoint(dayTheta, -bandHeight * 0.74f)
            val dayText = when (day) {
                todayDate -> "Hoy (${day.dayOfMonth}/${day.monthValue})"
                todayDate.minusDays(1) -> "Ayer (${day.dayOfMonth}/${day.monthValue})"
                todayDate.plusDays(1) -> "Mañana (${day.dayOfMonth}/${day.monthValue})"
                else -> {
                    day.format(DateTimeFormatter.ofPattern("EEE dd/MM", Locale.forLanguageTag("es-CU")))
                        .replaceFirstChar { it.uppercase() }
                }
            }
            val alpha = if (liteMode) 1f else ((cosD + 0.55) / 1.55).toFloat().coerceIn(0.32f, 0.96f)
            datePaint.color = if (isDarkTheme) {
                android.graphics.Color.argb((alpha * 255).toInt(), 224, 244, 236)
            } else {
                android.graphics.Color.argb((alpha * 255).toInt(), 20, 48, 42)
            }
            datePaint.textSize = if (liteMode) 12f * density else (11.5f + 2.5f * maxOf(0.0, cosD).toFloat()) * density
            drawContext.canvas.nativeCanvas.drawText(dayText, labelPos.x, labelPos.y, datePaint)
        }

        tickHours.forEach { hr ->
            val tMillis = day.atTime(hr, 0).atZone(zoneId).toInstant().toEpochMilli()
            val theta = millisToAngle(tMillis)
            val cosT = cos(theta)
            if (cosT > 0.08 && abs(theta) < PI * 0.48) {
                val tickTop = ringPoint(theta, bandHeight * 0.5f)
                val tickBot = ringPoint(theta, bandHeight * 0.5f + 6.dp.toPx())
                val tickColor = if (liteMode) {
                    if (isDarkTheme) Color(0xFFB5CBC3) else Color(0xFF1E3A34)
                } else if (isDarkTheme) {
                    Color.White.copy(alpha = (0.35f * cosT.toFloat()).coerceIn(0.1f, 0.5f))
                } else {
                    Color(0xFF1E3A34).copy(alpha = (0.42f * cosT.toFloat()).coerceIn(0.15f, 0.65f))
                }
                drawLine(
                    color = tickColor,
                    start = tickTop,
                    end = tickBot,
                    strokeWidth = 1.5f
                )
                val labelPos = ringPoint(theta, bandHeight * 0.5f + tickBandHeight * 0.82f)
                val labelStr = if (use24h) {
                    String.format(Locale.US, "%02d", hr)
                } else {
                    when (hr) {
                        0 -> "12am"
                        4 -> "4am"
                        8 -> "8am"
                        12 -> "12pm"
                        16 -> "4pm"
                        else -> "8pm"
                    }
                }
                val alpha = if (liteMode) 1f else (cosT * 0.92).toFloat().coerceIn(0.22f, 0.96f)
                textPaint.color = if (isDarkTheme) {
                    android.graphics.Color.argb((alpha * 255).toInt(), 210, 228, 222)
                } else {
                    android.graphics.Color.argb((alpha * 255).toInt(), 30, 56, 50)
                }
                textPaint.textSize = if (liteMode) 11f * density else (10f + 2f * cosT.toFloat()) * density
                drawContext.canvas.nativeCanvas.drawText(labelStr, labelPos.x, labelPos.y, textPaint)
            }
        }
    }

    // "Now" real-time marker bar if visible on front hemisphere
    val nowTheta = millisToAngle(nowMillis)
    if (cos(nowTheta) > 0.05 && abs(nowTheta) < PI * 0.49) {
        val nTop = ringPoint(nowTheta, -bandHeight * 0.52f)
        val nBot = ringPoint(nowTheta, bandHeight * 0.52f)
        if (!isDarkTheme) {
            drawLine(
                color = if (liteMode) Color(0xFF0F2924) else Color(0xFF0F2924).copy(alpha = 0.45f),
                start = nTop,
                end = nBot,
                strokeWidth = 5.5.dp.toPx()
            )
        }
        drawLine(
            color = Color.White,
            start = nTop,
            end = nBot,
            strokeWidth = 3.5.dp.toPx()
        )
    }

    // Center focus needle + ring reticle at theta = 0
    val centerTop = ringPoint(0.0, -bandHeight * 0.95f)
    val centerBot = ringPoint(0.0, bandHeight * 1.15f)
    val needleHighlight = if (isDarkTheme) Color(0xFF9DF7D6) else Color(0xFF0F766E)
    if (liteMode) {
        drawLine(
            color = needleHighlight,
            start = centerTop,
            end = centerBot,
            strokeWidth = 3.dp.toPx()
        )
    } else {
        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    needleHighlight,
                    needleHighlight,
                    Color.Transparent
                ),
                startY = centerTop.y,
                endY = centerBot.y
            ),
            start = centerTop,
            end = centerBot,
            strokeWidth = 3.dp.toPx()
        )
    }
    val reticleCenter = ringPoint(0.0, bandHeight * 0.5f)
    drawCircle(
        color = if (isDarkTheme) Color(0xFF142A24) else Color.White,
        radius = 8.dp.toPx(),
        center = reticleCenter
    )
    drawCircle(
        color = if (isDarkTheme) Color(0xFFA7F9DA) else Color(0xFF0F766E),
        radius = 8.dp.toPx(),
        center = reticleCenter,
        style = Stroke(width = 2.5.dp.toPx())
    )
}

private fun DrawScope.drawOvalRingRim(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    bandHeight: Float,
    isDarkTheme: Boolean
) {
    val topRim = if (isDarkTheme) Color(0xFF1B302A).copy(alpha = 0.55f) else Color(0xFF9CB8AE).copy(alpha = 0.55f)
    val botRim = if (isDarkTheme) Color(0xFF0E1B18).copy(alpha = 0.65f) else Color(0xFF83A499).copy(alpha = 0.60f)
    drawOval(
        color = topRim,
        topLeft = Offset(cx - rx, cy - ry - bandHeight * 0.5f),
        size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
        style = Stroke(width = 2.dp.toPx())
    )
    drawOval(
        color = botRim,
        topLeft = Offset(cx - rx, cy - ry + bandHeight * 0.5f),
        size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
        style = Stroke(width = 2.dp.toPx())
    )
}

private fun shadeColor(color: Color, factor: Float, alpha: Float): Color {
    val f = factor.coerceIn(0f, 1.15f)
    return Color(
        red = (color.red * f).coerceIn(0f, 1f),
        green = (color.green * f).coerceIn(0f, 1f),
        blue = (color.blue * f).coerceIn(0f, 1f),
        alpha = alpha
    )
}
