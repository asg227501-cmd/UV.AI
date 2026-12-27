package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun DualAudioLevelMeters(
    micLevel: Float,
    speakerLevel: Float,
    isMuted: Boolean,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        cornerRadius = 18.dp,
        tintAlpha = 0.08f,
        borderAlpha = 0.28f,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LevelMeterPill(
                label = if (isMuted) "MIC MUTED" else "MIC",
                level = if (isMuted) 0f else micLevel,
                icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                active = !isMuted,
                modifier = Modifier.weight(1f)
            )
            LevelMeterPill(
                label = "SPEAKER",
                level = speakerLevel,
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                active = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LevelMeterPill(
    label: String,
    level: Float,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedLevel by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "meter_$label"
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) TextPrimary else TextMuted,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Text(
                text = "${(animatedLevel * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = if (active) TextPrimary else TextMuted
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(Color(0x26FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedLevel.coerceAtLeast(0.03f))
                    .height(5.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (active) listOf(Color(0xFF9A9AA6), Color.White)
                            else listOf(Color(0xFF55555E), Color(0xFF6B6B75))
                        )
                    )
            )
        }
    }
}
