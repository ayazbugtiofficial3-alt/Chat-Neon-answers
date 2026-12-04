package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

internal const val DEFAULT_SPLASH_DURATION_MS = 1000L

@Composable
fun NeonSplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Long = DEFAULT_SPLASH_DURATION_MS
) {
    val loadingProgress = remember { Animatable(0f) }

    // Fast ~1s straight loading completion before opening the main app
    LaunchedEffect(durationMs) {
        val targetMillis = durationMs.coerceAtLeast(100L).toInt()
        loadingProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = targetMillis,
                easing = FastOutSlowInEasing
            )
        )
        onSplashFinished()
    }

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

        // Subtle dark atmospheric vignette overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.35f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.80f)
                        )
                    )
                )
        )

        // Center Content: Straight, completely still NEON Logo & Star (Zero rotation)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 72.dp)
        ) {
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .widthIn(max = 300.dp)
                    .testTag("splash_static_logo")
            ) {
                val logoWidth = maxWidth
                val logoHeight = logoWidth * (250f / 760f)

                Box(
                    modifier = Modifier
                        .width(logoWidth)
                        .height(logoHeight)
                ) {
                    // Soft static ambient glow behind the NEON emblem
                    Image(
                        painter = painterResource(id = R.drawable.ic_neon_splash_logo),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(10.dp)
                            .alpha(0.65f)
                    )

                    // Straight, crisp NEON Logo
                    Image(
                        painter = painterResource(id = R.drawable.ic_neon_splash_logo),
                        contentDescription = "NEON Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Straight, still four-point star centered cleanly inside the 'O'
                    val starSize = logoHeight * 0.88f
                    val starOffsetX = logoWidth * 0.642f - (starSize / 2f)
                    val starOffsetY = (logoHeight - starSize) / 2f

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset(x = starOffsetX, y = starOffsetY)
                            .size(starSize)
                            .testTag("splash_static_star")
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_neon_star_glow),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(8.dp)
                                .alpha(0.8f)
                        )
                        Image(
                            painter = painterResource(id = R.drawable.ic_neon_star_glow),
                            contentDescription = "NEON Star Emblem",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.95f)
                        )
                    }
                }
            }
        }

        // Bottom Loading Section: Clean progress bar anchored near bottom of screen
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp)
                .padding(bottom = 36.dp)
                .testTag("splash_bottom_loading_container")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.9f))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "NEON CHAT",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 3.sp
                    ),
                    color = Color.White.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Clean Bottom Neon Progress Bar
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier
                    .width(210.dp)
                    .height(4.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(loadingProgress.value.coerceIn(0.06f, 1f))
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
        }
    }
}
