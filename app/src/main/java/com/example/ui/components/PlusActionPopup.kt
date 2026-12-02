package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonTheme

@Composable
fun PlusActionOverlay(
    expanded: Boolean,
    plusButtonColor: ButtonColorChoice = ButtonColorTarget.PLUS_BUTTON.defaultChoice,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onAddVideo: () -> Unit,
    onAddSound: () -> Unit,
    onMakeMusic: () -> Unit,
    onAddPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(),
        label = "plusRotation"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Full-screen transparent tap-outside scrim when popup is open
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .testTag("plus_menu_scrim")
            )
        }

        // Bottom-right anchored popup + floating gradient Plus button
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 10.dp)
        ) {
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + scaleIn(
                    initialScale = 0.85f,
                    transformOrigin = TransformOrigin(1f, 1f)
                ),
                exit = fadeOut() + scaleOut(
                    targetScale = 0.85f,
                    transformOrigin = TransformOrigin(1f, 1f)
                )
            ) {
                val palette = NeonTheme.palette
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = palette.popupMenuBg,
                    shadowElevation = 14.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, palette.popupMenuBorder),
                    modifier = Modifier
                        .padding(bottom = 10.dp, end = 12.dp)
                        .widthIn(min = 188.dp, max = 220.dp)
                        .testTag("plus_action_popup")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // 1. Add Video
                        PlusMenuOptionRow(
                            label = "Add Video",
                            testTag = "plus_option_add_video",
                            onClick = {
                                onDismiss()
                                onAddVideo()
                            },
                            iconContent = {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFEF4444)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Add Video",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        )

                        // 2. Add Sound
                        PlusMenuOptionRow(
                            label = "Add Sound",
                            testTag = "plus_option_add_sound",
                            onClick = {
                                onDismiss()
                                onAddSound()
                            },
                            iconContent = {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFF3E8FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MusicNote,
                                        contentDescription = "Add Sound",
                                        tint = Color(0xFF7C3AED),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        )

                        // 3. Make Music
                        PlusMenuOptionRow(
                            label = "Make Music",
                            testTag = "plus_option_make_music",
                            onClick = {
                                onDismiss()
                                onMakeMusic()
                            },
                            iconContent = {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFFDF2F8)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.GraphicEq,
                                        contentDescription = "Make Music",
                                        tint = NeonPink,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        )

                        // 4. Add Photo
                        PlusMenuOptionRow(
                            label = "Add Photo",
                            testTag = "plus_option_add_photo",
                            onClick = {
                                onDismiss()
                                onAddPhoto()
                            },
                            iconContent = {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFEFF6FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Image,
                                        contentDescription = "Add Photo",
                                        tint = NeonBlue,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        )
                    }
                }
            }

            // Floating Customizable Plus (+) Button with decorative accent ticks
            Box(contentAlignment = Alignment.Center) {
                if (!expanded) {
                    Canvas(modifier = Modifier.size(72.dp)) {
                        val stroke = 3.dp.toPx()
                        val accentColor = if (plusButtonColor == ButtonColorChoice.WHITE) {
                            Color(0xFF64748B)
                        } else {
                            plusButtonColor.containerColor
                        }
                        drawLine(
                            color = accentColor,
                            start = Offset(size.width * 0.10f, size.height * 0.24f),
                            end = Offset(size.width * 0.20f, size.height * 0.30f),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = accentColor,
                            start = Offset(size.width * 0.20f, size.height * 0.12f),
                            end = Offset(size.width * 0.27f, size.height * 0.22f),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = accentColor,
                            start = Offset(size.width * 0.05f, size.height * 0.38f),
                            end = Offset(size.width * 0.16f, size.height * 0.40f),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(54.dp)
                        .shadow(elevation = 10.dp, shape = CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    plusButtonColor.containerColor,
                                    plusButtonColor.gradientSecondaryColor
                                )
                            )
                        )
                        .border(
                            width = 2.dp,
                            color = if (plusButtonColor == ButtonColorChoice.WHITE) {
                                plusButtonColor.borderColor
                            } else {
                                Color.White.copy(alpha = 0.7f)
                            },
                            shape = CircleShape
                        )
                        .clickable(onClick = onToggle)
                        .testTag("floating_plus_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = if (expanded) "Close Actions Menu" else "Open Actions Menu",
                        tint = plusButtonColor.contentColor,
                        modifier = Modifier
                            .size(28.dp)
                            .rotate(rotation)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlusMenuOptionRow(
    label: String,
    testTag: String,
    onClick: () -> Unit,
    iconContent: @Composable () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(testTag)
    ) {
        iconContent()
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            ),
            color = NeonTheme.palette.textPrimary
        )
    }
}
