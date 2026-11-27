package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.OrbState
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.ArcGold
import com.example.ui.theme.ObsidianVoid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcReactorOrb(
  orbState: OrbState,
  rmsLevel: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  orbSize: Dp = 176.dp,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "arc_reactor")

  val outerRotation by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis =
                when (orbState) {
                  OrbState.THINKING -> 2400
                  OrbState.LISTENING, OrbState.SPEAKING -> 4800
                  else -> 12000
                },
              easing = LinearEasing,
            )
        ),
      label = "outer_rot",
    )

  val innerRotation by
    infiniteTransition.animateFloat(
      initialValue = 360f,
      targetValue = 0f,
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis =
                when (orbState) {
                  OrbState.THINKING -> 1900
                  OrbState.LISTENING, OrbState.SPEAKING -> 3600
                  else -> 9000
                },
              easing = LinearEasing,
            )
        ),
      label = "inner_rot",
    )

  val pulse by
    infiniteTransition.animateFloat(
      initialValue = 0.88f,
      targetValue = 1.06f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse",
    )

  val smoothRms by
    animateFloatAsState(
      targetValue =
        when (orbState) {
          OrbState.LISTENING -> rmsLevel.coerceIn(0.12f, 1f)
          OrbState.SPEAKING -> 0.55f * pulse
          OrbState.THINKING -> 0.35f * pulse
          OrbState.WAKE_STANDBY -> 0.14f
          OrbState.IDLE -> 0.06f
        },
      animationSpec = tween(durationMillis = 110),
      label = "rms",
    )

  val primaryRingColor =
    when (orbState) {
      OrbState.THINKING -> ArcGold
      else -> ArcCyan
    }

  val secondaryRingColor =
    when (orbState) {
      OrbState.THINKING -> ArcCyanSoft
      else -> ArcCyanSoft
    }

  val accessibilityDesc =
    when (orbState) {
      OrbState.LISTENING -> "Stop listening"
      OrbState.SPEAKING -> "Stop speaking"
      OrbState.THINKING -> "Baby AI is thinking"
      OrbState.WAKE_STANDBY -> "Tap to speak or say Hey Baby"
      OrbState.IDLE -> "Tap to speak to Baby AI"
    }

  Box(
    modifier =
      modifier
        .size(orbSize)
        .semantics { contentDescription = accessibilityDesc }
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          role = Role.Button,
          onClick = onClick,
        ),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(orbSize)) {
      val radius = size.minDimension / 2f
      val center = Offset(size.width / 2f, size.height / 2f)

      // Ambient reactor glow
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                primaryRingColor.copy(alpha = 0.28f + smoothRms * 0.24f),
                primaryRingColor.copy(alpha = 0.08f),
                Color.Transparent,
              ),
            center = center,
            radius = radius * (0.95f + smoothRms * 0.08f),
          ),
        radius = radius,
        center = center,
      )

      // Precision HUD degree ticks
      val tickOuter = radius * 0.94f
      val tickInner = radius * 0.88f
      for (i in 0 until 48) {
        val angleRad = (i * (360f / 48f) + outerRotation * 0.25f) * (PI / 180.0)
        val isMajor = i % 4 == 0
        val startR = if (isMajor) tickInner - 5f else tickInner
        val start =
          Offset(
            x = center.x + (cos(angleRad) * startR).toFloat(),
            y = center.y + (sin(angleRad) * startR).toFloat(),
          )
        val end =
          Offset(
            x = center.x + (cos(angleRad) * tickOuter).toFloat(),
            y = center.y + (sin(angleRad) * tickOuter).toFloat(),
          )
        drawLine(
          color = primaryRingColor.copy(alpha = if (isMajor) 0.72f else 0.28f),
          start = start,
          end = end,
          strokeWidth = if (isMajor) 2.5f else 1.2f,
          cap = StrokeCap.Round,
        )
      }

      // Outer rotating segmented orbital arcs
      val outerArcRadius = radius * 0.80f
      val outerArcSize = Size(outerArcRadius * 2f, outerArcRadius * 2f)
      val outerTopLeft = Offset(center.x - outerArcRadius, center.y - outerArcRadius)
      rotate(degrees = outerRotation, pivot = center) {
        for (i in 0 until 3) {
          drawArc(
            color = primaryRingColor.copy(alpha = 0.88f),
            startAngle = i * 120f + 10f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = outerTopLeft,
            size = outerArcSize,
            style = Stroke(width = 4.5f, cap = StrokeCap.Round),
          )
        }
      }

      // Inner counter-rotating arc ring
      val midArcRadius = radius * 0.65f
      val midArcSize = Size(midArcRadius * 2f, midArcRadius * 2f)
      val midTopLeft = Offset(center.x - midArcRadius, center.y - midArcRadius)
      rotate(degrees = innerRotation, pivot = center) {
        for (i in 0 until 4) {
          drawArc(
            color = secondaryRingColor.copy(alpha = 0.65f),
            startAngle = i * 90f + 12f,
            sweepAngle = 54f,
            useCenter = false,
            topLeft = midTopLeft,
            size = midArcSize,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round),
          )
        }
      }

      // Audio-reactive radial equalizer bars around core
      val barCount = 24
      val baseBarStart = radius * 0.44f
      val maxBarExtend = radius * 0.17f
      for (i in 0 until barCount) {
        val phase = sin((i * 0.7f + outerRotation * 0.08f).toDouble()).toFloat()
        val barLen =
          (maxBarExtend * smoothRms * (0.55f + 0.45f * kotlin.math.abs(phase))).coerceAtLeast(3f)
        val angleRad = (i * (360f / barCount)) * (PI / 180.0)
        val p1 =
          Offset(
            x = center.x + (cos(angleRad) * baseBarStart).toFloat(),
            y = center.y + (sin(angleRad) * baseBarStart).toFloat(),
          )
        val p2 =
          Offset(
            x = center.x + (cos(angleRad) * (baseBarStart + barLen)).toFloat(),
            y = center.y + (sin(angleRad) * (baseBarStart + barLen)).toFloat(),
          )
        drawLine(
          color = primaryRingColor.copy(alpha = 0.85f),
          start = p1,
          end = p2,
          strokeWidth = 3f,
          cap = StrokeCap.Round,
        )
      }

      // Inner glowing core circle
      val coreRadius = radius * (0.37f * (0.96f + smoothRms * 0.08f))
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                primaryRingColor.copy(alpha = 0.95f),
                primaryRingColor.copy(alpha = 0.35f),
                ObsidianVoid,
              ),
            center = center,
            radius = coreRadius,
          ),
        radius = coreRadius,
        center = center,
      )
      drawCircle(
        color = primaryRingColor,
        radius = coreRadius,
        center = center,
        style = Stroke(width = 2.5f),
      )
    }

    val centerIcon =
      when (orbState) {
        OrbState.LISTENING -> Icons.Rounded.GraphicEq
        OrbState.SPEAKING -> Icons.Rounded.Stop
        else -> Icons.Rounded.Mic
      }
    Icon(
      imageVector = centerIcon,
      contentDescription = null,
      tint = ObsidianVoid,
      modifier = Modifier.size(orbSize * 0.22f),
    )
  }
}
