package com.example.ui.components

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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen monochrome Liquid Glass backdrop with slowly drifting frosted light caustics
 * so translucent glass panels visually refract luminous silver and white depth.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "liquidBackdrop")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "causticDrift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF040406))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Top-left liquid pearl highlight
            val c1 = Offset(
                x = w * (0.22f + 0.14f * cos(drift)),
                y = h * (0.14f + 0.06f * sin(drift))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x36FFFFFF), Color(0x12FFFFFF), Color.Transparent),
                    center = c1,
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = c1
            )

            // Center-right liquid mercury ribbon behind orb
            val c2 = Offset(
                x = w * (0.82f - 0.16f * sin(drift * 0.8f)),
                y = h * (0.38f + 0.08f * cos(drift))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x26E4E4EC), Color(0x0BFFFFFF), Color.Transparent),
                    center = c2,
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = c2
            )

            // Bottom subtle frosted horizon glow
            val c3 = Offset(
                x = w * (0.45f + 0.18f * sin(drift * 0.6f)),
                y = h * (0.86f - 0.04f * cos(drift))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x22FFFFFF), Color(0x08FFFFFF), Color.Transparent),
                    center = c3,
                    radius = w * 0.80f
                ),
                radius = w * 0.80f,
                center = c3
            )
        }
        content()
    }
}

/**
 * iPhone-style Liquid Glass container with layered frosted white translucency,
 * diagonal specular edge border, and inner top refraction sheen.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    cornerRadius: Dp = 24.dp,
    tintAlpha: Float = 0.11f,
    borderAlpha: Float = 0.36f,
    strong: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val topFill = Color.White.copy(alpha = if (strong) tintAlpha + 0.10f else tintAlpha + 0.05f)
    val midFill = Color.White.copy(alpha = if (strong) tintAlpha + 0.02f else tintAlpha * 0.65f)
    val botFill = Color.White.copy(alpha = if (strong) tintAlpha + 0.05f else tintAlpha * 0.88f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(topFill, midFill, botFill)
                )
            )
            .drawBehind {
                // Crisp inner top specular meniscus sheen
                val sheenHeight = size.height.coerceAtMost(28.dp.toPx())
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = if (strong) 0.24f else 0.14f), Color.Transparent),
                        startY = 0f,
                        endY = sheenHeight
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                )
            }
            .border(
                width = if (strong) 1.25.dp else 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (strong) 0.68f else borderAlpha + 0.14f),
                        Color.White.copy(alpha = borderAlpha * 0.25f),
                        Color.White.copy(alpha = borderAlpha * 0.15f),
                        Color.White.copy(alpha = if (strong) 0.45f else borderAlpha * 0.78f)
                    ),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                ),
                shape = shape
            ),
        content = content
    )
}
