package com.sudodevos.tinyasr.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudodevos.tinyasr.ui.theme.GlassColors

/**
 * Translucent iOS Liquid Glass card with multi-stop specular catchlight border and internal sheen.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    elevated: Boolean = false,
    tint: Color = Color.Unspecified,
    content: @Composable BoxScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val fillBrush = if (tint != Color.Unspecified) {
        Brush.linearGradient(
            listOf(tint.copy(alpha = 0.24f), tint.copy(alpha = 0.10f))
        )
    } else if (elevated) {
        Brush.linearGradient(
            listOf(
                Color(0x36FFFFFF),
                Color(0x1CFFFFFF),
                Color(0x12FFFFFF)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color(0x26FFFFFF),
                Color(0x12FFFFFF),
                Color(0x0DFFFFFF)
            )
        )
    }
    val borderBrush = Brush.linearGradient(
        listOf(
            GlassColors.GlassBorderBright,
            GlassColors.GlassBorderMid,
            GlassColors.GlassBorderDim,
            Color(0x26FFFFFF)
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 0.9.dp, brush = borderBrush, shape = shape),
        content = content
    )
}

@Composable
fun GlassPill(
    label: String,
    icon: ImageVector? = null,
    selected: Boolean = false,
    accent: Color = GlassColors.AccentCyan,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "pillScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.26f) else GlassColors.GlassFill,
        label = "pillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.72f) else GlassColors.GlassBorderMid,
        label = "pillBorder"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .scale(scale)
            .clip(CircleShape)
            .background(bgColor)
            .border(0.9.dp, borderColor, CircleShape)
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = interaction,
                    indication = null
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                } else Modifier
            )
            .padding(horizontal = 13.dp, vertical = 7.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else GlassColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) GlassColors.TextPrimary else GlassColors.TextSecondary,
            maxLines = 1
        )
    }
}

/**
 * Animated 32-bar liquid audio waveform driven by live microphone RMS amplitudes.
 */
@Composable
fun GlassWaveform(
    amplitudes: List<Float>,
    isRecording: Boolean,
    accent: Color = GlassColors.AccentCyan,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.height(44.dp)) {
        val barCount = amplitudes.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val totalGaps = gap * (barCount - 1)
        val barWidth = ((size.width - totalGaps) / barCount).coerceAtLeast(2.dp.toPx())
        val midY = size.height / 2f

        for (i in 0 until barCount) {
            val raw = amplitudes.getOrElse(i) { 0.08f }
            val minH = 4.dp.toPx()
            val barH = if (isRecording) {
                (minH + raw * (size.height - minH)).coerceAtMost(size.height)
            } else {
                minH + (i % 3) * 2.dp.toPx()
            }
            val x = i * (barWidth + gap)
            val top = midY - barH / 2f
            val alpha = if (isRecording) (0.45f + raw * 0.55f).coerceIn(0.4f, 1f) else 0.28f

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(accent.copy(alpha = alpha), GlassColors.AuroraViolet.copy(alpha = alpha * 0.85f)),
                    startY = top,
                    endY = top + barH
                ),
                topLeft = Offset(x, top),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

data class NavTabItem(
    val id: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Floating iOS-style Liquid Glass pill bottom navigation bar.
 */
@Composable
fun FloatingGlassNavBar(
    items: List<NavTabItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    GlassCard(
        cornerRadius = 36.dp,
        elevated = true,
        modifier = modifier
            .shadow(20.dp, RoundedCornerShape(36.dp), ambientColor = Color.Black.copy(alpha = 0.5f))
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            items.forEach { item ->
                val isSelected = item.id == selectedId
                val bgAlpha by animateFloatAsState(if (isSelected) 0.24f else 0f, label = "tabBg")
                val padH by animateDpAsState(if (isSelected) 12.dp else 8.dp, label = "tabPad")
                val tint by animateColorAsState(
                    if (isSelected) GlassColors.AccentCyan else GlassColors.TextSecondary,
                    label = "tabTint"
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = bgAlpha))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(item.id)
                        }
                        .padding(horizontal = padH, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                        if (isSelected) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = item.label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GlassColors.TextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
