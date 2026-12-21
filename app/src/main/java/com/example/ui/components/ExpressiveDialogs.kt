package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalLiteMode
import com.example.ui.theme.LuzIslaExpressiveShapes
import com.example.ui.theme.expressiveHairlineBorder
import com.example.ui.theme.expressivePressScale

object ExpressiveMenuTokens {
    val MenuShape: Shape = RoundedCornerShape(18.dp)
    val AnchorShape: Shape = RoundedCornerShape(14.dp)
    val TonalElevation: Dp = 4.dp
    val ShadowElevation: Dp = 8.dp

    @Composable
    fun tonalElevation(): Dp = if (LocalLiteMode.current) 0.dp else TonalElevation

    @Composable
    fun shadowElevation(): Dp = if (LocalLiteMode.current) 0.dp else ShadowElevation

    @Composable
    fun containerColor(): Color = MaterialTheme.colorScheme.surfaceContainerHigh

    @Composable
    fun border(): BorderStroke = expressiveHairlineBorder(alpha = if (LocalLiteMode.current) 1f else 0.72f)
}

object ExpressiveDialogTokens {
    val ContainerShape: Shape = RoundedCornerShape(28.dp)
    val SectionCardShape: Shape = RoundedCornerShape(16.dp)
    val FieldShape: Shape = RoundedCornerShape(14.dp)
    val TonalElevation: Dp = 6.dp
    val ShadowElevation: Dp = 10.dp

    @Composable
    fun tonalElevation(): Dp = if (LocalLiteMode.current) 0.dp else TonalElevation

    @Composable
    fun shadowElevation(): Dp = if (LocalLiteMode.current) 0.dp else ShadowElevation
}

@Composable
fun ExpressiveDialogShell(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    isDestructive: Boolean = false,
    dialogTag: String? = null,
    maxWidth: Dp = 520.dp,
    scrollableBody: Boolean = true,
    headerTrailing: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val liteMode = LocalLiteMode.current
        Surface(
            shape = ExpressiveDialogTokens.ContainerShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = ExpressiveDialogTokens.tonalElevation(),
            shadowElevation = ExpressiveDialogTokens.shadowElevation(),
            border = expressiveHairlineBorder(
                color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
                alpha = if (liteMode) 1f else if (isDestructive) 0.45f else 0.85f
            ),
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .widthIn(max = maxWidth)
                .then(if (dialogTag != null) Modifier.testTag(dialogTag) else Modifier)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (icon != null) {
                        val badgeContainer = if (isDestructive) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                        val badgeTint = if (isDestructive) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                        Surface(
                            shape = LuzIslaExpressiveShapes.SquircleShape,
                            color = badgeContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = badgeTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isDestructive) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (headerTrailing != null) {
                        headerTrailing()
                    }
                }

                val bodyModifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .then(if (scrollableBody) Modifier.verticalScroll(rememberScrollState()) else Modifier)

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = bodyModifier,
                    content = content
                )

                if (actions != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    actions()
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpressiveDialogActionsRow(
    dismissLabel: String? = "Cancelar",
    onDismiss: (() -> Unit)? = null,
    dismissTag: String? = null,
    confirmLabel: String,
    onConfirm: () -> Unit,
    confirmTag: String? = null,
    confirmEnabled: Boolean = true,
    isDestructive: Boolean = false,
    confirmIcon: ImageVector? = null
) {
    val largeFontScale = LocalDensity.current.fontScale >= 1.25f
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (dismissLabel != null && onDismiss != null) {
            val dismissInteraction = remember { MutableInteractionSource() }
            TextButton(
                onClick = onDismiss,
                interactionSource = dismissInteraction,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .expressivePressScale(dismissInteraction)
                    .then(if (dismissTag != null) Modifier.testTag(dismissTag) else Modifier)
            ) {
                Text(
                    text = dismissLabel,
                    maxLines = if (largeFontScale) 2 else 1,
                    softWrap = largeFontScale,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        val confirmInteraction = remember { MutableInteractionSource() }
        Button(
            onClick = onConfirm,
            enabled = confirmEnabled,
            interactionSource = confirmInteraction,
            colors = if (isDestructive) {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            } else {
                ButtonDefaults.buttonColors()
            },
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .expressivePressScale(confirmInteraction, enabled = confirmEnabled)
                .then(if (confirmTag != null) Modifier.testTag(confirmTag) else Modifier)
        ) {
            if (confirmIcon != null) {
                Icon(
                    imageVector = confirmIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = confirmLabel,
                maxLines = if (largeFontScale) 2 else 1,
                softWrap = largeFontScale,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ExpressivePrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    isDestructive: Boolean = false
) {
    val largeFontScale = LocalDensity.current.fontScale >= 1.25f
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        colors = if (isDestructive) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        } else {
            ButtonDefaults.buttonColors()
        },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .expressivePressScale(interactionSource, enabled = enabled)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            maxLines = if (largeFontScale) 2 else 1,
            softWrap = largeFontScale,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ExpressiveOutlinedActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    isDestructive: Boolean = false
) {
    val largeFontScale = LocalDensity.current.fontScale >= 1.25f
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        colors = if (isDestructive) {
            ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
        } else {
            ButtonDefaults.outlinedButtonColors()
        },
        border = if (isDestructive) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
        } else {
            ButtonDefaults.outlinedButtonBorder(enabled)
        },
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .expressivePressScale(interactionSource, enabled = enabled)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            maxLines = if (largeFontScale) 2 else 1,
            softWrap = largeFontScale,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ExpressiveSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val liteMode = LocalLiteMode.current
    val snackbarShape = RoundedCornerShape(16.dp)
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data ->
        Surface(
            shape = snackbarShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shadowElevation = if (liteMode) 0.dp else 4.dp,
            tonalElevation = if (liteMode) 0.dp else 2.dp,
            border = BorderStroke(
                width = 1.dp,
                color = if (liteMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .testTag("expressive_snackbar")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(
                        start = 16.dp,
                        end = if (data.visuals.actionLabel != null || data.visuals.withDismissAction) 4.dp else 16.dp,
                        top = 6.dp,
                        bottom = 6.dp
                    )
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                data.visuals.actionLabel?.let { actionLabel ->
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = { data.performAction() },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (data.visuals.withDismissAction) {
                    IconButton(onClick = { data.dismiss() }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Cerrar aviso",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
