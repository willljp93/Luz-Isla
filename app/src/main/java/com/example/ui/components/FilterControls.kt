package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalElectricStatusColors
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LuzIslaMotion
import com.example.ui.theme.expressiveHairlineBorder
import com.example.ui.theme.expressivePressScale

/**
 * Unified segmented switch for "Todos" (clear text label) vs "Favoritos" (yellow star icon).
 * Uses M3 Expressive spring indicator motion while preserving visualHeight and >= 48dp hit targets.
 */
@Composable
fun AllFavoritesSegmentedSwitch(
    allSelected: Boolean,
    favoritesSelected: Boolean,
    onSelectAll: () -> Unit,
    onSelectFavorites: () -> Unit,
    allTestTag: String,
    favoritesTestTag: String,
    modifier: Modifier = Modifier,
    allContentDescription: String = "Todos",
    favoritesContentDescription: String = "Mis favoritos",
    allTooltip: String = "Mostrar todos los circuitos activos",
    favoritesTooltip: String = "Mostrar solo mis circuitos favoritos",
    segmentWidth: Dp = 36.dp,
    allSegmentWidth: Dp = segmentWidth,
    favoritesSegmentWidth: Dp = segmentWidth,
    visualHeight: Dp = 34.dp,
    cornerRadius: Dp = 10.dp,
    allModifier: Modifier = Modifier,
    favoritesModifier: Modifier = Modifier
) {
    val statusColors = LocalElectricStatusColors.current
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val starYellow = statusColors.favoriteStar
    val hasActiveSegment = allSelected || favoritesSelected
    val activeThumbWidth = if (favoritesSelected) favoritesSegmentWidth else allSegmentWidth

    val thumbOffset by animateDpAsState(
        targetValue = if (favoritesSelected) allSegmentWidth else 0.dp,
        animationSpec = LuzIslaMotion.snappySpring(motionEnabled),
        label = "all_fav_thumb_offset"
    )
    val thumbColor by animateColorAsState(
        targetValue = when {
            favoritesSelected -> starYellow.copy(alpha = 0.22f)
            allSelected -> MaterialTheme.colorScheme.primaryContainer
            else -> Color.Transparent
        },
        animationSpec = LuzIslaMotion.effectTween(motionEnabled, 180),
        label = "all_fav_thumb_color"
    )
    val thumbBorder by animateColorAsState(
        targetValue = when {
            favoritesSelected -> starYellow.copy(alpha = 0.72f)
            allSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else -> Color.Transparent
        },
        animationSpec = LuzIslaMotion.effectTween(motionEnabled, 180),
        label = "all_fav_thumb_border"
    )

    val outerWidth = allSegmentWidth + favoritesSegmentWidth + 4.dp
    val innerHeight = (visualHeight - 4.dp).coerceAtLeast(24.dp)
    val touchHeight = visualHeight.coerceAtLeast(48.dp)
    val innerCornerRadius = (cornerRadius - 2.dp).coerceAtLeast(6.dp)
    val iconSize = if (visualHeight >= 44.dp) 18.dp else 16.dp
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val labelSizeSp = (10.5f / fontScale) * fontScale.coerceAtMost(1.15f)
    val allInteraction = remember { MutableInteractionSource() }
    val favInteraction = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.defaultMinSize(minHeight = touchHeight)
    ) {
        Surface(
            shape = RoundedCornerShape(cornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = expressiveHairlineBorder(alpha = 0.8f),
            modifier = Modifier
                .width(outerWidth)
                .height(visualHeight)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
            ) {
                if (hasActiveSegment) {
                    Surface(
                        shape = RoundedCornerShape(innerCornerRadius),
                        color = thumbColor,
                        border = BorderStroke(1.dp, thumbBorder),
                        modifier = Modifier
                            .offset { IntOffset(x = thumbOffset.roundToPx(), y = 0) }
                            .width(activeThumbWidth)
                            .height(innerHeight)
                    ) {}
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.width(outerWidth)
        ) {
            LuzIslaTooltipBox(tooltip = allTooltip) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = allModifier
                        .width(allSegmentWidth + 2.dp)
                        .height(touchHeight)
                        .clip(RoundedCornerShape(cornerRadius))
                        .expressivePressScale(allInteraction, pressedScale = 0.93f)
                        .clickable(
                            interactionSource = allInteraction,
                            indication = ripple(bounded = true),
                            onClick = onSelectAll
                        )
                        .semantics {
                            role = Role.Tab
                            selected = allSelected
                            contentDescription = allContentDescription
                        }
                        .testTag(allTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Public,
                        contentDescription = null,
                        tint = if (allSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
            LuzIslaTooltipBox(tooltip = favoritesTooltip) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = favoritesModifier
                        .width(favoritesSegmentWidth + 2.dp)
                        .height(touchHeight)
                        .clip(RoundedCornerShape(cornerRadius))
                        .expressivePressScale(favInteraction, pressedScale = 0.93f)
                        .clickable(
                            interactionSource = favInteraction,
                            indication = ripple(bounded = true),
                            onClick = onSelectFavorites
                        )
                        .semantics {
                            role = Role.Tab
                            selected = favoritesSelected
                            contentDescription = favoritesContentDescription
                        }
                        .testTag(favoritesTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = if (favoritesSelected) starYellow else starYellow.copy(alpha = 0.85f),
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        }
    }
}

/**
 * Shared compact pill button used across Calendar and Circuits filter / mode rows.
 * Renders a sleek visual pill centered inside a 48dp accessible touch box with spring press feedback.
 */
@Composable
fun UnifiedCompactPill(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualHeight: Dp = 32.dp,
    selectedAccentColor: Color? = null,
    useBadgeIconCircle: Boolean = false,
    tooltip: String? = null
) {
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = LuzIslaMotion.effectTween(motionEnabled, 160),
        label = "compact_pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected && selectedAccentColor != null -> selectedAccentColor.copy(alpha = 0.7f)
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = LuzIslaMotion.effectTween(motionEnabled, 160),
        label = "compact_pill_border"
    )

    LuzIslaTooltipBox(
        tooltip = tooltip.orEmpty(),
        enabled = !tooltip.isNullOrBlank()
    ) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .expressivePressScale(interactionSource, pressedScale = 0.94f)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick
            )
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
    ) {
        val fontScale = LocalDensity.current.fontScale
        val allowTwoLines = fontScale >= 1.35f
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.defaultMinSize(minHeight = visualHeight)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = if (allowTwoLines) 4.dp else 6.dp)
            ) {
                if (useBadgeIconCircle && selectedAccentColor != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = selectedAccentColor,
                        modifier = Modifier.size(15.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        lineHeight = 14.sp
                    ),
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = if (allowTwoLines) 2 else 1,
                    softWrap = allowTwoLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    }
}
