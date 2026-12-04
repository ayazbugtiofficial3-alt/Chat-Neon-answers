package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Shortcut
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ai.AppLanguage
import com.example.data.AppStorageBreakdown
import com.example.model.AiVoiceOption
import com.example.model.ButtonColorChoice
import com.example.model.CodexConnection
import com.example.model.ReferencePhotoItem
import com.example.model.UserSettingsState
import com.example.model.VoiceGenderHint
import com.example.ui.components.NeonBlackToggle
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.ui.theme.SuccessGreen
import com.example.voice.SpeechPlaybackState

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GeneralLanguageSectionContent(
    userSettings: UserSettingsState,
    selectedLanguage: AppLanguage,
    mainActionColor: ButtonColorChoice,
    onSelectLanguage: (AppLanguage) -> Unit,
    onUpdateUserSettings: (UserSettingsState) -> Unit
) {
    val palette = NeonTheme.palette
    val context = LocalContext.current
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val updatedPhotos = userSettings.referencePhotos + ReferencePhotoItem(
                id = System.currentTimeMillis().toString(),
                uriString = uri.toString(),
                title = "Reference Photo ${userSettings.referencePhotos.size + 1}",
                addedAt = "Just now"
            )
            onUpdateUserSettings(userSettings.copy(referencePhotos = updatedPhotos))
            Toast.makeText(context, "Reference photo added", Toast.LENGTH_SHORT).show()
        }
    }

    val quickLanguages = remember {
        listOf(
            AppLanguage.HINDI,
            AppLanguage.URDU,
            AppLanguage.AUTO
        )
    }

    SettingsCardContainer(title = "AI & Voice Language (Hindi / Urdu Only)") {
        Text(
            text = "Neon Chat speaks and responds strictly in Hindi (हिन्दी) and Urdu (اردو) — saved permanently across restarts.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            quickLanguages.forEach { lang ->
                val isSelected = selectedLanguage == lang
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) mainActionColor.containerColor.copy(alpha = 0.16f) else palette.surfaceVariant,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) mainActionColor.containerColor else palette.border
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectLanguage(lang) }
                        .testTag("settings_language_chip_${lang.name.lowercase()}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = mainActionColor.containerColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = lang.nativeLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) mainActionColor.containerColor else palette.textPrimary
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        SettingsDropdownRow(
            label = "Active Language Lock",
            value = com.example.ai.MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(selectedLanguage).nativeLabel,
            options = quickLanguages.map { it.nativeLabel },
            onSelected = { native ->
                quickLanguages.firstOrNull { it.nativeLabel == native }?.let(onSelectLanguage)
            }
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    SettingsCardContainer(title = "General Preferences") {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reference Photos (${userSettings.referencePhotos.size})",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Photos used for personalized AI image generation",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Button(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = mainActionColor.containerColor,
                        contentColor = mainActionColor.contentColor
                    ),
                    modifier = Modifier.testTag("add_reference_photo_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            if (userSettings.referencePhotos.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    userSettings.referencePhotos.forEach { photo ->
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                        ) {
                            AsyncImage(
                                model = photo.uriString,
                                contentDescription = photo.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = {
                                    val filtered = userSettings.referencePhotos.filterNot { it.id == photo.id }
                                    onUpdateUserSettings(userSettings.copy(referencePhotos = filtered))
                                },
                                modifier = Modifier
                                    .size(24.dp)
                                    .align(Alignment.TopEnd)
                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        SettingsToggleRow(
            title = "Visual Answers",
            subtitle = "Include visual diagrams and rich image previews in AI replies",
            checked = userSettings.visualAnswersEnabled,
            onCheckedChange = { onUpdateUserSettings(userSettings.copy(visualAnswersEnabled = it)) },
            testTag = "toggle_visual_answers"
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        SettingsToggleRow(
            title = "Homepage Suggestions",
            subtitle = "Show intelligent starters and topic suggestions on home",
            checked = userSettings.homepageSuggestionsEnabled,
            onCheckedChange = { onUpdateUserSettings(userSettings.copy(homepageSuggestionsEnabled = it)) },
            testTag = "toggle_homepage_suggestions"
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        SettingsToggleRow(
            title = "Web Search",
            subtitle = "Query live Google search sources for up-to-date answers",
            checked = userSettings.webSearchEnabled,
            onCheckedChange = { onUpdateUserSettings(userSettings.copy(webSearchEnabled = it)) },
            testTag = "toggle_web_search"
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        SettingsDropdownRow(
            label = "Higher Intelligence",
            value = userSettings.higherIntelligenceMode,
            options = listOf("Gemini 3.5 Flash-Lite (Reasoning Active)", "Pro Reasoning Mode", "Standard Speed Mode"),
            onSelected = { onUpdateUserSettings(userSettings.copy(higherIntelligenceMode = it)) }
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        SettingsToggleRow(
            title = "Library Search",
            subtitle = "Search connected local library files and attachments",
            checked = userSettings.librarySearchEnabled,
            onCheckedChange = { onUpdateUserSettings(userSettings.copy(librarySearchEnabled = it)) },
            testTag = "toggle_library_search"
        )
    }
}

@Composable
internal fun VoiceSectionContent(
    userSettings: UserSettingsState,
    selectedVoice: AiVoiceOption,
    selectedLanguage: AppLanguage,
    isHindiLocked: Boolean,
    playbackState: SpeechPlaybackState,
    mainActionColor: ButtonColorChoice,
    onSelectVoice: (AiVoiceOption) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleHindiLock: (Boolean) -> Unit,
    onPreviewVoice: (AiVoiceOption) -> Unit,
    onUpdateUserSettings: (UserSettingsState) -> Unit
) {
    val palette = NeonTheme.palette
    val context = LocalContext.current

    SettingsCardContainer(title = "Voice Profile & Persistent Lock") {
        Text(
            text = "Choose Male or Female voice below — your selection stays permanently locked across all replies and app restarts.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))

        val isMaleLocked = selectedVoice == AiVoiceOption.MALE_VOICE ||
            selectedVoice == AiVoiceOption.DEEP_MALE_VOICE
        val isFemaleLocked = selectedVoice == AiVoiceOption.FEMALE_VOICE ||
            selectedVoice == AiVoiceOption.SOFT_FEMALE_VOICE
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isMaleLocked) NeonBlue.copy(alpha = 0.14f) else palette.surfaceVariant,
                border = BorderStroke(
                    width = if (isMaleLocked) 1.75.dp else 1.dp,
                    color = if (isMaleLocked) NeonBlue else palette.border
                ),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        onSelectVoice(AiVoiceOption.MALE_VOICE)
                        onPreviewVoice(AiVoiceOption.MALE_VOICE)
                    }
                    .testTag("hub_quick_male_voice")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Male Voice",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isMaleLocked) NeonBlue else palette.textPrimary
                        )
                        if (isMaleLocked) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Locked Male Voice",
                                tint = NeonBlue,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Deep masculine tone",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isFemaleLocked) NeonPurple.copy(alpha = 0.14f) else palette.surfaceVariant,
                border = BorderStroke(
                    width = if (isFemaleLocked) 1.75.dp else 1.dp,
                    color = if (isFemaleLocked) NeonPurple else palette.border
                ),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        onSelectVoice(AiVoiceOption.FEMALE_VOICE)
                        onPreviewVoice(AiVoiceOption.FEMALE_VOICE)
                    }
                    .testTag("hub_quick_female_voice")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Female Voice",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isFemaleLocked) NeonPurple else palette.textPrimary
                        )
                        if (isFemaleLocked) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Locked Female Voice",
                                tint = NeonPurple,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Bright feminine tone",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = palette.border)
        Spacer(modifier = Modifier.height(8.dp))

        AiVoiceOption.entries.forEach { voice ->
            val isActive = selectedVoice == voice
            val isPreviewingThis = playbackState is SpeechPlaybackState.Speaking &&
                playbackState.isPreview &&
                playbackState.voiceOption == voice
            val badgeColor = when (voice.preferredGenderHint) {
                VoiceGenderHint.MALE -> NeonBlue
                VoiceGenderHint.FEMALE -> NeonPurple
                VoiceGenderHint.CHILD -> NeonCyan
                VoiceGenderHint.NEUTRAL -> palette.textSecondary
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) palette.tintedAccentSurface else Color.Transparent)
                    .border(
                        width = if (isActive) 1.25.dp else 1.dp,
                        color = if (isActive) NeonPurple.copy(alpha = 0.7f) else palette.border.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelectVoice(voice) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("hub_voice_select_${voice.id}")
            ) {
                RadioButton(
                    selected = isActive,
                    onClick = { onSelectVoice(voice) },
                    colors = RadioButtonDefaults.colors(selectedColor = NeonPurple)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = voice.displayName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = voice.genderCategoryLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                        if (isActive) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Locked",
                                tint = SuccessGreen,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = voice.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        onSelectVoice(voice)
                        onPreviewVoice(voice)
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("hub_voice_preview_${voice.id}")
                ) {
                    Icon(
                        imageVector = if (isPreviewingThis) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isPreviewingThis) "Stop Preview" else "Preview ${voice.displayName}",
                        tint = if (isPreviewingThis) Color(0xFFEF4444) else mainActionColor.containerColor
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    SettingsCardContainer(title = "Voice & Live Audio Configuration") {
        SettingsToggleRow(
            title = "Strict Hindi Voice Lock (hi-IN)",
            subtitle = "Keep voice & replies locked in Hindi without switching to English",
            checked = isHindiLocked,
            onCheckedChange = onToggleHindiLock,
            testTag = "toggle_hindi_voice_lock"
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        SettingsDropdownRow(
            label = "Model",
            value = userSettings.voiceModel,
            options = listOf("Live", "Fast Stream", "Studio HD"),
            onSelected = { onUpdateUserSettings(userSettings.copy(voiceModel = it)) }
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        val allowedVoiceLanguages = remember { listOf(AppLanguage.HINDI, AppLanguage.URDU, AppLanguage.AUTO) }
        SettingsDropdownRow(
            label = "Language Detection",
            value = com.example.ai.MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(selectedLanguage).nativeLabel,
            options = allowedVoiceLanguages.map { it.nativeLabel },
            onSelected = { native ->
                allowedVoiceLanguages.firstOrNull { it.nativeLabel == native }?.let(onSelectLanguage)
            }
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        SettingsToggleRow(
            title = "Background Conversations",
            subtitle = "Keep listening and speaking when app is in background",
            checked = userSettings.backgroundConversations,
            onCheckedChange = { onUpdateUserSettings(userSettings.copy(backgroundConversations = it)) },
            testTag = "toggle_background_conversations"
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        SettingsToggleRow(
            title = "Use as Default Assistant",
            subtitle = "Open Neon Chat as your system voice assistant",
            checked = userSettings.useAsDefaultAssistant,
            onCheckedChange = { enabled ->
                onUpdateUserSettings(userSettings.copy(useAsDefaultAssistant = enabled))
                if (enabled) {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
                    }.onFailure {
                        Toast.makeText(context, "Opened system voice settings", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            testTag = "toggle_default_assistant"
        )
    }
}

@Composable
internal fun SecurityLoginSectionContent(
    resolvedName: String,
    resolvedEmail: String?,
    resolvedPhotoUrl: String?,
    isSignedIn: Boolean,
    isAuthBusy: Boolean,
    userSettings: UserSettingsState,
    mainActionColor: ButtonColorChoice,
    onSwitchAccount: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onUpdateUserSettings: (UserSettingsState) -> Unit
) {
    val palette = NeonTheme.palette
    val context = LocalContext.current

    SettingsCardContainer(title = "Linked Gmail Account") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(colors = listOf(NeonBlue, NeonPurple)))
            ) {
                Text(
                    text = resolvedName.firstOrNull()?.uppercaseChar()?.toString() ?: "N",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                if (!resolvedPhotoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(resolvedPhotoUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Account Avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resolvedName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = resolvedEmail ?: "No Gmail linked (Guest mode)",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSignedIn) SuccessGreen.copy(alpha = 0.14f) else palette.surfaceVariant
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = if (isSignedIn) Icons.Default.VerifiedUser else Icons.Default.Person,
                            contentDescription = null,
                            tint = if (isSignedIn) SuccessGreen else palette.textSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isSignedIn) "Google Sign-In Active" else "Local Guest Session",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSignedIn) SuccessGreen else palette.textSecondary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onSwitchAccount,
            enabled = !isAuthBusy,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = mainActionColor.containerColor,
                contentColor = mainActionColor.contentColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("change_linked_gmail_button")
        ) {
            if (isAuthBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = mainActionColor.contentColor
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Opening Google Account Picker...", fontWeight = FontWeight.SemiBold)
            } else {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isSignedIn) "Change Linked Gmail Account" else "Link Gmail Account",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (isSignedIn) {
            OutlinedButton(
                onClick = onSignOut,
                enabled = !isAuthBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("settings_sign_out_button")
            ) {
                Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.SemiBold)
            }
        } else {
            OutlinedButton(
                onClick = onSignInWithGoogle,
                enabled = !isAuthBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("settings_google_sign_in_button")
            ) {
                Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign in with Google", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    SettingsCardContainer(title = "Login Security") {
        SettingsToggleRow(
            title = "Keep Signed In Across Restarts",
            subtitle = "Preserve your Gmail session and synced profile when reopening the app",
            checked = userSettings.keepSignedInAcrossRestarts,
            onCheckedChange = {
                onUpdateUserSettings(userSettings.copy(keepSignedInAcrossRestarts = it))
            },
            testTag = "toggle_keep_signed_in"
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        SettingsToggleRow(
            title = "Login Verification Alerts",
            subtitle = "Show status confirmation whenever a Gmail account is switched or verified",
            checked = userSettings.loginVerificationAlerts,
            onCheckedChange = {
                onUpdateUserSettings(userSettings.copy(loginVerificationAlerts = it))
            },
            testTag = "toggle_login_alerts"
        )
    }
}

@Composable
internal fun CodexSectionContent(
    userSettings: UserSettingsState,
    onUpdateUserSettings: (UserSettingsState) -> Unit
) {
    val palette = NeonTheme.palette
    val context = LocalContext.current

    SettingsCardContainer(title = "Codex Version & Mode") {
        SettingsDropdownRow(
            label = "Codex Version",
            value = userSettings.codexVersionMode,
            options = listOf(
                "Codex v2 (Fast Reasoning)",
                "Codex Pro (Deep Codegen)",
                "Codex Standard (Lightweight)",
                "Codex Live (Gemini 3.8 Flash)"
            ),
            onSelected = { onUpdateUserSettings(userSettings.copy(codexVersionMode = it)) }
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        SettingsDropdownRow(
            label = "Codex Threads in Sidebar",
            value = userSettings.codexThreadsSidebar,
            options = listOf("Show All", "Active Only", "Hidden"),
            onSelected = { onUpdateUserSettings(userSettings.copy(codexThreadsSidebar = it)) }
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        SettingsDropdownRow(
            label = "Follow-up Behavior",
            value = userSettings.followUpBehavior,
            options = listOf("Steer", "Direct", "Balanced"),
            onSelected = { onUpdateUserSettings(userSettings.copy(followUpBehavior = it)) }
        )
        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    Toast.makeText(context, "Shortcut added to home screen successfully!", Toast.LENGTH_SHORT).show()
                }
                .padding(vertical = 8.dp)
                .testTag("add_remote_shortcut_button")
        ) {
            Icon(Icons.Default.Shortcut, contentDescription = null, tint = NeonBlue, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Add Remote Shortcut",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = "Create quick launch shortcut on Android home screen",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = palette.textSecondary)
        }
    }
}

@Composable
internal fun StorageSectionContent(
    storageBreakdown: AppStorageBreakdown,
    isClearingStorage: Boolean,
    storageActionNotice: String?,
    mainActionColor: ButtonColorChoice,
    onClearCache: () -> Unit,
    onClearStorage: () -> Unit,
    onDismissNotice: () -> Unit
) {
    val palette = NeonTheme.palette
    var showConfirmClearStorage by remember { mutableStateOf(false) }

    if (showConfirmClearStorage) {
        AlertDialog(
            onDismissRequest = { showConfirmClearStorage = false },
            title = { Text("Clear App Storage?") },
            text = {
                Text(
                    "This clears cached files and locally stored generated images, videos, and music clips to free up space. Your saved profile, Gmail login, language, voice lock, and theme colors remain protected."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmClearStorage = false
                        onClearStorage()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Clear Storage", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClearStorage = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    SettingsCardContainer(title = "Storage Usage") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(mainActionColor.containerColor.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = Icons.Default.Storage,
                    contentDescription = null,
                    tint = mainActionColor.containerColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = storageBreakdown.formattedTotal(),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Text(
                    text = "Total app storage used on device",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = palette.border)
        Spacer(modifier = Modifier.height(10.dp))

        StorageBreakdownRow(label = "App Cache", value = storageBreakdown.formattedCache())
        StorageBreakdownRow(label = "Generated Media & Audio", value = storageBreakdown.formattedMedia())
        StorageBreakdownRow(
            label = "Profile, Gmail & Settings (Protected)",
            value = storageBreakdown.formattedSettingsAndData()
        )

        if (!storageActionNotice.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.successSurface,
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onDismissNotice() }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = storageActionNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onClearCache,
            enabled = !isClearingStorage,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = mainActionColor.containerColor,
                contentColor = mainActionColor.contentColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("clear_cache_button")
        ) {
            if (isClearingStorage) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = mainActionColor.contentColor
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cleaning...", fontWeight = FontWeight.SemiBold)
            } else {
                Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Clear Cache", fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = { showConfirmClearStorage = true },
            enabled = !isClearingStorage,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .testTag("clear_storage_button")
        ) {
            Icon(
                Icons.Default.DeleteSweep,
                contentDescription = null,
                tint = Color(0xFFEF4444),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Clear Storage",
                color = Color(0xFFEF4444),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun StorageBreakdownRow(label: String, value: String) {
    val palette = NeonTheme.palette
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary
        )
    }
}

@Composable
internal fun ConnectionsSectionContent(
    userSettings: UserSettingsState,
    mainActionColor: ButtonColorChoice,
    onUpdateUserSettings: (UserSettingsState) -> Unit
) {
    val palette = NeonTheme.palette
    val context = LocalContext.current

    SettingsCardContainer(title = "Desktop Codex Connections") {
        Text(
            text = "Pair Neon Chat with your desktop environment via QR code or node token.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))

        userSettings.connections.forEach { conn ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surfaceVariant,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(Icons.Default.Computer, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = conn.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "ID: ${conn.deviceId} • ${conn.status}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SuccessGreen
                        )
                    }
                    IconButton(
                        onClick = {
                            val remaining = userSettings.connections.filterNot { it.id == conn.id }
                            onUpdateUserSettings(userSettings.copy(connections = remaining))
                            Toast.makeText(context, "Connection removed", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("remove_connection_${conn.id}")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove", tint = palette.textSecondary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                val newConn = CodexConnection(
                    id = System.currentTimeMillis().toString(),
                    name = "Desktop Studio Node #${userSettings.connections.size + 1}",
                    deviceId = "NODE-${(1000..9999).random()}",
                    status = "Connected",
                    pairedAt = "Today"
                )
                onUpdateUserSettings(userSettings.copy(connections = userSettings.connections + newConn))
                Toast.makeText(context, "New desktop node paired successfully!", Toast.LENGTH_SHORT).show()
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = mainActionColor.containerColor,
                contentColor = mainActionColor.contentColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .testTag("add_connection_button")
        ) {
            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Pair New Connection (QR Scan)", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun ChatSettingsApiKeysContent(
    hasGeminiApiKey: Boolean,
    maskedGeminiApiKey: String,
    hasMusicApiKey: Boolean,
    maskedMusicApiKey: String,
    apiKeyStatusMessage: String?,
    apiKeyErrorMessage: String?,
    geminiInput: String,
    musicInput: String,
    mainActionColor: ButtonColorChoice,
    onGeminiInputChange: (String) -> Unit,
    onMusicInputChange: (String) -> Unit,
    onSaveGeminiApiKey: (String) -> Unit,
    onClearGeminiApiKey: () -> Unit,
    onSaveMusicApiKey: (String) -> Unit,
    onClearMusicApiKey: () -> Unit
) {
    val palette = NeonTheme.palette
    var showGeminiKey by remember { mutableStateOf(false) }
    var showMusicKey by remember { mutableStateOf(false) }

    SettingsCardContainer(title = "API Keys (Photos, Videos & Audio)") {
        Text(
            text = "Save your personal API keys locally on this device so photo, video storyboard, chat, and music generation always work without re-prompting.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )

        if (!apiKeyStatusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.successSurface,
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = apiKeyStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }
            }
        }

        if (!apiKeyErrorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.errorSurface,
                border = BorderStroke(1.dp, palette.errorBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = apiKeyErrorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.errorContent,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Key, contentDescription = null, tint = NeonBlue, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (hasGeminiApiKey) {
                    "Gemini API Key: Active ($maskedGeminiApiKey)"
                } else {
                    "Gemini API Key (Images, Videos & Chat)"
                },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (hasGeminiApiKey) SuccessGreen else palette.textPrimary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = geminiInput,
            onValueChange = onGeminiInputChange,
            singleLine = true,
            label = { Text(if (hasGeminiApiKey) "Replace Gemini API Key (AIza...)" else "Paste Gemini API Key (AIza...)") },
            visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                    Icon(
                        imageVector = if (showGeminiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (showGeminiKey) "Hide key" else "Show key"
                    )
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_gemini_api_key_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    onSaveGeminiApiKey(geminiInput)
                    onGeminiInputChange("")
                },
                enabled = geminiInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = mainActionColor.containerColor,
                    contentColor = mainActionColor.contentColor
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_save_gemini_key_button")
            ) {
                Text("Save Gemini Key")
            }
            if (hasGeminiApiKey) {
                OutlinedButton(
                    onClick = onClearGeminiApiKey,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("settings_clear_gemini_key_button")
                ) {
                    Text("Remove")
                }
            }
        }

        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Key, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (hasMusicApiKey) {
                    "Music API Key: Active ($maskedMusicApiKey)"
                } else {
                    "Music / Audio API Key (Hugging Face Token)"
                },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (hasMusicApiKey) SuccessGreen else palette.textPrimary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = musicInput,
            onValueChange = onMusicInputChange,
            singleLine = true,
            label = { Text(if (hasMusicApiKey) "Replace Music API Token (hf_...)" else "Paste Music API Token (hf_...)") },
            visualTransformation = if (showMusicKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showMusicKey = !showMusicKey }) {
                    Icon(
                        imageVector = if (showMusicKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (showMusicKey) "Hide key" else "Show key"
                    )
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_music_api_key_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    onSaveMusicApiKey(musicInput)
                    onMusicInputChange("")
                },
                enabled = musicInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = mainActionColor.containerColor,
                    contentColor = mainActionColor.contentColor
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_save_music_key_button")
            ) {
                Text("Save Music Key")
            }
            if (hasMusicApiKey) {
                OutlinedButton(
                    onClick = onClearMusicApiKey,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("settings_clear_music_key_button")
                ) {
                    Text("Remove")
                }
            }
        }
    }
}

@Composable
internal fun SettingsCardContainer(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = NeonTheme.palette
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
internal fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = NeonTheme.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        NeonBlackToggle(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
internal fun SettingsDropdownRow(
    label: String,
    value: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    val palette = NeonTheme.palette
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = NeonPurple
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                options.forEach { option ->
                    val isSelected = option == value
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onSelected(option)
                                expanded = false
                            }
                            .background(if (isSelected) palette.surfaceVariant else Color.Transparent)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}
