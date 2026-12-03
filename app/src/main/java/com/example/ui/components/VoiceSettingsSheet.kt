package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AppLanguage
import com.example.model.AiVoiceOption
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.VoiceGenderHint
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.ui.theme.SuccessGreen
import com.example.voice.SpeechPlaybackState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceSettingsSheet(
    savedVoice: AiVoiceOption,
    autoSpeakResponses: Boolean,
    voiceIdentityConsent: Boolean,
    playbackState: SpeechPlaybackState,
    saveNotice: String?,
    mainActionColor: ButtonColorChoice = ButtonColorTarget.MAIN_ACTION_BUTTONS.defaultChoice,
    activeLanguage: AppLanguage = AppLanguage.AUTO,
    isHindiLocked: Boolean = activeLanguage == AppLanguage.HINDI,
    onToggleHindiLock: ((Boolean) -> Unit)? = null,
    onDismiss: () -> Unit,
    onPreviewVoice: (AiVoiceOption) -> Unit,
    onSaveVoice: (voice: AiVoiceOption, autoSpeak: Boolean, consent: Boolean) -> Unit,
    onClearVoiceData: () -> Unit
) {
    val palette = NeonTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedDraftVoice by remember(savedVoice) { mutableStateOf(savedVoice) }
    var draftAutoSpeak by remember(autoSpeakResponses) { mutableStateOf(autoSpeakResponses) }
    var draftConsent by remember(voiceIdentityConsent) { mutableStateOf(voiceIdentityConsent) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        modifier = Modifier.testTag("voice_settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(NeonBlue, NeonPurple))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = "AI Voice Settings",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "AI Voice Settings",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Locked: ${savedVoice.displayName} (${savedVoice.genderCategoryLabel})",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonBlue,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_voice_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Voice Settings",
                        tint = palette.textSecondary
                    )
                }
            }

            // Save Confirmation Notice
            if (!saveNotice.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.successSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .testTag("voice_save_notice")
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
                            text = saveNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
            ) {
                item {
                    // Quick Male vs Female Voice Lock + Strict Hindi Lock Banner
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.surfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Quick Voice Lock (Distinct Male / Female)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val isMaleSelected = savedVoice == AiVoiceOption.MALE_VOICE || savedVoice == AiVoiceOption.DEEP_MALE_VOICE
                                val isFemaleSelected = savedVoice == AiVoiceOption.FEMALE_VOICE || savedVoice == AiVoiceOption.SOFT_FEMALE_VOICE
                                OutlinedButton(
                                    onClick = {
                                        selectedDraftVoice = AiVoiceOption.MALE_VOICE
                                        onSaveVoice(AiVoiceOption.MALE_VOICE, draftAutoSpeak, draftConsent)
                                        onPreviewVoice(AiVoiceOption.MALE_VOICE)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(
                                        width = if (isMaleSelected) 1.75.dp else 1.dp,
                                        color = if (isMaleSelected) NeonBlue else palette.border
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isMaleSelected) NeonBlue.copy(alpha = 0.14f) else palette.surface
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("quick_male_voice_chip")
                                ) {
                                    Text(
                                        text = if (isMaleSelected) "Male (Locked)" else "Male Voice",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isMaleSelected) NeonBlue else palette.textPrimary
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        selectedDraftVoice = AiVoiceOption.FEMALE_VOICE
                                        onSaveVoice(AiVoiceOption.FEMALE_VOICE, draftAutoSpeak, draftConsent)
                                        onPreviewVoice(AiVoiceOption.FEMALE_VOICE)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(
                                        width = if (isFemaleSelected) 1.75.dp else 1.dp,
                                        color = if (isFemaleSelected) NeonPurple else palette.border
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isFemaleSelected) NeonPurple.copy(alpha = 0.14f) else palette.surface
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("quick_female_voice_chip")
                                ) {
                                    Text(
                                        text = if (isFemaleSelected) "Female (Locked)" else "Female Voice",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isFemaleSelected) NeonPurple else palette.textPrimary
                                    )
                                }
                            }

                            if (onToggleHindiLock != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = palette.border)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Strict Hindi Voice Lock",
                                        tint = if (isHindiLocked) SuccessGreen else NeonBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Strict Hindi Voice Lock (hi-IN)",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = "Keep voice & replies locked in Hindi without switching to English",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                    Switch(
                                        checked = isHindiLocked,
                                        onCheckedChange = onToggleHindiLock,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = SuccessGreen
                                        ),
                                        modifier = Modifier.testTag("hindi_voice_lock_switch")
                                    )
                                }
                            }
                        }
                    }
                }

                // Seven Selectable AI Voices
                items(AiVoiceOption.entries, key = { it.id }) { voice ->
                    val isDraftSelected = selectedDraftVoice == voice
                    val isSavedActive = savedVoice == voice
                    val isPreviewingThis = playbackState is SpeechPlaybackState.Speaking &&
                        playbackState.isPreview &&
                        playbackState.voiceOption == voice

                    VoiceOptionCard(
                        voice = voice,
                        isSelected = isDraftSelected,
                        isSavedActive = isSavedActive,
                        isPreviewing = isPreviewingThis,
                        mainActionColor = mainActionColor,
                        onSelect = {
                            selectedDraftVoice = voice
                            onSaveVoice(voice, draftAutoSpeak, draftConsent)
                        },
                        onPlayPreview = {
                            selectedDraftVoice = voice
                            onSaveVoice(voice, draftAutoSpeak, draftConsent)
                            onPreviewVoice(voice)
                        },
                        onSaveVoice = {
                            selectedDraftVoice = voice
                            onSaveVoice(voice, draftAutoSpeak, draftConsent)
                        }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = palette.border)
                    Spacer(modifier = Modifier.height(10.dp))

                    // Spoken AI Responses Toggle
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.surfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Auto-Speak Responses",
                                    tint = NeonBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Speak AI Responses Automatically",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Read answers aloud using your saved AI voice",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                Switch(
                                    checked = draftAutoSpeak,
                                    onCheckedChange = { enabled ->
                                        draftAutoSpeak = enabled
                                        onSaveVoice(selectedDraftVoice, enabled, draftConsent)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = NeonPurple
                                    ),
                                    modifier = Modifier.testTag("auto_speak_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = palette.border)
                            Spacer(modifier = Modifier.height(12.dp))

                            // Optional Voice Identity Consent & Privacy
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = "Voice Privacy & Consent",
                                    tint = NeonPurple,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Optional Voice Recognition Consent",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Opt-in to personalize voice conversation settings. Microphone audio is never permanently recorded.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                Switch(
                                    checked = draftConsent,
                                    onCheckedChange = { consented ->
                                        draftConsent = consented
                                        onSaveVoice(selectedDraftVoice, draftAutoSpeak, consented)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = NeonCyan
                                    ),
                                    modifier = Modifier.testTag("voice_consent_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TextButton(
                                    onClick = {
                                        draftConsent = false
                                        draftAutoSpeak = false
                                        selectedDraftVoice = AiVoiceOption.DEFAULT_VOICE
                                        onClearVoiceData()
                                    },
                                    modifier = Modifier.testTag("clear_voice_data_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Clear Voice Data",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error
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
private fun VoiceOptionCard(
    voice: AiVoiceOption,
    isSelected: Boolean,
    isSavedActive: Boolean,
    isPreviewing: Boolean,
    mainActionColor: ButtonColorChoice,
    onSelect: () -> Unit,
    onPlayPreview: () -> Unit,
    onSaveVoice: () -> Unit
) {
    val palette = NeonTheme.palette
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) palette.tintedAccentSurface else palette.surface,
        border = androidx.compose.foundation.BorderStroke(
            width = if (isSelected || isSavedActive) 1.5.dp else 1.dp,
            color = when {
                isSelected -> NeonPurple
                isSavedActive -> NeonBlue.copy(alpha = 0.6f)
                else -> palette.border
            }
        ),
        shadowElevation = if (isSelected) 3.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect)
            .testTag("voice_card_${voice.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                RadioButton(
                    selected = isSelected,
                    onClick = onSelect,
                    colors = RadioButtonDefaults.colors(selectedColor = NeonPurple),
                    modifier = Modifier.testTag("voice_radio_${voice.id}")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = voice.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val badgeColor = when (voice.preferredGenderHint) {
                            VoiceGenderHint.MALE -> NeonBlue
                            VoiceGenderHint.FEMALE -> NeonPurple
                            VoiceGenderHint.CHILD -> NeonCyan
                            VoiceGenderHint.NEUTRAL -> palette.textSecondary
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeColor.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = voice.genderCategoryLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (isSavedActive) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SuccessGreen.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Locked Active Voice",
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "Locked",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SuccessGreen
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = voice.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onPlayPreview,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("voice_preview_${voice.id}")
                ) {
                    Icon(
                        imageVector = if (isPreviewing) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isPreviewing) "Stop Preview" else "Play Preview",
                        tint = if (isPreviewing) Color(0xFFEF4444) else NeonPurple,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isPreviewing) "Stop" else "Play Preview",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isPreviewing) Color(0xFFEF4444) else palette.textPrimary
                    )
                }

                Button(
                    onClick = onSaveVoice,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSavedActive) SuccessGreen else mainActionColor.containerColor,
                        contentColor = if (isSavedActive) Color.White else mainActionColor.contentColor
                    ),
                    border = if (!isSavedActive && mainActionColor == ButtonColorChoice.WHITE) {
                        androidx.compose.foundation.BorderStroke(1.dp, mainActionColor.borderColor)
                    } else {
                        null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("voice_save_${voice.id}")
                ) {
                    if (isSavedActive) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Voice Saved",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Saved",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    } else {
                        Text(
                            text = "Save Voice",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }
}
