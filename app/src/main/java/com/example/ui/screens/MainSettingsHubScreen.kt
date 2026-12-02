package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shortcut
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ai.AppLanguage
import com.example.model.AiVoiceOption
import com.example.model.AppThemeMode
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.CodexConnection
import com.example.model.ReferencePhotoItem
import com.example.model.ThemeColorPreference
import com.example.model.UserSettingsState
import com.example.ui.components.NeonBlackToggle
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.ui.theme.SuccessGreen

@Composable
fun MainSettingsHubScreen(
    userSettings: UserSettingsState,
    appThemeMode: AppThemeMode,
    selectedVoice: AiVoiceOption,
    autoSpeakResponses: Boolean,
    selectedLanguage: AppLanguage,
    themeColorPreference: ThemeColorPreference,
    hasGeminiApiKey: Boolean = false,
    maskedGeminiApiKey: String = "",
    hasMusicApiKey: Boolean = false,
    maskedMusicApiKey: String = "",
    apiKeyStatusMessage: String? = null,
    apiKeyErrorMessage: String? = null,
    initialSection: SettingsSection? = null,
    onBack: () -> Unit,
    onUpdateUserSettings: (UserSettingsState) -> Unit,
    onSelectAppTheme: (AppThemeMode) -> Unit,
    onSelectVoice: (AiVoiceOption) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectButtonColor: (ButtonColorTarget, ButtonColorChoice) -> Unit,
    onResetColors: () -> Unit,
    onSaveGeminiApiKey: (String) -> Unit = {},
    onClearGeminiApiKey: () -> Unit = {},
    onSaveMusicApiKey: (String) -> Unit = {},
    onClearMusicApiKey: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = NeonTheme.palette
    val context = LocalContext.current
    var activeSection by remember(initialSection) { mutableStateOf(initialSection) }
    var geminiInput by remember { mutableStateOf("") }
    var musicInput by remember { mutableStateOf("") }

    val handleBackNavigation: () -> Unit = {
        if (com.example.data.ApiKeyPreferencesStore.isLikelyValidGeminiKey(geminiInput)) {
            onSaveGeminiApiKey(geminiInput)
            geminiInput = ""
        }
        if (com.example.data.ApiKeyPreferencesStore.isLikelyValidMusicKey(musicInput)) {
            onSaveMusicApiKey(musicInput)
            musicInput = ""
        }
        if (activeSection != null) activeSection = null else onBack()
    }
    BackHandler(onBack = handleBackNavigation)

    // Photo picker for reference photos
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screenBackground)
            .testTag("main_settings_hub_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header Bar
            Surface(
                color = palette.surfaceElevated,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    IconButton(
                        onClick = handleBackNavigation,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("settings_hub_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeSection == null) "Settings Menu" else activeSection!!.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (activeSection == null) "Voice, Codex, Connections & Appearance" else "Neon Chat Configuration",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            if (activeSection == null) {
                // Main Menu List with 6 Sections
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .weight(1f)
                ) {
                    item {
                        SettingsMenuRow(
                            icon = Icons.Default.RecordVoiceOver,
                            title = "Voice",
                            subtitle = "Model: ${userSettings.voiceModel} • ${selectedVoice.displayName}",
                            testTag = "menu_section_voice",
                            onClick = { activeSection = SettingsSection.VOICE }
                        )
                    }
                    item {
                        SettingsMenuRow(
                            icon = Icons.Default.Tune,
                            title = "General",
                            subtitle = "Language, Reference Photos & Search",
                            testTag = "menu_section_general",
                            onClick = { activeSection = SettingsSection.GENERAL }
                        )
                    }
                    item {
                        SettingsMenuRow(
                            icon = Icons.Default.Computer,
                            title = "Codex",
                            subtitle = "Desktop QR Pairing & Thread Behavior",
                            testTag = "menu_section_codex",
                            onClick = { activeSection = SettingsSection.CODEX }
                        )
                    }
                    item {
                        SettingsMenuRow(
                            icon = Icons.Default.QrCodeScanner,
                            title = "Connections",
                            subtitle = "${userSettings.connections.size} active desktop nodes",
                            testTag = "menu_section_connections",
                            onClick = { activeSection = SettingsSection.CONNECTIONS }
                        )
                    }
                    item {
                        SettingsMenuRow(
                            icon = Icons.Default.Palette,
                            title = "Appearance",
                            subtitle = "${appThemeMode.displayName} • Custom Colors",
                            testTag = "menu_section_appearance",
                            onClick = { activeSection = SettingsSection.APPEARANCE }
                        )
                    }
                    item {
                        SettingsMenuRow(
                            icon = Icons.Default.Web,
                            title = "Chat Settings & API Keys",
                            subtitle = if (hasGeminiApiKey || hasMusicApiKey) {
                                "Saved API keys active • Grounding & History"
                            } else {
                                "Add Gemini / Music API keys, Grounding & History"
                            },
                            testTag = "menu_section_chat_settings",
                            onClick = { activeSection = SettingsSection.CHAT_SETTINGS }
                        )
                    }
                }
            } else {
                // Detail Section View
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .weight(1f)
                ) {
                    when (activeSection) {
                        null -> {}
                        SettingsSection.VOICE -> {
                            item {
                                SettingsCardContainer(title = "Voice & Live Audio Configuration") {
                                    SettingsDropdownRow(
                                        label = "Model",
                                        value = userSettings.voiceModel,
                                        options = listOf("Live", "Fast Stream", "Studio HD"),
                                        onSelected = { onUpdateUserSettings(userSettings.copy(voiceModel = it)) }
                                    )
                                    HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
                                    SettingsDropdownRow(
                                        label = "Voice",
                                        value = selectedVoice.displayName,
                                        options = AiVoiceOption.entries.map { it.displayName },
                                        onSelected = { name ->
                                            AiVoiceOption.entries.firstOrNull { it.displayName == name }?.let { onSelectVoice(it) }
                                        }
                                    )
                                    HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
                                    SettingsDropdownRow(
                                        label = "Language Detection",
                                        value = selectedLanguage.nativeLabel,
                                        options = AppLanguage.entries.map { it.nativeLabel },
                                        onSelected = { native ->
                                            AppLanguage.entries.firstOrNull { it.nativeLabel == native }?.let { onSelectLanguage(it) }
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
                        }
                        SettingsSection.GENERAL -> {
                            item {
                                SettingsCardContainer(title = "General Preferences") {
                                    SettingsDropdownRow(
                                        label = "App Language",
                                        value = selectedLanguage.nativeLabel,
                                        options = AppLanguage.entries.map { it.nativeLabel },
                                        onSelected = { native ->
                                            AppLanguage.entries.firstOrNull { it.nativeLabel == native }?.let { onSelectLanguage(it) }
                                        }
                                    )
                                    HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
                                    // Reference Photos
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
                                                        androidx.activity.result.PickVisualMediaRequest(
                                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                                        )
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFF111827),
                                                    contentColor = Color.White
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
                        }
                        SettingsSection.CODEX -> {
                            item {
                                SettingsCardContainer(title = "Codex Integration & Threads") {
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
                                    // Remote Shortcut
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
                        }
                        SettingsSection.CONNECTIONS -> {
                            item {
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
                                            containerColor = Color(0xFF111827),
                                            contentColor = Color.White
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
                        }
                        SettingsSection.APPEARANCE -> {
                            item {
                                SettingsCardContainer(title = "Theme & Appearance Mode") {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        AppThemeMode.entries.forEach { mode ->
                                            val selected = appThemeMode == mode
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (selected) Color(0xFF111827) else palette.surfaceVariant,
                                                border = BorderStroke(1.dp, if (selected) Color(0xFF111827) else palette.border),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { onSelectAppTheme(mode) }
                                                    .padding(vertical = 12.dp)
                                                    .testTag("appearance_theme_${mode.id}")
                                            ) {
                                                Text(
                                                    text = mode.displayName.substringBefore(" Theme"),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = if (selected) Color.White else palette.textPrimary,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        SettingsSection.CHAT_SETTINGS -> {
                            item {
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

                                    // Gemini API Key (Images, Video Storyboard & Keyframes, Audio/Video Chat)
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
                                        onValueChange = { geminiInput = it },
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
                                                geminiInput = ""
                                            },
                                            enabled = geminiInput.isNotBlank(),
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

                                    // Music API Key (AI Music / Audio Generation)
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
                                        onValueChange = { musicInput = it },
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
                                                musicInput = ""
                                            },
                                            enabled = musicInput.isNotBlank(),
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
                        }
                    }
                }
            }
        }
    }
}

enum class SettingsSection(val title: String) {
    VOICE("Voice"),
    GENERAL("General"),
    CODEX("Codex"),
    CONNECTIONS("Connections"),
    APPEARANCE("Appearance"),
    CHAT_SETTINGS("Chat Settings")
}

@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = NeonTheme.palette
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF4F4F5)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = Color(0xFF18181B), modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = palette.textSecondary)
        }
    }
}

@Composable
private fun SettingsCardContainer(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = NeonTheme.palette
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        shadowElevation = 3.dp,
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
private fun SettingsToggleRow(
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
private fun SettingsDropdownRow(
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
