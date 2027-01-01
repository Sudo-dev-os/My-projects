package com.sudodevos.tinyasr.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object GlassColors {
    val DeepSpace = Color(0xFF050712)
    val AuroraIndigo = Color(0xFF3B4CCA)
    val AuroraCyan = Color(0xFF06B6D4)
    val AuroraViolet = Color(0xFF7C3AED)
    val AuroraEmerald = Color(0xFF10B981)
    val GlassFill = Color(0x1CFFFFFF)
    val GlassFillElevated = Color(0x28FFFFFF)
    val GlassFillSubtle = Color(0x12FFFFFF)
    val GlassBorderBright = Color(0x55FFFFFF)
    val GlassBorderMid = Color(0x24FFFFFF)
    val GlassBorderDim = Color(0x0DFFFFFF)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xB8CBD5E1)
    val TextTertiary = Color(0x7894A3B8)
    val AccentCyan = Color(0xFF38BDF8)
    val AccentMint = Color(0xFF34D399)
    val AccentCoral = Color(0xFFFB7185)
    val AccentAmber = Color(0xFFFBBF24)
}

private val GlassDarkScheme = darkColorScheme(
    primary = GlassColors.AccentCyan,
    onPrimary = Color(0xFF04131E),
    secondary = GlassColors.AuroraViolet,
    onSecondary = Color.White,
    tertiary = GlassColors.AccentMint,
    background = GlassColors.DeepSpace,
    surface = Color(0xFF0B1020),
    onBackground = GlassColors.TextPrimary,
    onSurface = GlassColors.TextPrimary,
    onSurfaceVariant = GlassColors.TextSecondary,
    error = GlassColors.AccentCoral
)

private val GlassTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.6).sp,
        color = GlassColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
        color = GlassColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.1).sp,
        color = GlassColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontSize = 17.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Normal,
        color = GlassColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = GlassColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
        color = GlassColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.3.sp,
        color = GlassColors.TextTertiary
    )
)

@Composable
fun TinyAsrGlassTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GlassDarkScheme,
        typography = GlassTypography,
        content = content
    )
}

/**
 * Animated ambient Aurora mesh gradient that breathes gently behind all translucent Liquid Glass cards.
 */
@Composable
fun AuroraGlassBackdrop(
    isActivePulse: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActivePulse) 7000 else 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auroraPhase"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GlassColors.DeepSpace)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val orb1 = Offset(w * (0.22f + 0.14f * cos(phase)), h * (0.18f + 0.08f * sin(phase)))
            val orb2 = Offset(w * (0.82f + 0.12f * sin(phase * 0.8f)), h * (0.28f + 0.10f * cos(phase)))
            val orb3 = Offset(w * (0.38f + 0.16f * sin(phase * 1.1f)), h * (0.78f + 0.08f * cos(phase * 0.9f)))
            val orb4 = Offset(w * (0.80f + 0.10f * cos(phase * 0.7f)), h * (0.85f + 0.06f * sin(phase)))

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GlassColors.AuroraIndigo.copy(alpha = if (isActivePulse) 0.48f else 0.34f),
                        Color.Transparent
                    ),
                    center = orb1,
                    radius = w * 0.85f
                ),
                center = orb1,
                radius = w * 0.85f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GlassColors.AuroraCyan.copy(alpha = if (isActivePulse) 0.42f else 0.26f),
                        Color.Transparent
                    ),
                    center = orb2,
                    radius = w * 0.78f
                ),
                center = orb2,
                radius = w * 0.78f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GlassColors.AuroraViolet.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = orb3,
                    radius = w * 0.82f
                ),
                center = orb3,
                radius = w * 0.82f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GlassColors.AuroraEmerald.copy(alpha = if (isActivePulse) 0.30f else 0.16f),
                        Color.Transparent
                    ),
                    center = orb4,
                    radius = w * 0.65f
                ),
                center = orb4,
                radius = w * 0.65f
            )
        }
        content()
    }
}
