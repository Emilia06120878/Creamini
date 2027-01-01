package com.creamini.core.designsystem.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.HighlightColorKey
import com.creamini.core.model.ThemeMode

/**
 * 16dp rounded card with a softer 0.75dp hairline border, subtle elevation, optional
 * 4dp left accent strip for [colorKey], and tactile press spring micro-interaction.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CreaminiCard(
    modifier: Modifier = Modifier,
    colorKey: CardColorKey = CardColorKey.DEFAULT,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    showAccentStrip: Boolean = colorKey != CardColorKey.DEFAULT,
    containerColor: Color? = null,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    shadowElevation: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val ext = CreaminiThemeTokens.colors
    val marker = ext.cardColors(colorKey)
    val backgroundColor = containerColor ?: marker.tint
    val clickable = onClick != null || onLongClick != null
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (clickable && isPressed) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "creaminiCardPressScale"
    )

    val interactionModifier = if (clickable) {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick
        )
    } else {
        Modifier
    }

    val safeElevation = if (ext.isDark || backgroundColor.alpha < 0.99f) 0.dp else shadowElevation

    Surface(
        modifier = modifier.graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        },
        shape = shape,
        color = backgroundColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = safeElevation,
        border = BorderStroke(0.85.dp, borderColor.copy(alpha = 0.85f))
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .then(interactionModifier)
        ) {
            if (showAccentStrip) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(marker.strip)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(contentPadding),
                        content = content
                    )
                }
            } else {
                Column(
                    modifier = Modifier.padding(contentPadding),
                    content = content
                )
            }
        }
    }
}

/**
 * Authentic Creamini launcher icon drawn in Compose Canvas: vanilla cream squircle with a soft
 * rim, folded-corner note sheet with caramel outline, warm lines, and a 4-point caramel sparkle.
 */
@Composable
fun CreaminiAppIcon(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val px = this.size.minDimension
        val u = px / 108f
        val cornerPx = CornerRadius(25f * u, 25f * u)

        // Rounded squircle canvas & soft rim
        drawRoundRect(
            color = Color(0xFFFAF6F0),
            size = Size(px, px),
            cornerRadius = cornerPx
        )
        drawRoundRect(
            color = Color(0xFFEAE1D5),
            topLeft = Offset(u, u),
            size = Size(px - 2f * u, px - 2f * u),
            cornerRadius = CornerRadius(24f * u, 24f * u),
            style = Stroke(width = 2f * u)
        )

        // Folded-corner note sheet
        val sheet = Path().apply {
            moveTo(31f * u, 26f * u)
            lineTo(65f * u, 26f * u)
            lineTo(77f * u, 38f * u)
            lineTo(77f * u, 82f * u)
            cubicTo(77f * u, 85.3f * u, 74.3f * u, 88f * u, 71f * u, 88f * u)
            lineTo(31f * u, 88f * u)
            cubicTo(27.7f * u, 88f * u, 25f * u, 85.3f * u, 25f * u, 82f * u)
            lineTo(25f * u, 32f * u)
            cubicTo(25f * u, 28.7f * u, 27.7f * u, 26f * u, 31f * u, 26f * u)
            close()
        }
        drawPath(path = sheet, color = Color(0xFFFFFEFA))
        drawPath(
            path = sheet,
            color = Color(0xFFBF7E45),
            style = Stroke(width = 3f * u)
        )

        // Folded corner
        val fold = Path().apply {
            moveTo(65f * u, 26f * u)
            lineTo(65f * u, 38f * u)
            lineTo(77f * u, 38f * u)
            close()
        }
        drawPath(path = fold, color = Color(0xFFF4E2CC))
        drawPath(
            path = fold,
            color = Color(0xFFBF7E45),
            style = Stroke(width = 2.5f * u)
        )

        // Three subtle warm ruled lines
        val lineColor = Color(0xFFD6C5AE)
        drawLine(
            color = lineColor,
            start = Offset(37f * u, 48f * u),
            end = Offset(65f * u, 48f * u),
            strokeWidth = 2.8f * u,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = lineColor,
            start = Offset(37f * u, 59f * u),
            end = Offset(69f * u, 59f * u),
            strokeWidth = 2.8f * u,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = lineColor,
            start = Offset(37f * u, 70f * u),
            end = Offset(55f * u, 70f * u),
            strokeWidth = 2.8f * u,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )

        // Signature 4-point caramel sparkle star
        val star = Path().apply {
            moveTo(67f * u, 64f * u)
            lineTo(69.5f * u, 69.5f * u)
            lineTo(75f * u, 72f * u)
            lineTo(69.5f * u, 74.5f * u)
            lineTo(67f * u, 80f * u)
            lineTo(64.5f * u, 74.5f * u)
            lineTo(59f * u, 72f * u)
            lineTo(64.5f * u, 69.5f * u)
            close()
        }
        drawPath(path = star, color = Color(0xFFBF7E45))
    }
}

/**
 * Dropdown menu offering Cream, Light, Dark and Follow System with circular preview
 * swatches and a checkmark on the active mode.
 */
@Composable
fun ThemeQuickSwitchMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    selectedMode: ThemeMode,
    onModeSelected: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = CreaminiThemeTokens.strings
    val items = listOf(
        Triple(ThemeMode.CREAM, s.themeName(ThemeMode.CREAM), Color(0xFFFAF6F0) to Color(0xFFBF7E45)),
        Triple(ThemeMode.LIGHT, s.themeName(ThemeMode.LIGHT), Color(0xFFF7F8FA) to Color(0xFF4A6FA5)),
        Triple(ThemeMode.DARK, s.themeName(ThemeMode.DARK), Color(0xFF131316) to Color(0xFFDFB16B))
    )

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp
    ) {
        items.forEach { (mode, label, swatchColors) ->
            ThemeMenuItem(
                label = label,
                selected = selectedMode == mode,
                swatchBg = swatchColors.first,
                swatchAccent = swatchColors.second,
                onClick = {
                    onModeSelected(mode)
                    onDismissRequest()
                }
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = s.themeName(ThemeMode.SYSTEM),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selectedMode == ThemeMode.SYSTEM) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    fontWeight = if (selectedMode == ThemeMode.SYSTEM) FontWeight.SemiBold else FontWeight.Normal
                )
            },
            onClick = {
                onModeSelected(ThemeMode.SYSTEM)
                onDismissRequest()
            },
            leadingIcon = {
                FollowSystemSwatch()
            },
            trailingIcon = {
                if (selectedMode == ThemeMode.SYSTEM) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Spacer(modifier = Modifier.width(18.dp))
                }
            },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ThemeMenuItem(
    label: String,
    selected: Boolean,
    swatchBg: Color,
    swatchAccent: Color,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        },
        onClick = onClick,
        leadingIcon = {
            ThemeSwatch(bg = swatchBg, accent = swatchAccent)
        },
        trailingIcon = {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Spacer(modifier = Modifier.width(18.dp))
            }
        },
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    )
}

@Composable
private fun ThemeSwatch(bg: Color, accent: Color) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(accent)
        )
    }
}

@Composable
private fun FollowSystemSwatch() {
    val lightColor = Color(0xFFFAF6F0)
    val darkColor = Color(0xFF131316)
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .border(1.dp, outlineColor, CircleShape)
    ) {
        drawArc(
            color = lightColor,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = true,
            size = Size(size.width, size.height)
        )
        drawArc(
            color = darkColor,
            startAngle = 90f,
            sweepAngle = 180f,
            useCenter = true,
            size = Size(size.width, size.height)
        )
    }
}

/** Seven circular swatches for selecting a [CardColorKey]. */
@Composable
fun CardColorPickerRow(
    selectedKey: CardColorKey,
    onColorSelected: (CardColorKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = CreaminiThemeTokens.colors
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CardColorKey.entries.forEach { key ->
            val selected = key == selectedKey
            val marker = ext.cardColors(key)
            val checkTint = if (marker.strip.luminance() > 0.45f) {
                Color(0xFF2B241B)
            } else {
                Color(0xFFFFFFFF)
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .then(
                        if (selected) {
                            Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(marker.strip)
                    .clickable { onColorSelected(key) }
                    .semantics { contentDescription = "Card color ${key.name}" },
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = checkTint,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

/** Muted pill badge color-coded by AI model family (Gemini, ChatGPT, Claude, DeepSeek, Kimi, Grok, custom). */
@Composable
fun AiModelBadge(
    modelName: String,
    modifier: Modifier = Modifier
) {
    val isDark = CreaminiThemeTokens.colors.isDark
    val normalized = modelName.lowercase()
    val (bg, fg) = when {
        normalized.contains("gemini") -> {
            if (isDark) Color(0xFF23324A) to Color(0xFF93BBF5) else Color(0xFFE8F0FC) to Color(0xFF3B6FB6)
        }

        normalized.contains("chatgpt") || normalized.contains("gpt") || normalized.contains("openai") -> {
            if (isDark) Color(0xFF1B332D) to Color(0xFF74C7B6) else Color(0xFFE5F4EF) to Color(0xFF2E7D6B)
        }

        normalized.contains("claude") || normalized.contains("anthropic") -> {
            if (isDark) Color(0xFF35251D) to Color(0xFFE59872) else Color(0xFFFBECE3) to Color(0xFFB85E38)
        }

        normalized.contains("deepseek") -> {
            if (isDark) Color(0xFF222842) to Color(0xFF8C9EFF) else Color(0xFFEBEEFD) to Color(0xFF4658C8)
        }

        normalized.contains("kimi") || normalized.contains("moonshot") -> {
            if (isDark) Color(0xFF2C2440) to Color(0xFFB79CED) else Color(0xFFF0EBFA) to Color(0xFF7C5CBF)
        }

        normalized.contains("grok") -> {
            if (isDark) Color(0xFF2A2D35) to Color(0xFFCBD5E1) else Color(0xFFECEDF0) to Color(0xFF4A5568)
        }

        else -> {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f) to
                MaterialTheme.colorScheme.onSecondaryContainer
        }
    }

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Text(
                text = modelName.ifBlank { "Other" },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Soft `#tag` chip with optional remove icon and click support. */
@Composable
fun TagChip(
    tag: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    selected: Boolean = false
) {
    val shape = RoundedCornerShape(12.dp)
    val bg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }
    val fg = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val label = "#" + tag.trim().trimStart('#')
    val clickModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(clickModifier)
            .padding(start = 9.dp, end = if (onRemove != null) 4.dp else 9.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (onRemove != null) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove tag",
                tint = fg.copy(alpha = 0.75f),
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onRemove)
                    .padding(3.dp)
            )
        }
    }
}

/** Centered icon badge + title + subtitle + optional primary CTA. */
@Composable
fun CreaminiEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Create,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onActionClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp
                )
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** Lightweight section header with optional trailing action text or custom content. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

/** Warning banner for sync conflict copies, with optional action and dismiss button. */
@Composable
fun ConflictWarningBanner(
    modifier: Modifier = Modifier,
    message: String = "This is a sync conflict copy and may differ from the latest version.",
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    val warning = CreaminiThemeTokens.colors.warning
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(warning.copy(alpha = 0.12f), shape)
            .border(BorderStroke(1.dp, warning.copy(alpha = 0.28f)), shape)
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = warning,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (actionLabel != null && onActionClick != null) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onActionClick)
                        .padding(vertical = 4.dp)
                )
            }
        }
        if (onDismiss != null) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** Theme-consistent confirmation dialog (24dp corners, destructive option). */
@Composable
fun CreaminiConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmText: String = "Confirm",
    dismissText: String = "Cancel",
    isDestructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = confirmText,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = dismissText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    )
}

/**
 * Compact marker-style pill using the effective UI highlight palette ([CreaminiThemeTokens.colors.activeHighlight]):
 * adopts the base theme's native calm accent when highlight-to-app accent sync is OFF, or the user's
 * selected highlight color when sync is ON.
 */
@Composable
fun HighlightedTextBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    val hl = CreaminiThemeTokens.colors.activeHighlight
    Box(
        modifier = modifier
            .background(hl.softBg, RoundedCornerShape(8.dp))
            .border(BorderStroke(0.75.dp, hl.border.copy(alpha = 0.45f)), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = hl.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 6-color highlight palette selector (Cream Yellow [default], Sakura Pink, Crimson Red,
 * Matcha Green, Sky Blue, Lilac Purple) with tactile selected ring and bilingual labels.
 */
@Composable
fun HighlightColorPickerRow(
    selectedKey: HighlightColorKey,
    onColorSelected: (HighlightColorKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CreaminiThemeTokens.colors
    val s = CreaminiThemeTokens.strings
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HighlightColorKey.entries.forEach { key ->
            val palette = colors.highlightPalette(key)
            val selected = key == selectedKey
            val label = s.highlightColorName(key)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onColorSelected(key) }
                    .padding(vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(palette.swatch)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else palette.border.copy(alpha = 0.6f),
                            shape = CircleShape
                        )
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = if (palette.swatch.luminance() > 0.55f) Color(0xFF2B2112) else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) palette.ink else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
