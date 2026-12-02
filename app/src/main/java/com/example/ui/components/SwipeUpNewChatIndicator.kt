package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Stylish bottom swipe-up dock inviting the user to swipe from the bottom toward the top
 * to smoothly launch a fresh New Chat screen.
 */
@Composable
fun SwipeUpNewChatDock(
    onSwipeUpTriggered: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = NeonTheme.palette
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val triggerDistancePx = with(density) { 46.dp.toPx() }
    val maxPullPx = with(density) { 84.dp.toPx() }
    val dragOffsetPx = remember { Animatable(0f) }
    var crossedThresholdHaptic by remember { mutableStateOf(false) }

    val progress = (-dragOffsetPx.value / triggerDistancePx).coerceIn(0f, 1f)

    // Gentle, continuous upward float animation on the chevron indicator
    val infiniteTransition = rememberInfiniteTransition(label = "swipeUpChevronLoop")
    val chevronFloatPx by infiniteTransition.animateFloat(
        initialValue = 2f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chevronFloat"
    )
    val chevronAlpha by infiniteTransition.animateFloat(
        initialValue = 0.52f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chevronAlpha"
    )

    val borderColor = lerp(palette.border, NeonPurple, 0.25f + (progress * 0.75f))
    val labelText = if (progress >= 0.85f) {
        "Release for New Chat"
    } else {
        "Swipe Up to Start New Chat"
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 24.dp, vertical = 2.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)
                    crossedThresholdHaptic = false

                    var trackingUpwardSwipe = false
                    var currentDrag = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            break
                        }

                        val totalDx = change.position.x - down.position.x
                        val totalDy = change.position.y - down.position.y
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        if (!trackingUpwardSwipe) {
                            if (totalDy < -viewConfiguration.touchSlop && abs(totalDy) > abs(totalDx)) {
                                trackingUpwardSwipe = true
                            } else if (abs(totalDx) > viewConfiguration.touchSlop && abs(totalDx) > abs(totalDy)) {
                                break
                            }
                        }

                        if (trackingUpwardSwipe) {
                            change.consume()
                            currentDrag = totalDy.coerceIn(-maxPullPx, 0f)
                            scope.launch { dragOffsetPx.snapTo(currentDrag) }

                            if (!crossedThresholdHaptic && -currentDrag >= triggerDistancePx) {
                                crossedThresholdHaptic = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } else if (crossedThresholdHaptic && -currentDrag < triggerDistancePx) {
                                crossedThresholdHaptic = false
                            }
                        }
                    }

                    val velocityY = velocityTracker.calculateVelocity().y
                    val shouldTrigger = trackingUpwardSwipe && (
                        -currentDrag >= triggerDistancePx ||
                            (velocityY < -550f && -currentDrag >= triggerDistancePx * 0.4f)
                        )

                    if (shouldTrigger) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSwipeUpTriggered()
                    }

                    scope.launch {
                        dragOffsetPx.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f)
                        )
                    }
                }
            }
            .testTag("swipe_up_new_chat_bar")
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = palette.surfaceElevated.copy(alpha = 0.92f + (progress * 0.08f)),
            shadowElevation = (3 + (progress * 7)).dp,
            border = BorderStroke(width = (1f + progress * 0.8f).dp, color = borderColor),
            modifier = Modifier
                .offset { IntOffset(0, (dragOffsetPx.value * 0.45f).roundToInt()) }
                .scale(1f + (progress * 0.04f))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                // Sleek neon gradient gesture pill handle
                Box(
                    modifier = Modifier
                        .width(34.dp + (12.dp * progress))
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(NeonBlue, NeonPurple)
                            )
                        )
                )

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(16.dp)
                            .offset { IntOffset(0, chevronFloatPx.roundToInt()) }
                            .alpha(if (progress > 0.1f) 1f else chevronAlpha)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "Swipe Up Indicator",
                            tint = if (progress > 0.4f) NeonPurple else NeonBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(5.dp))

                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp
                        ),
                        color = if (progress >= 0.85f) NeonPurple else palette.textSecondary,
                        modifier = Modifier.testTag("swipe_up_new_chat_label")
                    )

                    Spacer(modifier = Modifier.width(5.dp))

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(16.dp)
                            .offset { IntOffset(0, chevronFloatPx.roundToInt()) }
                            .alpha(if (progress > 0.1f) 1f else chevronAlpha)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = null,
                            tint = NeonPurple,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
