package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalExpressiveMotionEnabled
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
 */
@Composable
fun SingleLineScrollableRow(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    selectedKey: Any? = null,
    content: @Composable SingleLineScrollableScope.() -> Unit
) {
    val scrollState = rememberScrollState()
    val itemCoords = remember { mutableMapOf<Any, LayoutCoordinates>() }
    var rowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val motionEnabled = LocalExpressiveMotionEnabled.current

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
            var rCoords = rowCoords
            var iCoords = itemCoords[selectedKey]
            if (rCoords == null || !rCoords.isAttached || iCoords == null || !iCoords.isAttached) {
                withFrameNanos { }
                rCoords = rowCoords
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

        Row(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .widthIn(min = viewportWidthDp)
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        rowCoords = coords
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            scope.content()
        }
    }
}
