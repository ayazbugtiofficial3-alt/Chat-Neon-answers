package com.example.ui.camera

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

// LOCKED LIVE CAMERA FEATURE: Colorful fluid neon wave overlay for live audio + video streaming

@Composable
fun LiveFluidWaveOverlay(
    isSpeaking: Boolean,
    isListening: Boolean,
    isAnalyzing: Boolean,
    audioRmsLevel: Float,
    modifier: Modifier = Modifier
) {
    val targetEnergy = when {
        isSpeaking -> 0.96f
        isAnalyzing -> 0.72f
        isListening -> (0.45f + audioRmsLevel * 0.65f).coerceIn(0.45f, 1.15f)
        else -> 0.34f
    }

    val smoothEnergy by animateFloatAsState(
        targetValue = targetEnergy,
        animationSpec = spring(stiffness = 240f, dampingRatio = 0.74f),
        label = "waveEnergy"
    )

    val transition = rememberInfiniteTransition(label = "liveCameraWave")
    val primaryPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "primaryWavePhase"
    )
    val secondaryPhase by transition.animateFloat(
        initialValue = (2f * PI).toFloat(),
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "secondaryWavePhase"
    )
    val glowBreath by transition.animateFloat(
        initialValue = 0.80f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowBreath"
    )

    val rainbowBrushColors = listOf(
        Color(0xFF06B6D4), // Neon Cyan
        Color(0xFF3B82F6), // Electric Blue
        Color(0xFFA855F7), // Vivid Purple
        Color(0xFFEC4899), // Hot Pink
        Color(0xFFF59E0B), // Warm Amber
        Color(0xFF10B981)  // Emerald
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(175.dp)
            .testTag("live_camera_wave_animation")
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val baselineY = h * 0.54f
        val maxAmp = h * 0.28f * smoothEnergy * glowBreath
        val steps = 64

        // Layer 1: Wide glowing emerald-cyan-blue ribbon (pure transparent overlay, no blocky rects)
        drawWaveRibbon(
            width = w,
            height = h,
            baselineY = baselineY + 6f,
            amplitude = maxAmp * 0.86f,
            frequency = 2.1f,
            phase = primaryPhase * 0.9f,
            steps = steps,
            strokeWidth = 6.dp.toPx(),
            fillAlpha = 0.08f * smoothEnergy,
            strokeAlpha = 0.78f,
            colors = listOf(
                Color(0xFF10B981),
                Color(0xFF06B6D4),
                Color(0xFF3B82F6),
                Color(0xFFA855F7)
            )
        )

        // Layer 2: Deep purple-pink counter-wave
        drawWaveRibbon(
            width = w,
            height = h,
            baselineY = baselineY,
            amplitude = maxAmp * 0.96f,
            frequency = 2.7f,
            phase = secondaryPhase,
            steps = steps,
            strokeWidth = 5.dp.toPx(),
            fillAlpha = 0.07f * smoothEnergy,
            strokeAlpha = 0.85f,
            colors = listOf(
                Color(0xFFEC4899),
                Color(0xFFA855F7),
                Color(0xFF3B82F6),
                Color(0xFF06B6D4)
            )
        )

        // Layer 3: Full-spectrum vibrant foreground wave
        drawWaveRibbon(
            width = w,
            height = h,
            baselineY = baselineY - 3f,
            amplitude = maxAmp,
            frequency = 1.85f,
            phase = primaryPhase * 1.25f,
            steps = steps,
            strokeWidth = 4.dp.toPx(),
            fillAlpha = 0.10f * smoothEnergy,
            strokeAlpha = 0.96f,
            colors = rainbowBrushColors
        )

        // Layer 4: Crisp luminous white/cyan highlight crest
        val highlightPath = Path()
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val x = t * w
            val envelope = sin(t * PI).toFloat()
            val y = (baselineY - 3f) +
                sin(t * 2f * PI.toFloat() * 1.85f + primaryPhase * 1.25f) * maxAmp * envelope +
                sin(t * 2f * PI.toFloat() * 3.6f - secondaryPhase) * (maxAmp * 0.25f) * envelope
            if (i == 0) highlightPath.moveTo(x, y) else highlightPath.lineTo(x, y)
        }
        drawPath(
            path = highlightPath,
            brush = Brush.horizontalGradient(
                listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.88f),
                    Color(0xFF67E8F9).copy(alpha = 0.92f),
                    Color.White.copy(alpha = 0.88f),
                    Color.Transparent
                )
            ),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWaveRibbon(
    width: Float,
    height: Float,
    baselineY: Float,
    amplitude: Float,
    frequency: Float,
    phase: Float,
    steps: Int,
    strokeWidth: Float,
    fillAlpha: Float,
    strokeAlpha: Float,
    colors: List<Color>
) {
    val linePath = Path()
    val fillPath = Path()
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val x = t * width
        val envelope = sin(t * PI).toFloat()
        val y = baselineY +
            sin(t * 2f * PI.toFloat() * frequency + phase) * amplitude * envelope +
            sin(t * 2f * PI.toFloat() * (frequency * 1.9f) - phase * 0.6f) * (amplitude * 0.28f) * envelope

        if (i == 0) {
            linePath.moveTo(x, y)
            fillPath.moveTo(x, height)
            fillPath.lineTo(x, y)
        } else {
            linePath.lineTo(x, y)
            fillPath.lineTo(x, y)
        }
    }
    fillPath.lineTo(width, height)
    fillPath.close()

    drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
            listOf(
                colors.first().copy(alpha = fillAlpha),
                Color.Transparent
            )
        )
    )
    drawPath(
        path = linePath,
        brush = Brush.horizontalGradient(colors.map { it.copy(alpha = strokeAlpha) }),
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
    )
}
