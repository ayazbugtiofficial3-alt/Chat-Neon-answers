package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppThemeMode
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.ThemeColorPreference
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.ui.theme.SuccessGreen

@Composable
fun AppearanceCustomizationSection(
    appThemeMode: AppThemeMode,
    themeColorPreference: ThemeColorPreference,
    themeSaveNotice: String? = null,
    onSelectAppTheme: (AppThemeMode) -> Unit,
    onSelectButtonColor: (ButtonColorTarget, ButtonColorChoice) -> Unit,
    onApplyColorToAll: (ButtonColorChoice) -> Unit,
    onResetColors: () -> Unit,
    onDismissThemeNotice: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = NeonTheme.palette
    var selectedTarget by remember { mutableStateOf(ButtonColorTarget.SEND_BUTTON) }
    var applyToAllMode by remember { mutableStateOf(false) }

    val sendColor = themeColorPreference.colorFor(ButtonColorTarget.SEND_BUTTON)
    val plusColor = themeColorPreference.colorFor(ButtonColorTarget.PLUS_BUTTON)
    val chatBubbleColor = themeColorPreference.colorFor(ButtonColorTarget.CHAT_BUBBLES)
    val signInColor = themeColorPreference.colorFor(ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON)
    val signOutColor = themeColorPreference.colorFor(ButtonColorTarget.SIGN_OUT_BUTTON)
    val playAudioColor = themeColorPreference.colorFor(ButtonColorTarget.PLAY_AUDIO_BUTTON)
    val mainActionColor = themeColorPreference.colorFor(ButtonColorTarget.MAIN_ACTION_BUTTONS)

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        // 1. App Theme Mode (Light / White / Black)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.8f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Theme Mode",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Active: ${appThemeMode.displayName} • Applies across the entire app",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        AppThemeToggleCard(
                            mode = mode,
                            isSelected = appThemeMode == mode,
                            onClick = { onSelectAppTheme(mode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("appearance_theme_${mode.id}")
                        )
                    }
                }
            }
        }

        // 2. 15-Color Customization for Buttons, Chat Bubbles & Sign-In
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.8f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(palette.tintedAccentSurface)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Color Customization",
                            tint = NeonPurple,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Color Customization",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "15 vibrant colors • Saved permanently",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    TextButton(
                        onClick = onResetColors,
                        modifier = Modifier.testTag("appearance_reset_colors")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset Colors",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !themeSaveNotice.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    if (!themeSaveNotice.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.successSurface,
                            border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .clickable { onDismissThemeNotice() }
                                .testTag("theme_save_notice")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Saved",
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = themeSaveNotice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Select Element to Customize",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    ButtonColorTarget.entries.forEach { target ->
                        val isTargetSelected = !applyToAllMode && selectedTarget == target
                        val currentChoice = themeColorPreference.colorFor(target)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isTargetSelected) palette.selectedCardBg else palette.surfaceVariant,
                            border = BorderStroke(
                                width = if (isTargetSelected) 1.5.dp else 1.dp,
                                color = if (isTargetSelected) NeonBlue else palette.border
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    applyToAllMode = false
                                    selectedTarget = target
                                }
                                .testTag("color_target_${target.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    currentChoice.containerColor,
                                                    currentChoice.gradientSecondaryColor
                                                )
                                            )
                                        )
                                        .border(1.dp, currentChoice.borderColor, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = target.displayName,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isTargetSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (applyToAllMode) palette.tintedAccentSurface else palette.surfaceVariant,
                        border = BorderStroke(
                            width = if (applyToAllMode) 1.5.dp else 1.dp,
                            color = if (applyToAllMode) NeonPurple else palette.border
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { applyToAllMode = true }
                            .testTag("color_target_all")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = NeonPurple,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "All Elements",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (applyToAllMode) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = palette.textPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (applyToAllMode) {
                        "Apply one color across all buttons, chat bubbles & sign-in controls"
                    } else {
                        selectedTarget.description
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 15 Distinct Vibrant Color Swatches (5 columns x 3 rows)
                val activeChoiceForTarget = if (applyToAllMode) {
                    null
                } else {
                    themeColorPreference.colorFor(selectedTarget)
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ButtonColorChoice.entries.chunked(5).forEach { rowChoices ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowChoices.forEach { choice ->
                                val isChoiceActive = activeChoiceForTarget == choice
                                AppearanceColorTile(
                                    choice = choice,
                                    isSelected = isChoiceActive,
                                    onClick = {
                                        if (applyToAllMode) {
                                            onApplyColorToAll(choice)
                                        } else {
                                            onSelectButtonColor(selectedTarget, choice)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("color_choice_${choice.id}")
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Live Preview Card (Chat Bubbles + Sign-In + Key Buttons)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surfaceVariant,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("appearance_live_preview")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Live Preview",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        // Chat Bubble Preview
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                chatBubbleColor.containerColor,
                                                chatBubbleColor.gradientSecondaryColor
                                            )
                                        )
                                    )
                                    .then(
                                        if (chatBubbleColor == ButtonColorChoice.WHITE) {
                                            Modifier.border(
                                                width = 1.dp,
                                                color = chatBubbleColor.borderColor,
                                                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = "Chat bubble preview",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = chatBubbleColor.contentColor
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Buttons & Sign-In Live Preview Row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            // Send Button Preview
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(sendColor.containerColor, sendColor.gradientSecondaryColor)
                                        )
                                    )
                                    .border(1.dp, sendColor.borderColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send Preview",
                                    tint = sendColor.contentColor,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            // Plus Button Preview
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(plusColor.containerColor, plusColor.gradientSecondaryColor)
                                        )
                                    )
                                    .border(1.dp, plusColor.borderColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Plus Preview",
                                    tint = plusColor.contentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Google Sign-In Preview
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = signInColor.containerColor,
                                border = BorderStroke(1.dp, signInColor.borderColor)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Login,
                                        contentDescription = null,
                                        tint = signInColor.contentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Sign In",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = signInColor.contentColor
                                    )
                                }
                            }

                            // Play Audio Preview
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = playAudioColor.containerColor,
                                border = BorderStroke(1.dp, playAudioColor.borderColor)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint = playAudioColor.contentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Audio",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = playAudioColor.contentColor
                                    )
                                }
                            }

                            // Action Button Preview
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = mainActionColor.containerColor,
                                border = BorderStroke(1.dp, mainActionColor.borderColor)
                            ) {
                                Text(
                                    text = "Action",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = mainActionColor.contentColor,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                )
                            }

                            // Sign-Out Preview
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = signOutColor.containerColor,
                                border = BorderStroke(1.dp, signOutColor.borderColor)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        tint = signOutColor.contentColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Sign Out",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = signOutColor.contentColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceColorTile(
    choice: ButtonColorChoice,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = NeonTheme.palette
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) palette.selectedCardBg else palette.surfaceVariant,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) NeonBlue else palette.border
        ),
        shadowElevation = if (isSelected) 3.dp else 0.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(choice.containerColor, choice.gradientSecondaryColor)
                        )
                    )
                    .border(
                        width = if (choice == ButtonColorChoice.WHITE) 1.2.dp else 0.75.dp,
                        color = choice.borderColor,
                        shape = CircleShape
                    )
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected ${choice.displayName}",
                        tint = choice.contentColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = choice.displayName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
