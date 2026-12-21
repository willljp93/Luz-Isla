package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalLiteMode

/**
 * Shared long-press tooltip wrapper using Material 3 PlainTooltip.
 * Uses primaryContainer/onPrimaryContainer with a subtle primary border so tooltips
 * follow the active green or dynamic theme in both light and dark modes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LuzIslaTooltipBox(
    tooltip: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    if (!enabled || tooltip.isBlank()) {
        content()
        return
    }
    val liteMode = LocalLiteMode.current
    val tooltipShape = RoundedCornerShape(10.dp)
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip(
                shape = tooltipShape,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shadowElevation = if (liteMode) 0.dp else 4.dp,
                tonalElevation = if (liteMode) 0.dp else 2.dp,
                modifier = Modifier.border(
                    width = 1.dp,
                    color = if (liteMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    shape = tooltipShape
                )
            ) {
                Text(
                    text = tooltip,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        },
        state = rememberTooltipState(),
        modifier = modifier,
        content = content
    )
}
