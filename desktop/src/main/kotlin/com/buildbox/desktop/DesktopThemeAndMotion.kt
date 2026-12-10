package com.buildbox.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun loadBuildBoxLogo(): ImageBitmap? {
    return try {
        Thread.currentThread().contextClassLoader
            ?.getResourceAsStream("buildbox_logo.png")
            ?.use { loadImageBitmap(it) }
    } catch (_: Exception) {
        null
    }
}

/**
 * Sharp Obsidian canvas (no decorative gradients or neon blobs).
 */
@Composable
fun AmbientGlowBackground(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DesktopColors.Background)
    ) {
        content()
    }
}

/**
 * Compact square `B` monogram badge or app logo tile matching Obsidian titlebar/sidebar.
 */
@Composable
fun BuildBoxLogoTile(size: Dp = 20.dp, cornerRadius: Dp = 4.dp, useMonogram: Boolean = true) {
    if (useMonogram) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .background(DesktopColors.Primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "B",
                color = DesktopColors.OnPrimary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.54f).sp
            )
        }
    } else {
        val logo = remember { loadBuildBoxLogo() }
        if (logo != null) {
            Image(
                bitmap = logo,
                contentDescription = "BuildBox",
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(cornerRadius))
            )
        } else {
            BuildBoxLogoTile(size = size, cornerRadius = cornerRadius, useMonogram = true)
        }
    }
}

/**
 * Crisp off-white primary CTA (`#F4F4F5` on `#09090B`) with 120ms hover transition.
 */
@Composable
fun AnimatedGradientButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 36.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val isHovered by interaction.collectIsHoveredAsState()
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> DesktopColors.SurfaceVariant
            isHovered -> Color(0xFFE4E4E7)
            else -> DesktopColors.Primary
        },
        animationSpec = tween(120, easing = FastOutSlowInEasing)
    )

    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .then(
                if (!enabled) Modifier.border(1.dp, DesktopColors.Border, RoundedCornerShape(10.dp))
                else Modifier
            )
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .hoverable(interaction)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (enabled) DesktopColors.OnPrimary else DesktopColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = text,
                color = if (enabled) DesktopColors.OnPrimary else DesktopColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }
    }
}

/**
 * Flat Obsidian panel/card with 1px `#242429` border and 8dp sharp geometry.
 */
@Composable
fun AnimatedBuildBoxCard(
    selected: Boolean = false,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val isHovered by interaction.collectIsHoveredAsState()

    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> DesktopColors.SelectedCardBorder
            isHovered && onClick != null -> DesktopColors.TextSecondary.copy(alpha = 0.35f)
            else -> DesktopColors.Border
        },
        animationSpec = tween(140)
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            selected -> DesktopColors.SelectedCardBg
            isHovered && onClick != null -> DesktopColors.SurfaceVariant.copy(alpha = 0.7f)
            else -> DesktopColors.Surface
        },
        animationSpec = tween(140)
    )

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .then(
                if (onClick != null)
                    Modifier.pointerHoverIcon(PointerIcon.Hand).hoverable(interaction).clickable(onClick = onClick)
                else Modifier
            ),
        color = containerColor,
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(1.dp, borderColor),
        content = { Column(content = content) }
    )
}

@Composable
fun PulsingStatusDot(color: Color, size: Dp = 6.dp) {
    val infinite = rememberInfiniteTransition()
    val alpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = alpha))
    )
}

@Composable
fun AnimatedShimmerProgressBar(
    progress: Float,
    color: Color = DesktopColors.BrandIndigoLight,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(250, easing = FastOutSlowInEasing)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(DesktopColors.SurfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animProgress)
                .clip(RoundedCornerShape(999.dp))
                .background(color)
        )
    }
}

@Composable
fun SkeletonListPlaceholder(count: Int = 4) {
    val infinite = rememberInfiniteTransition()
    val alpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) {
            Surface(
                color = DesktopColors.Surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, DesktopColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.35f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(DesktopColors.SurfaceVariant.copy(alpha = alpha))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(DesktopColors.SurfaceVariant.copy(alpha = alpha * 0.75f))
                    )
                }
            }
        }
    }
}

/**
 * Obsidian Toast Stack (Screen 7) with right semantic accent border.
 */
@Composable
fun ToastHostOverlay(
    toasts: List<ToastMessage>,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(start = 16.dp, end = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.End
    ) {
        toasts.forEach { toast ->
            val accentColor = when (toast.type) {
                ToastType.SUCCESS -> DesktopColors.SuccessGreen
                ToastType.ERROR -> DesktopColors.ErrorRed
                ToastType.INFO -> DesktopColors.BrandIndigoLight
            }

            Surface(
                color = DesktopColors.Surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, DesktopColors.Border),
                shadowElevation = 12.dp
            ) {
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(accentColor)
                    )
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Text(toast.text, color = DesktopColors.TextPrimary, fontSize = 12.5.sp)
                        Text(
                            text = "إغلاق",
                            color = DesktopColors.TextSecondary,
                            fontSize = 11.5.sp,
                            modifier = Modifier
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable { onDismiss(toast.id) }
                                .padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun desktopScrollbarStyle(): ScrollbarStyle {
    return ScrollbarStyle(
        minimalHeight = 28.dp,
        thickness = 6.dp,
        shape = RoundedCornerShape(3.dp),
        hoverDurationMillis = 200,
        unhoverColor = DesktopColors.Border,
        hoverColor = DesktopColors.TextSecondary
    )
}

/**
 * Compact 34dp–38dp IDE-style input field with 4dp sharp corners.
 */
@Composable
fun DesktopTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    monospace: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        readOnly = readOnly,
        singleLine = singleLine,
        textStyle = TextStyle(
            fontSize = 12.5.sp,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            color = DesktopColors.TextPrimary
        ),
        label = { Text(label, fontSize = 11.5.sp) },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(4.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = DesktopColors.Background,
            unfocusedContainerColor = DesktopColors.Background,
            focusedBorderColor = DesktopColors.BrandIndigoLight,
            unfocusedBorderColor = DesktopColors.Border,
            focusedLabelColor = DesktopColors.BrandIndigoLight,
            unfocusedLabelColor = DesktopColors.TextSecondary,
            focusedTextColor = DesktopColors.TextPrimary,
            unfocusedTextColor = DesktopColors.TextPrimary,
            cursorColor = DesktopColors.BrandIndigoLight
        ),
        modifier = modifier
    )
}

@Composable
fun DesktopOutlinedButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 32.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val isHovered by interaction.collectIsHoveredAsState()
    val borderColor by animateColorAsState(
        if (enabled && isHovered) DesktopColors.TextSecondary.copy(alpha = 0.45f) else DesktopColors.Border,
        tween(120)
    )
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = DesktopColors.SurfaceVariant,
            contentColor = DesktopColors.TextPrimary,
            disabledContainerColor = DesktopColors.SurfaceVariant.copy(alpha = 0.5f),
            disabledContentColor = DesktopColors.TextSecondary
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        modifier = modifier
            .height(height)
            .hoverable(interaction)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = if (enabled) DesktopColors.TextSecondary else DesktopColors.TextMuted
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun DesktopKbdBadge(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = DesktopColors.SurfaceVariant,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, DesktopColors.Border),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = DesktopColors.TextSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
fun DesktopToolbarHeader(
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    badgeColor: Color = DesktopColors.TextSecondary,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(DesktopColors.Surface.copy(alpha = 0.65f))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Text(
                text = title,
                color = DesktopColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            if (!subtitle.isNullOrBlank()) {
                Text("|", color = DesktopColors.Border, fontSize = 13.sp)
                Text(
                    text = subtitle,
                    color = DesktopColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    color = DesktopColors.SurfaceVariant,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, DesktopColors.Border)
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = actions
        )
    }
}


@Composable
fun QrCodeView(
    url: String,
    size: Dp = 136.dp,
    modifier: Modifier = Modifier
) {
    val matrix = remember(url) { QrCodeGenerator.encode(url) }
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DesktopColors.Border),
        modifier = modifier.size(size)
    ) {
        if (matrix == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("URL طويل", color = Color.Black, fontSize = 11.sp)
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                val cell = this.size.minDimension / matrix.size.toFloat()
                for (y in 0 until matrix.size) {
                    for (x in 0 until matrix.size) {
                        if (matrix.get(x, y)) {
                            drawRect(
                                color = Color(0xFF09090B),
                                topLeft = Offset(x * cell, y * cell),
                                size = Size(cell + 0.4f, cell + 0.4f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun <T> AntigravitySegmentedPill(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = DesktopColors.Background,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, DesktopColors.Border),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { (value, label) ->
                val active = value == selected
                Surface(
                    color = if (active) DesktopColors.SurfaceVariant else Color.Transparent,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable { onSelect(value) }
                ) {
                    Text(
                        text = label,
                        color = if (active) DesktopColors.TextPrimary else DesktopColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
