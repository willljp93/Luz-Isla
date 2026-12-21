package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LocalLiteMode
import com.example.ui.theme.LuzIslaMotion
import kotlin.math.roundToInt

class SingleLineScrollableScope internal constructor(
    private val onItemPositioned: (key: Any, coordinates: LayoutCoordinates) -> Unit
) {
    fun Modifier.scrollableItemKey(key: Any): Modifier =
        this.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                onItemPositioned(key, coords)
            }
        }
}

/**
 * Displays controls in a single horizontal line that:
 * 1) Centers its children horizontally when total content width fits within available width.
 * 2) Scrolls horizontally and smoothly centers the selected item when content overflows.
 * 3) Shows subtle edge gradients and a right chevron cue when additional items are scrolled off-screen.
 */
@Composable
fun SingleLineScrollableRow(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    selectedKey: Any? = null,
    showOverflowCue: Boolean = true,
    edgeFadeColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable SingleLineScrollableScope.() -> Unit
) {
    val scrollState = rememberScrollState()
    val itemCoords = remember { mutableMapOf<Any, LayoutCoordinates>() }
    val rowCoordsHolder = remember { object { var coords: LayoutCoordinates? = null } }

    val motionEnabled = LocalExpressiveMotionEnabled.current

    val canScrollLeft by remember {
        derivedStateOf {
            scrollState.maxValue > 2 &&
                scrollState.maxValue != Int.MAX_VALUE &&
                scrollState.value > 2
        }
    }
    val canScrollRight by remember {
        derivedStateOf {
            scrollState.maxValue > 2 &&
                scrollState.maxValue != Int.MAX_VALUE &&
                scrollState.value < scrollState.maxValue - 2
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {
        val density = LocalDensity.current
        val viewportWidthDp = maxWidth
        val viewportWidthPx = with(density) { viewportWidthDp.roundToPx() }

        val scope = remember(itemCoords) {
            SingleLineScrollableScope { key, coords ->
                itemCoords[key] = coords
            }
        }

        LaunchedEffect(selectedKey, viewportWidthPx, scrollState.maxValue, motionEnabled) {
            if (selectedKey == null ||
                viewportWidthPx <= 0 ||
                scrollState.maxValue == Int.MAX_VALUE ||
                scrollState.maxValue <= 0
            ) {
                return@LaunchedEffect
            }
            var rCoords = rowCoordsHolder.coords
            var iCoords = itemCoords[selectedKey]
            if (rCoords == null || !rCoords.isAttached || iCoords == null || !iCoords.isAttached) {
                withFrameNanos { }
                rCoords = rowCoordsHolder.coords
                iCoords = itemCoords[selectedKey]
            }
            if (rCoords != null && rCoords.isAttached && iCoords != null && iCoords.isAttached) {
                val box = rCoords.localBoundingBoxOf(iCoords, clipBounds = false)
                val itemCenterX = (box.left + box.right) * 0.5f
                val target = (itemCenterX - viewportWidthPx * 0.5f)
                    .roundToInt()
                    .coerceIn(0, scrollState.maxValue)
                if (scrollState.value != target) {
                    if (motionEnabled) {
                        scrollState.animateScrollTo(target)
                    } else {
                        scrollState.scrollTo(target)
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .widthIn(min = viewportWidthDp)
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            rowCoordsHolder.coords = coords
                        }
                    },
                horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                scope.content()
            }

            if (showOverflowCue) {
                val liteMode = LocalLiteMode.current
                val edgeDividerColor = MaterialTheme.colorScheme.outlineVariant
                AnimatedVisibility(
                    visible = canScrollLeft,
                    enter = fadeIn(LuzIslaMotion.effectTween(motionEnabled, 160)),
                    exit = fadeOut(LuzIslaMotion.effectTween(motionEnabled, 120)),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .matchParentSize()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (liteMode) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(edgeDividerColor)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .width(28.dp)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                edgeFadeColor.copy(alpha = 0.96f),
                                                edgeFadeColor.copy(alpha = 0f)
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = canScrollRight,
                    enter = fadeIn(LuzIslaMotion.effectTween(motionEnabled, 160)),
                    exit = fadeOut(LuzIslaMotion.effectTween(motionEnabled, 120)),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .matchParentSize()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (liteMode) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(24.dp)
                                    .fillMaxHeight()
                                    .background(edgeFadeColor)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(edgeDividerColor)
                                )
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = "Desliza hacia la derecha para ver más opciones",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Box(
                                contentAlignment = Alignment.CenterEnd,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(40.dp)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                edgeFadeColor.copy(alpha = 0f),
                                                edgeFadeColor.copy(alpha = 0.90f),
                                                edgeFadeColor
                                            )
                                        )
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = "Desliza hacia la derecha para ver más opciones",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(end = 2.dp)
                                        .size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
