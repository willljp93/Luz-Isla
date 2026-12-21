package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalLiteMode
import com.example.ui.theme.expressivePressScale

internal val CollapseTabDomeWidth = 60.dp
internal val CollapseTabDomeHeight = 16.dp
internal val CollapseTabSeamOverlap = 3.dp
internal val CollapseTabTouchWidth = 72.dp
internal val CollapseTabTouchHeight = 48.dp

/**
 * Shared fill color for the floating navigation pill and its fused top collapse tab
 * so both surfaces match cleanly with zero tonal seam.
 */
@Composable
internal fun expressiveBottomBarColor(
    isDark: Boolean,
    blurSupported: Boolean,
    liteMode: Boolean = LocalLiteMode.current
): Color = if (liteMode || !blurSupported) {
    MaterialTheme.colorScheme.surfaceContainerHigh
} else if (isDark) {
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.985f)
} else {
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.99f)
}

@Composable
internal fun expressiveBottomBarBorderAlpha(
    isDark: Boolean,
    liteMode: Boolean = LocalLiteMode.current
): Float = if (liteMode) 1f else if (isDark) 0.72f else 0.85f

/**
 * Positions the optional fused collapse tab on the top border of the floating bottom bar
 * while reporting ONLY the bottom bar's own height to [onBarHeightMeasured].
 *
 * This guarantees the collapse tab consumes zero extra layout space in content padding
 * while keeping its full 48.dp touch target strictly inside layout bounds for reliable hit-testing.
 */
@Composable
internal fun CollapsibleBottomBarFrame(
    showCollapseTab: Boolean,
    collapseTab: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    onBarHeightMeasured: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val seamOverlapPx = with(density) { CollapseTabSeamOverlap.roundToPx() }

    Layout(
        content = {
            bottomBar()
            if (showCollapseTab) {
                collapseTab()
            }
        },
        modifier = modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val barMeasurable = measurables[0]
        val barPlaceable = barMeasurable.measure(
            constraints.copy(minHeight = 0)
        )
        onBarHeightMeasured(barPlaceable.height)

        val tabPlaceable = measurables.getOrNull(1)?.measure(
            constraints.copy(minWidth = 0, minHeight = 0)
        )

        val layoutWidth = maxOf(constraints.minWidth, barPlaceable.width)
        val tabAboveBarPx = if (tabPlaceable != null) {
            (tabPlaceable.height - seamOverlapPx).coerceAtLeast(0)
        } else {
            0
        }
        val layoutHeight = barPlaceable.height + tabAboveBarPx

        layout(layoutWidth, layoutHeight) {
            val barX = (layoutWidth - barPlaceable.width) / 2
            barPlaceable.placeRelative(barX, tabAboveBarPx)
            if (tabPlaceable != null) {
                val tabX = (layoutWidth - tabPlaceable.width) / 2
                tabPlaceable.placeRelative(tabX, 0)
            }
        }
    }
}

/**
 * Compact sculpted tab fused into the top center border of the floating bottom bar.
 * Provides a full 48.dp accessible touch target, vertical swipe-down gesture, and
 * long-press tooltip while keeping a minimal visual footprint.
 * In Lite Mode, uses strictly opaque solid fills and zero press/motion animations.
 */
@Composable
internal fun CollapsibleBarTopTab(
    isDark: Boolean,
    blurSupported: Boolean,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liteMode = LocalLiteMode.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val baseColor = expressiveBottomBarColor(
        isDark = isDark,
        blurSupported = blurSupported,
        liteMode = liteMode
    ).copy(alpha = 1f)
    val stateOverlayColor = if (liteMode) {
        if (isPressed || isFocused || isHovered) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            baseColor
        }
    } else {
        when {
            isPressed -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            isHovered -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            else -> Color.Transparent
        }
    }
    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(
            alpha = expressiveBottomBarBorderAlpha(isDark = isDark, liteMode = liteMode)
        )
    }
    val iconTint = if (isPressed || isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val fillPath = remember { Path() }
    val outlinePath = remember { Path() }
    val description = "Ocultar barra de navegación"

    LuzIslaTooltipBox(
        tooltip = description,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .defaultMinSize(minWidth = CollapseTabTouchWidth, minHeight = CollapseTabTouchHeight)
                .width(CollapseTabTouchWidth)
                .height(CollapseTabTouchHeight)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = description,
                    onClick = onCollapse
                )
                .pointerInput(Unit) {
                    var dragY = 0f
                    var collapsedInGesture = false
                    detectVerticalDragGestures(
                        onDragStart = {
                            dragY = 0f
                            collapsedInGesture = false
                        },
                        onVerticalDrag = { _, dragAmount ->
                            if (collapsedInGesture) return@detectVerticalDragGestures
                            dragY += dragAmount
                            if (dragY > 12.dp.toPx()) {
                                collapsedInGesture = true
                                onCollapse()
                                dragY = 0f
                            }
                        }
                    )
                }
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    role = Role.Button
                }
                .testTag("bottom_bar_collapse_pill")
        ) {
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .width(CollapseTabDomeWidth)
                    .height(CollapseTabDomeHeight)
                    .let { baseMod ->
                        if (liteMode) baseMod else baseMod.expressivePressScale(interactionSource, pressedScale = 0.94f)
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .width(CollapseTabDomeWidth)
                        .height(CollapseTabDomeHeight)
                ) {
                    val w = size.width
                    val h = size.height
                    val strokePx = 1.dp.toPx()
                    val halfStroke = strokePx / 2f
                    val overlapPx = CollapseTabSeamOverlap.toPx()
                    val seamY = h - overlapPx
                    val strokeSeamY = seamY + halfStroke
                    val topY = halfStroke

                    outlinePath.reset()
                    outlinePath.moveTo(0f, strokeSeamY)
                    outlinePath.cubicTo(
                        w * 0.16f, strokeSeamY,
                        w * 0.22f, topY,
                        w * 0.36f, topY
                    )
                    outlinePath.lineTo(w * 0.64f, topY)
                    outlinePath.cubicTo(
                        w * 0.78f, topY,
                        w * 0.84f, strokeSeamY,
                        w, strokeSeamY
                    )

                    fillPath.reset()
                    fillPath.moveTo(0f, h)
                    fillPath.lineTo(0f, seamY)
                    fillPath.cubicTo(
                        w * 0.16f, seamY,
                        w * 0.22f, topY,
                        w * 0.36f, topY
                    )
                    fillPath.lineTo(w * 0.64f, topY)
                    fillPath.cubicTo(
                        w * 0.78f, topY,
                        w * 0.84f, seamY,
                        w, seamY
                    )
                    fillPath.lineTo(w, h)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        color = if (liteMode) stateOverlayColor else baseColor
                    )
                    if (!liteMode && stateOverlayColor != Color.Transparent) {
                        drawPath(
                            path = fillPath,
                            color = stateOverlayColor
                        )
                    }
                    drawPath(
                        path = outlinePath,
                        color = borderColor,
                        style = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
