package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPurple
import kotlinx.coroutines.delay

private const val DEFAULT_SPLASH_DURATION_MS = 2200L

@Composable
fun NeonSplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Long = DEFAULT_SPLASH_DURATION_MS
) {
    // Auto-transition to main app once rotation & loading finishes
    LaunchedEffect(durationMs) {
        delay(durationMs)
        onSplashFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "neon_splash_anim")

    // Continuous 360-degree rotation of the entire NEON logo like a loading spinner
    val logoRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "logo_rotation"
    )

    // Independent high-speed spin of the glowing white star in the 'O'
    val starRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "star_rotation"
    )

    // Pulsing breathing scale for dynamic high-tech loading feel
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    // Pulsing neon star glow alpha
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    // Rotating orbital neon halo ring around the loading logo
    val haloRingRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_ring_rotation"
    )

    // Loading progress bar animation (0% to 100% across the splash duration)
    val loadingProgress by infiniteTransition.animateFloat(
        initialValue = 0.1f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs.toInt(), easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loading_progress"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF090C10))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSplashFinished
            )
            .testTag("neon_splash_screen")
    ) {
        // Full-screen background textured wallpaper
        Image(
            painter = painterResource(id = R.drawable.bg_splash_texture),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Dark atmospheric vignette overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.35f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.75f)
                        )
                    )
                )
        )

        // Center Content: Rotating NEON Logo & Glowing Star
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(280.dp)
                    .scale(pulseScale)
            ) {
                // Outer glowing neon orbital loading ring
                Box(
                    modifier = Modifier
                        .size(270.dp)
                        .rotate(haloRingRotation)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        NeonBlue.copy(alpha = 0.25f),
                                        Color.White.copy(alpha = 0.9f),
                                        NeonPurple.copy(alpha = 0.65f),
                                        Color.Transparent
                                    )
                                ),
                                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                )

                // Secondary soft counter-rotating ambient glow ring
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .rotate(-haloRingRotation * 0.7f)
                        .alpha(glowAlpha * 0.4f)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        NeonPurple.copy(alpha = 0.4f),
                                        Color.White.copy(alpha = 0.6f),
                                        NeonBlue.copy(alpha = 0.4f),
                                        Color.Transparent
                                    )
                                ),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                )

                // The Rotating NEON Logo container
                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .rotate(logoRotation)
                        .testTag("splash_rotating_logo")
                ) {
                    val logoWidth = maxWidth
                    val logoHeight = logoWidth * (250f / 760f)

                    Box(
                        modifier = Modifier
                            .width(logoWidth)
                            .height(logoHeight)
                    ) {
                        // Ambient bloom glow behind the logo
                        Image(
                            painter = painterResource(id = R.drawable.ic_neon_splash_logo),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(10.dp)
                                .alpha(glowAlpha * 0.75f)
                        )

                        // Main high-resolution NEON Logo
                        Image(
                            painter = painterResource(id = R.drawable.ic_neon_splash_logo),
                            contentDescription = "NEON Logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )

                        // The Independent Rotating Glowing Star in the 'O'
                        // The 'O' is located at 64.2% of the width and 50% height
                        val starSize = logoHeight * 0.88f
                        val starOffsetX = logoWidth * 0.642f - (starSize / 2f)
                        val starOffsetY = (logoHeight - starSize) / 2f

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .offset(x = starOffsetX, y = starOffsetY)
                                .size(starSize)
                                .rotate(starRotation)
                                .testTag("splash_rotating_star")
                        ) {
                            // Star bloom glow
                            Image(
                                painter = painterResource(id = R.drawable.ic_neon_star_glow),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .blur(8.dp)
                                    .alpha(glowAlpha)
                            )

                            // Bright rotating starburst
                            Image(
                                painter = painterResource(id = R.drawable.ic_neon_star_glow),
                                contentDescription = "Glowing Star",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(0.95f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(36.dp))

            // Loading Status & Glowing Progress Track
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 240.dp)
            ) {
                // Glowing Slim Progress Bar
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier
                        .width(180.dp)
                        .height(3.5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 0.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(loadingProgress)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(NeonBlue, Color.White, NeonPurple)
                                    )
                                )
                                .testTag("splash_loading_indicator")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Futuristic Subtitle & Pulsing Loading Indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .alpha(glowAlpha)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "NEON CHAT",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 3.sp
                        ),
                        color = Color.White.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "INITIALIZING AI...",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.White.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
