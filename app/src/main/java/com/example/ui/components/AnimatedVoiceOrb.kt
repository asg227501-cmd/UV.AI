package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.EmotionMode
import com.example.data.OrbState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure monochrome Black & White iPhone Liquid Glass voice orb.
 * Adapts motion rhythm & ring geometry to both OrbState and EmotionMode.
 */
@Composable
fun AnimatedVoiceOrb(
    orbState: OrbState,
    emotionMode: EmotionMode = EmotionMode.NORMAL,
    micLevel: Float,
    speakerLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 188.dp
) {
    val audioEnergy = when (orbState) {
        OrbState.SPEAKING -> speakerLevel
        OrbState.LISTENING -> micLevel
        OrbState.CONNECTING -> 0.42f
        OrbState.IDLE -> 0f
    }
    val smoothEnergy by animateFloatAsState(
        targetValue = audioEnergy,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 320f),
        label = "audioEnergy"
    )

    val speedFactor = when (emotionMode) {
        EmotionMode.ANGRY -> 0.48f
        EmotionMode.FUNNY -> 0.65f
        EmotionMode.GIRLFRIEND -> 1.25f
        EmotionMode.NORMAL -> 1.0f
    }

    val infiniteTransition = rememberInfiniteTransition(label = "liquidOrbLoop")
    val spinFast by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (when (orbState) {
                    OrbState.CONNECTING -> 2000
                    OrbState.SPEAKING -> 3400
                    OrbState.LISTENING -> 5200
                    OrbState.IDLE -> 10500
                } * speedFactor).toInt().coerceAtLeast(1100),
                easing = LinearEasing
            )
        ),
        label = "spinFast"
    )
    val spinReverse by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (13000 * speedFactor).toInt().coerceAtLeast(3500), easing = LinearEasing)
        ),
        label = "spinReverse"
    )
    val breath by infiniteTransition.animateFloat(
        initialValue = if (emotionMode == EmotionMode.ANGRY) 0.91f else 0.95f,
        targetValue = if (emotionMode == EmotionMode.GIRLFRIEND) 1.08f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (when (orbState) {
                    OrbState.IDLE -> 2600
                    OrbState.CONNECTING -> 850
                    OrbState.LISTENING -> 1300
                    OrbState.SPEAKING -> 650
                } * speedFactor).toInt().coerceAtLeast(320),
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    val cdText = stringResource(R.string.cd_orb)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .testTag("voice_orb_button")
            .semantics { contentDescription = cdText }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = (this.size.minDimension / 2f) * 0.62f
            val dynamicScale = breath + (smoothEnergy * 0.17f)
            val coreRadius = baseRadius * 0.67f * dynamicScale

            // 1. Monochrome white liquid halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.28f + smoothEnergy * 0.28f),
                        Color(0xFFC8C8D4).copy(alpha = 0.12f + smoothEnergy * 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * (1.62f + smoothEnergy * 0.25f)
                ),
                radius = baseRadius * (1.62f + smoothEnergy * 0.25f),
                center = center
            )

            // 2. Reactive crystal shockwave ring
            if (orbState == OrbState.LISTENING || orbState == OrbState.SPEAKING) {
                val pulseRadius = baseRadius * (1.07f + smoothEnergy * 0.34f)
                drawCircle(
                    color = Color.White.copy(alpha = (0.28f + smoothEnergy * 0.50f).coerceAtMost(0.85f)),
                    radius = pulseRadius,
                    center = center,
                    style = Stroke(width = (1.5.dp.toPx() + smoothEnergy * 2.5.dp.toPx()))
                )
            }

            // 3. Connecting silver sweep arc
            if (orbState == OrbState.CONNECTING) {
                val arcRadius = baseRadius * 1.18f
                rotate(degrees = spinFast, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(Color.Transparent, Color.White, Color(0xFF9A9AA6), Color.Transparent),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 260f,
                        useCenter = false,
                        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // 4. Sculpted monochrome liquid glass orbital ribbons
            val ringTilt = if (emotionMode == EmotionMode.ANGRY) 28f else 0f
            rotate(degrees = spinFast * 0.45f + ringTilt, pivot = center) {
                val rx = baseRadius * (1.14f + smoothEnergy * 0.12f)
                val ry = baseRadius * 0.48f
                drawOval(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.88f),
                            Color.White.copy(alpha = 0.18f),
                            Color.White.copy(alpha = 0.55f)
                        ),
                        start = Offset(center.x - rx, center.y),
                        end = Offset(center.x + rx, center.y)
                    ),
                    topLeft = Offset(center.x - rx, center.y - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            rotate(degrees = spinReverse * 0.6f + 62f, pivot = center) {
                val rx = baseRadius * (1.03f + smoothEnergy * 0.10f)
                val ry = baseRadius * 0.41f
                drawOval(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.72f),
                            Color(0xFF8C8C96).copy(alpha = 0.20f),
                            Color.White.copy(alpha = 0.48f)
                        ),
                        start = Offset(center.x, center.y - ry),
                        end = Offset(center.x, center.y + ry)
                    ),
                    topLeft = Offset(center.x - rx, center.y - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            // Third subtle ribbon for extra glass richness
            rotate(degrees = spinFast * 0.28f - 48f, pivot = center) {
                val rx = baseRadius * 1.22f
                val ry = baseRadius * 0.34f
                drawOval(
                    color = Color.White.copy(alpha = 0.20f),
                    topLeft = Offset(center.x - rx, center.y - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // 5. Inner 3D Liquid Mercury / Frosted Crystal sphere
            val lightPos = Offset(center.x - coreRadius * 0.35f, center.y - coreRadius * 0.36f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFDADAE2),
                        Color(0xFF4C4C56),
                        Color(0xFF0A0A0D)
                    ),
                    center = lightPos,
                    radius = coreRadius * 1.48f
                ),
                radius = coreRadius,
                center = center
            )

            // 6. Bottom-right glass caustic bounce reflection
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.36f), Color.Transparent),
                    center = Offset(center.x + coreRadius * 0.34f, center.y + coreRadius * 0.38f),
                    radius = coreRadius * 0.55f
                ),
                radius = coreRadius * 0.52f,
                center = Offset(center.x + coreRadius * 0.34f, center.y + coreRadius * 0.38f)
            )

            // 7. Razor-sharp specular rim
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        Color.White.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.65f)
                    ),
                    start = Offset(center.x - coreRadius, center.y - coreRadius),
                    end = Offset(center.x + coreRadius, center.y + coreRadius)
                ),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 1.8.dp.toPx())
            )

            // 8. Top glossy crescent sheen
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(center.x - coreRadius * 0.32f, center.y - coreRadius * 0.34f),
                    radius = coreRadius * 0.36f
                ),
                radius = coreRadius * 0.36f,
                center = Offset(center.x - coreRadius * 0.32f, center.y - coreRadius * 0.34f)
            )

            // 9. Orbiting silver droplets
            val angle1 = spinFast * PI / 180.0
            val sat1 = Offset(
                center.x + (cos(angle1) * baseRadius * 1.14f).toFloat(),
                center.y + (sin(angle1) * baseRadius * 0.48f).toFloat()
            )
            drawCircle(color = Color.White, radius = 3.dp.toPx(), center = sat1)
            drawCircle(color = Color.White.copy(alpha = 0.40f), radius = 6.5.dp.toPx(), center = sat1)
        }
    }
}
