package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ai.AppLanguage
import com.example.model.AiVoiceOption
import com.example.model.AppGeneralSettings
import com.example.model.CustomDictionaryTerm
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsCard
import com.example.ui.components.SettingsDivider
import com.example.ui.components.SettingsHeaderBar
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.SettingsToggleRow
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun VoiceSettingsScreen(
    settings: AppGeneralSettings,
    onBack: () -> Unit,
    onUpdateSettings: (AppGeneralSettings) -> Unit,
    onPreviewVoice: (AiVoiceOption) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = NeonTheme.palette

    var showVoicePickerDialog by remember { mutableStateOf(false) }
    var showLanguagePickerDialog by remember { mutableStateOf(false) }
    var showDictionaryDialog by remember { mutableStateOf(false) }
    var showDictationHistoryDialog by remember { mutableStateOf(false) }
    var showNewTermDialog by remember { mutableStateOf(false) }
    var showMicRationaleDialog by remember { mutableStateOf(false) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdateSettings(settings.copy(backgroundConversationsEnabled = true))
            Toast.makeText(context, "Background conversations enabled", Toast.LENGTH_SHORT).show()
        } else {
            onUpdateSettings(settings.copy(backgroundConversationsEnabled = false))
            Toast.makeText(context, "Microphone permission required for background conversations", Toast.LENGTH_LONG).show()
        }
    }

    val openAssistantSettings = {
        val intents = listOf(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        var launched = false
        for (intent in intents) {
            val resolved = runCatching {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            if (resolved.isSuccess) {
                launched = true
                break
            }
        }
        if (!launched) {
            Toast.makeText(context, "Unable to open system assistant settings", Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screenBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("voice_settings_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            SettingsHeaderBar(
                title = "Voice",
                subtitle = "Speech model, language, and assistant settings",
                onBack = onBack
            )

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .weight(1f)
            ) {
                // Section 1: SPEECH ENGINE & VOICES
                item {
                    SettingsSectionHeader(title = "Speech Engine")
                    SettingsCard {
                        SettingsActionRow(
                            label = "Model",
                            value = settings.voiceModel,
                            subtitle = "Ultra-low latency conversational AI",
                            showChevron = false,
                            onClick = {},
                            testTag = "voice_setting_model"
                        )

                        SettingsDivider()

                        SettingsActionRow(
                            label = "Voice",
                            value = settings.selectedVoice.displayName,
                            subtitle = settings.selectedVoice.description,
                            showChevron = true,
                            onClick = { showVoicePickerDialog = true },
                            testTag = "voice_setting_select_voice"
                        )

                        SettingsDivider()

                        val langLabel = when (settings.voiceLanguage) {
                            AppLanguage.AUTO -> "Auto-detect"
                            else -> "${settings.voiceLanguage.displayLabel} (${settings.voiceLanguage.nativeLabel})"
                        }
                        SettingsActionRow(
                            label = "Language",
                            value = langLabel,
                            subtitle = "Supports Auto, English, Hindi, Urdu, Arabic",
                            showChevron = true,
                            onClick = { showLanguagePickerDialog = true },
                            testTag = "voice_setting_language"
                        )
                    }
                }

                // Section 2: VOCABULARY & MEMORY
                item {
                    SettingsSectionHeader(title = "Vocabulary & Memory")
                    SettingsCard {
                        SettingsActionRow(
                            label = "Dictionary",
                            value = "${settings.customDictionary.size} terms",
                            subtitle = "Custom pronunciations, names, and industry terms",
                            showChevron = true,
                            onClick = { showDictionaryDialog = true },
                            testTag = "voice_setting_dictionary"
                        )

                        SettingsDivider()

                        SettingsActionRow(
                            label = "Dictation History",
                            value = "${settings.dictationHistory.size} saved",
                            subtitle = "View and manage past transcribed speech sessions",
                            showChevron = true,
                            onClick = { showDictationHistoryDialog = true },
                            testTag = "voice_setting_dictation_history"
                        )
                    }
                }

                // Section 3: BACKGROUND & SYSTEM ASSISTANT
                item {
                    SettingsSectionHeader(title = "System & Background")
                    SettingsCard {
                        SettingsToggleRow(
                            label = "Background Conversations",
                            subtitle = "Keep listening and respond while using other apps",
                            checked = settings.backgroundConversationsEnabled,
                            onCheckedChange = { desired ->
                                if (desired) {
                                    val hasAudio = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasAudio) {
                                        onUpdateSettings(settings.copy(backgroundConversationsEnabled = true))
                                    } else {
                                        showMicRationaleDialog = true
                                    }
                                } else {
                                    onUpdateSettings(settings.copy(backgroundConversationsEnabled = false))
                                }
                            },
                            testTag = "toggle_background_conversations"
                        )

                        SettingsDivider()

                        SettingsActionRow(
                            label = "Use as Default Assistant",
                            value = "Configure",
                            subtitle = "Launch Neon Chat from power button or home assist",
                            showChevron = true,
                            onClick = openAssistantSettings,
                            testTag = "voice_setting_default_assistant"
                        )
                    }
                }
            }
        }
    }

    // 1. Voice Picker Dialog
    if (showVoicePickerDialog) {
        AlertDialog(
            onDismissRequest = { showVoicePickerDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = "Select AI Voice",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiVoiceOption.entries.forEach { voice ->
                        val isSelected = voice == settings.selectedVoice
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) palette.selectedCardBg else palette.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) NeonPurple else palette.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onUpdateSettings(settings.copy(selectedVoiceId = voice.id))
                                    showVoicePickerDialog = false
                                }
                                .testTag("voice_option_${voice.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = voice.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = voice.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }

                                IconButton(
                                    onClick = { onPreviewVoice(voice) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Preview voice",
                                        tint = NeonBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = NeonPurple,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVoicePickerDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // 2. Language Picker Dialog
    if (showLanguagePickerDialog) {
        AlertDialog(
            onDismissRequest = { showLanguagePickerDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = "Speech & Voice Language",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        val isSelected = lang == settings.voiceLanguage
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) palette.selectedCardBg else palette.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) NeonBlue else palette.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onUpdateSettings(settings.copy(voiceLanguageTag = lang.name))
                                    showLanguagePickerDialog = false
                                }
                                .testTag("voice_language_choice_${lang.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (lang == AppLanguage.AUTO) "Auto-detect Language" else lang.displayLabel,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = lang.nativeLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = NeonBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguagePickerDialog = false }) {
                    Text("Done")
                }
            }
        )
    }

    // 3. Custom Dictionary Manager Dialog
    if (showDictionaryDialog) {
        AlertDialog(
            onDismissRequest = { showDictionaryDialog = false },
            containerColor = palette.surface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Voice Dictionary",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    IconButton(
                        onClick = { showNewTermDialog = true },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("add_dictionary_term_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Term", tint = NeonPurple)
                    }
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (settings.customDictionary.isEmpty()) {
                        Text(
                            text = "No custom pronunciation terms yet. Add proper nouns, nicknames, or technical acronyms.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    } else {
                        settings.customDictionary.forEach { term ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.surfaceVariant,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = term.term,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = term.pronunciationOrDefinition,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val filtered = settings.customDictionary.filterNot { it.id == term.id }
                                            onUpdateSettings(settings.copy(customDictionary = filtered))
                                        },
                                        modifier = Modifier
                                            .size(28.dp)
                                            .testTag("delete_term_${term.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete Term",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDictionaryDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // 3b. Add Term Sub-Dialog
    if (showNewTermDialog) {
        var newWord by remember { mutableStateOf("") }
        var newGuide by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewTermDialog = false },
            containerColor = palette.surface,
            title = { Text("Add Dictionary Term", color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newWord,
                        onValueChange = { newWord = it },
                        label = { Text("Word or Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_new_dict_term")
                    )
                    OutlinedTextField(
                        value = newGuide,
                        onValueChange = { newGuide = it },
                        label = { Text("Pronunciation Guide or Meaning") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_new_dict_guide")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newWord.isNotBlank()) {
                            val newEntry = CustomDictionaryTerm(
                                id = UUID.randomUUID().toString(),
                                term = newWord.trim(),
                                pronunciationOrDefinition = newGuide.trim().ifBlank { "Custom term" }
                            )
                            onUpdateSettings(settings.copy(customDictionary = settings.customDictionary + newEntry))
                            showNewTermDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_add_dict_term")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewTermDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 4. Dictation History Dialog
    if (showDictationHistoryDialog) {
        val dateFormat = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { showDictationHistoryDialog = false },
            containerColor = palette.surface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Dictation History",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    if (settings.dictationHistory.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                onUpdateSettings(settings.copy(dictationHistory = emptyList()))
                            },
                            modifier = Modifier.testTag("clear_dictation_history_button")
                        ) {
                            Text("Clear All", color = Color(0xFFEF4444))
                        }
                    }
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (settings.dictationHistory.isEmpty()) {
                        Text(
                            text = "No voice dictations recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    } else {
                        settings.dictationHistory.take(20).forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.surfaceVariant,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.language} • ${dateFormat.format(Date(item.timestamp))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val filtered = settings.dictationHistory.filterNot { it.id == item.id }
                                            onUpdateSettings(settings.copy(dictationHistory = filtered))
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Delete Dictation",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDictationHistoryDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // 5. Microphone Rationale Dialog for Background Conversations
    if (showMicRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showMicRationaleDialog = false },
            containerColor = palette.surface,
            title = { Text("Microphone Access Required", color = palette.textPrimary) },
            text = {
                Text(
                    text = "Background Conversations require Android microphone permission to listen and respond while the app is in the background.",
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMicRationaleDialog = false
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier.testTag("allow_bg_mic_button")
                ) {
                    Text("Grant Permission")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMicRationaleDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
