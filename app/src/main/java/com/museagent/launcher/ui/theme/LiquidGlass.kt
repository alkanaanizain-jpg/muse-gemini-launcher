package com.museagent.launcher.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

object MuseColors {
    val DeepSpace = Color(0xFF070B16)
    val MidnightBlue = Color(0xFF0E1730)
    val CyanGlow = Color(0xFF5CE1E6)
    val VioletGlow = Color(0xFF7C5CFF)
    val MintGlow = Color(0xFF4ADE80)
    val TextPrimary = Color(0xFFF4F7FF)
    val TextSecondary = Color(0xFFB7C3DF)
}

@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auroraPhase"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xCC060914),
                        Color(0xE00C1328),
                        Color(0xEA080D1B)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val orb1 = Offset(
                x = w * (0.28f + 0.14f * cos(phase)),
                y = h * (0.26f + 0.08f * sin(phase))
            )
            val orb2 = Offset(
                x = w * (0.74f + 0.12f * sin(phase * 0.8f)),
                y = h * (0.62f + 0.10f * cos(phase * 0.8f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x455CE1E6), Color.Transparent),
                    center = orb1,
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = orb1
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x487C5CFF), Color.Transparent),
                    center = orb2,
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = orb2
            )
        }
        content()
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    tintAlpha: Float = 0.14f,
    content: @Composable BoxScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = tintAlpha + 0.08f),
                        Color.White.copy(alpha = tintAlpha * 0.55f),
                        Color(0xFF1A2540).copy(alpha = 0.42f)
                    )
                ),
                shape = shape
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.45f),
                        Color(0xFF5CE1E6).copy(alpha = 0.25f),
                        Color.White.copy(alpha = 0.12f)
                    )
                ),
                shape = shape
            ),
        content = content
    )
}
