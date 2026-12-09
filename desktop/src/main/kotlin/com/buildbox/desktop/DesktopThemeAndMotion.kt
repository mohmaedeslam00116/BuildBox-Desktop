package com.buildbox.desktop

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val BrandGradient = Brush.linearGradient(
    colors = listOf(DesktopColors.BrandIndigo, DesktopColors.BrandTeal)
)

fun loadBuildBoxLogo(): ImageBitmap? {
    return try {
        Thread.currentThread().contextClassLoader
            ?.getResourceAsStream("buildbox_logo.png")
            ?.use { loadImageBitmap(it) }
    } catch (_: Exception) {
        null
    }
}

@Composable
fun AmbientGlowBackground(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DesktopColors.Background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DesktopColors.BrandIndigo.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.12f),
                    radius = size.maxDimension * 0.45f
                ),
                center = Offset(size.width * 0.85f, size.height * 0.12f),
                radius = size.maxDimension * 0.45f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DesktopColors.BrandTeal.copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.88f),
                    radius = size.maxDimension * 0.42f
                ),
                center = Offset(size.width * 0.15f, size.height * 0.88f),
                radius = size.maxDimension * 0.42f
            )
        }
        content()
    }
}

@Composable
fun BuildBoxLogoTile(size: Dp = 44.dp, cornerRadius: Dp = 12.dp) {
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
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .background(BrandGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.RocketLaunch, contentDescription = "BuildBox", tint = Color.White)
        }
    }
}

@Composable
fun AnimatedGradientButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val isHovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isHovered) 1.015f else 1f,
        animationSpec = tween(150, easing = FastOutSlowInEasing)
    )

    Box(
        modifier = modifier
            .scale(scale)
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                brush = if (enabled) BrandGradient else Brush.linearGradient(
                    listOf(DesktopColors.SurfaceVariant, DesktopColors.SurfaceVariant)
                )
            )
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .hoverable(interaction)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (enabled) Color.White else DesktopColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                color = if (enabled) Color.White else DesktopColors.TextSecondary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
fun AnimatedBuildBoxCard(
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val isHovered by interaction.collectIsHoveredAsState()

    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> DesktopColors.BrandIndigoLight
            isHovered && onClick != null -> DesktopColors.BrandIndigoLight.copy(alpha = 0.45f)
            else -> DesktopColors.Border
        },
        animationSpec = tween(150)
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            selected -> DesktopColors.PrimaryContainer.copy(alpha = 0.65f)
            isHovered && onClick != null -> DesktopColors.SurfaceVariant.copy(alpha = 0.72f)
            else -> DesktopColors.Surface
        },
        animationSpec = tween(150)
    )

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.pointerHoverIcon(PointerIcon.Hand).hoverable(interaction).clickable(onClick = onClick) else Modifier),
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        content = { Column(content = content) }
    )
}

@Composable
fun PulsingStatusDot(color: Color, size: Dp = 8.dp) {
    val infinite = rememberInfiniteTransition()
    val alpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    val scale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size * 1.8f)) {
        Box(
            modifier = Modifier
                .size(size)
                .scale(scale)
                .clip(CircleShape)
                .background(color.copy(alpha = alpha * 0.45f))
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun AnimatedShimmerProgressBar(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(350, easing = FastOutSlowInEasing)
    )
    val infinite = rememberInfiniteTransition()
    val shimmerOffset by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(DesktopColors.SurfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animProgress)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            DesktopColors.BrandIndigo,
                            DesktopColors.BrandTeal,
                            DesktopColors.BrandTealLight.copy(alpha = 0.7f + 0.3f * shimmerOffset)
                        )
                    )
                )
        )
    }
}

@Composable
fun SkeletonListPlaceholder(count: Int = 4) {
    val infinite = rememberInfiniteTransition()
    val alpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(count) {
            Surface(
                color = DesktopColors.Surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DesktopColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.38f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(DesktopColors.SurfaceVariant.copy(alpha = alpha))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(DesktopColors.SurfaceVariant.copy(alpha = alpha * 0.75f))
                    )
                }
            }
        }
    }
}

@Composable
fun ToastHostOverlay(
    toasts: List<ToastMessage>,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.End
    ) {
        toasts.forEach { toast ->
            val (bg, border, icon, iconTint) = when (toast.type) {
                ToastType.SUCCESS -> Quad(
                    DesktopColors.SuccessContainer,
                    DesktopColors.SuccessGreen.copy(alpha = 0.45f),
                    Icons.Default.CheckCircle,
                    DesktopColors.SuccessGreen
                )
                ToastType.ERROR -> Quad(
                    DesktopColors.ErrorContainer,
                    DesktopColors.ErrorRed.copy(alpha = 0.45f),
                    Icons.Default.Error,
                    DesktopColors.ErrorRed
                )
                ToastType.INFO -> Quad(
                    DesktopColors.PrimaryContainer,
                    DesktopColors.BrandIndigoLight.copy(alpha = 0.45f),
                    Icons.Default.Info,
                    DesktopColors.BrandIndigoLight
                )
            }

            Surface(
                color = bg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, border),
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
                    Text(toast.text, color = DesktopColors.TextPrimary, fontSize = 13.sp)
                    IconButton(
                        onClick = { onDismiss(toast.id) },
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = DesktopColors.TextSecondary, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)


@Composable
fun desktopScrollbarStyle(): ScrollbarStyle {
    return ScrollbarStyle(
        minimalHeight = 28.dp,
        thickness = 8.dp,
        shape = RoundedCornerShape(4.dp),
        hoverDurationMillis = 300,
        unhoverColor = DesktopColors.Border.copy(alpha = 0.85f),
        hoverColor = DesktopColors.BrandIndigoLight
    )
}

@Composable
fun DesktopTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        readOnly = readOnly,
        singleLine = singleLine,
        label = { Text(label, fontSize = 12.sp) },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = DesktopColors.Background,
            unfocusedContainerColor = DesktopColors.Background.copy(alpha = 0.85f),
            focusedBorderColor = DesktopColors.BrandIndigoLight,
            unfocusedBorderColor = DesktopColors.Border,
            focusedLabelColor = DesktopColors.BrandIndigoLight,
            unfocusedLabelColor = DesktopColors.TextSecondary,
            focusedTextColor = DesktopColors.TextPrimary,
            unfocusedTextColor = DesktopColors.TextPrimary,
            cursorColor = DesktopColors.BrandTealLight
        ),
        modifier = modifier
    )
}

@Composable
fun DesktopOutlinedButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, DesktopColors.Border),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = DesktopColors.SurfaceVariant.copy(alpha = 0.55f),
            contentColor = DesktopColors.TextPrimary
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        modifier = modifier.height(44.dp).pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = DesktopColors.BrandTealLight)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
