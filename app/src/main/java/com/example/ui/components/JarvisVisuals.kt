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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisAzure
import com.example.ui.theme.JarvisBorder
import com.example.ui.theme.JarvisCrimson
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.voice.VoiceState
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun JarvisArcOrb(
  voiceState: VoiceState,
  isThinking: Boolean,
  rmsLevel: Float,
  modifier: Modifier = Modifier,
  orbSize: Dp = 128.dp,
) {
  val infinite = rememberInfiniteTransition(label = "jarvis_orb")
  val outerRotation by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = if (isThinking) 2400 else 9000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "outer_rot",
  )
  val innerRotation by infinite.animateFloat(
    initialValue = 360f,
    targetValue = 0f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = if (isThinking) 1800 else 6500, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "inner_rot",
  )
  val pulse by infinite.animateFloat(
    initialValue = 0.88f,
    targetValue = 1.08f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse",
  )

  val smoothRms by animateFloatAsState(
    targetValue = rmsLevel.coerceIn(0f, 1f),
    animationSpec = spring(),
    label = "rms_smooth",
  )

  val activeColor = when {
    voiceState == VoiceState.ERROR -> JarvisCrimson
    isThinking -> JarvisAmber
    voiceState == VoiceState.LISTENING -> JarvisEmerald
    voiceState == VoiceState.SPEAKING -> JarvisCyan
    voiceState == VoiceState.WAKE_STANDBY -> JarvisAzure
    else -> JarvisCyan
  }

  Box(
    modifier = modifier
      .size(orbSize)
      .testTag("jarvis_ai_orb"),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val center = Offset(size.width / 2f, size.height / 2f)
      val baseRadius = size.minDimension * 0.42f
      val dynamicScale = pulse + (smoothRms * 0.14f)

      // Outer ambient glow
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            activeColor.copy(alpha = 0.36f + smoothRms * 0.2f),
            activeColor.copy(alpha = 0.08f),
            Color.Transparent,
          ),
          center = center,
          radius = baseRadius * 1.45f * dynamicScale,
        ),
        radius = baseRadius * 1.45f * dynamicScale,
        center = center,
      )

      // Outer segmented HUD ring
      val outerDiameter = baseRadius * 2.0f
      val outerTopLeft = Offset(center.x - baseRadius, center.y - baseRadius)
      for (i in 0 until 3) {
        drawArc(
          color = activeColor.copy(alpha = 0.85f),
          startAngle = outerRotation + (i * 120f),
          sweepAngle = 78f,
          useCenter = false,
          topLeft = outerTopLeft,
          size = Size(outerDiameter, outerDiameter),
          style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
        )
      }

      // Middle counter-rotating ring
      val midRadius = baseRadius * 0.74f
      val midTopLeft = Offset(center.x - midRadius, center.y - midRadius)
      for (i in 0 until 4) {
        drawArc(
          color = JarvisAzure.copy(alpha = 0.75f),
          startAngle = innerRotation + (i * 90f),
          sweepAngle = 46f,
          useCenter = false,
          topLeft = midTopLeft,
          size = Size(midRadius * 2f, midRadius * 2f),
          style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
        )
      }

      // Inner core sphere
      val coreRadius = baseRadius * 0.44f * (1f + smoothRms * 0.22f)
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            Color.White.copy(alpha = 0.92f),
            activeColor.copy(alpha = 0.85f),
            activeColor.copy(alpha = 0.25f),
          ),
          center = center,
          radius = coreRadius,
        ),
        radius = coreRadius,
        center = center,
      )
    }
  }
}

@Composable
fun VoiceWaveformVisualizer(
  voiceState: VoiceState,
  rmsLevel: Float,
  isThinking: Boolean,
  modifier: Modifier = Modifier,
) {
  val infinite = rememberInfiniteTransition(label = "waveform")
  val phase by infinite.animateFloat(
    initialValue = 0f,
    targetValue = (2f * PI).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "wave_phase",
  )

  val amplitude = when {
    voiceState == VoiceState.LISTENING -> (0.35f + rmsLevel * 0.65f).coerceIn(0.25f, 1f)
    voiceState == VoiceState.SPEAKING -> 0.72f
    isThinking -> 0.48f
    voiceState == VoiceState.WAKE_STANDBY -> 0.22f
    else -> 0.10f
  }

  val barColor = when {
    voiceState == VoiceState.LISTENING -> JarvisEmerald
    isThinking -> JarvisAmber
    voiceState == VoiceState.SPEAKING -> JarvisCyan
    else -> JarvisAzure.copy(alpha = 0.7f)
  }

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(34.dp)
      .testTag("voice_waveform"),
  ) {
    val barCount = 28
    val spacing = size.width / barCount
    val barWidth = (spacing * 0.52f).coerceAtLeast(3.dp.toPx())
    val midY = size.height / 2f

    for (i in 0 until barCount) {
      val normPos = i.toFloat() / barCount.toFloat()
      val envelope = sin(normPos * PI).toFloat().coerceAtLeast(0.15f)
      val wave = ((sin(phase + i * 0.55f) + 1f) / 2f)
      val barH = (size.height * 0.88f * amplitude * envelope * (0.35f + 0.65f * wave))
        .coerceAtLeast(4.dp.toPx())

      val x = i * spacing + (spacing - barWidth) / 2f
      drawRoundRect(
        color = barColor,
        topLeft = Offset(x, midY - barH / 2f),
        size = Size(barWidth, barH),
        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
      )
    }
  }
}

@Composable
fun OfflineStatusPill(
  isDeviceOnline: Boolean,
  modifier: Modifier = Modifier,
) {
  val label = if (isDeviceOnline) "ON-DEVICE • NO CLOUD AI" else "100% OFFLINE • AIR-GAPPED"
  val tint = if (isDeviceOnline) JarvisCyan else JarvisEmerald

  Surface(
    modifier = modifier.testTag("offline_status_pill"),
    shape = CircleShape,
    color = JarvisSurfaceElevated,
    border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = if (isDeviceOnline) Icons.Default.VerifiedUser else Icons.Default.CloudOff,
        contentDescription = "Offline status",
        tint = tint,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = tint,
      )
    }
  }
}

@Composable
fun HudMetricChip(
  label: String,
  value: String,
  accent: Color = JarvisCyan,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = JarvisSurfaceElevated.copy(alpha = 0.88f),
    border = BorderStroke(1.dp, JarvisBorder),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelMedium,
        color = accent,
      )
    }
  }
}
