package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import com.example.R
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ai.AppLanguage
import com.example.data.ApiKeyPreferencesStore
import com.example.data.AppStorageBreakdown
import com.example.model.AiVoiceOption
import com.example.model.AppThemeMode
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.ThemeColorPreference
import com.example.model.UserProfile
import com.example.model.UserSettingsState
import com.example.ui.components.AppearanceCustomizationSection
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.voice.SpeechPlaybackState
import com.google.firebase.auth.FirebaseUser

enum class SettingsSection(val title: String) {
    VOICE("Voice"),
    GENERAL("General & Language"),
    SECURITY("Security and login"),
    CODEX("Codex"),
    STORAGE("Storage"),
    CONNECTIONS("Connections"),
    APPEARANCE("Appearance"),
    CHAT_SETTINGS("Chat Settings & API Keys")
}

private data class SettingsMenuEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val testTag: String,
    val keywords: String,
    val onClick: () -> Unit
)

@Composable
fun MainSettingsHubScreen(
    userSettings: UserSettingsState,
    appThemeMode: AppThemeMode,
    selectedVoice: AiVoiceOption,
    autoSpeakResponses: Boolean,
    selectedLanguage: AppLanguage,
    themeColorPreference: ThemeColorPreference,
    themeSaveNotice: String? = null,
    hasGeminiApiKey: Boolean = false,
    maskedGeminiApiKey: String = "",
    hasMusicApiKey: Boolean = false,
    maskedMusicApiKey: String = "",
    apiKeyStatusMessage: String? = null,
    apiKeyErrorMessage: String? = null,
    initialSection: SettingsSection? = null,
    currentUser: FirebaseUser? = null,
    userProfile: UserProfile? = null,
    isGuest: Boolean = true,
    isAuthBusy: Boolean = false,
    storageBreakdown: AppStorageBreakdown = AppStorageBreakdown(),
    isClearingStorage: Boolean = false,
    storageActionNotice: String? = null,
    onBack: () -> Unit,
    onUpdateUserSettings: (UserSettingsState) -> Unit,
    onSelectAppTheme: (AppThemeMode) -> Unit,
    onSelectVoice: (AiVoiceOption) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    isHindiLocked: Boolean = selectedLanguage == AppLanguage.HINDI,
    onToggleHindiLock: (Boolean) -> Unit = { enabled ->
        onSelectLanguage(if (enabled) AppLanguage.HINDI else AppLanguage.AUTO)
    },
    onPreviewVoice: (AiVoiceOption) -> Unit = {},
    playbackState: SpeechPlaybackState = SpeechPlaybackState.Idle,
    onSelectButtonColor: (ButtonColorTarget, ButtonColorChoice) -> Unit,
    onApplyColorToAll: (ButtonColorChoice) -> Unit = {},
    onResetColors: () -> Unit,
    onDismissThemeNotice: () -> Unit = {},
    onSaveGeminiApiKey: (String) -> Unit = {},
    onClearGeminiApiKey: () -> Unit = {},
    onSaveMusicApiKey: (String) -> Unit = {},
    onClearMusicApiKey: () -> Unit = {},
    onOpenEditProfile: () -> Unit = {},
    onSwitchAccount: () -> Unit = {},
    onSignInWithGoogle: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onClearAppCache: () -> Unit = {},
    onClearAppStorage: () -> Unit = {},
    onDismissStorageNotice: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = NeonTheme.palette
    val mainActionColor = themeColorPreference.colorFor(ButtonColorTarget.MAIN_ACTION_BUTTONS)
    val context = LocalContext.current

    var activeSection by remember(initialSection) { mutableStateOf(initialSection) }
    var searchQuery by remember { mutableStateOf("") }
    var geminiInput by remember { mutableStateOf("") }
    var musicInput by remember { mutableStateOf("") }
    var showAboutDialog by remember { mutableStateOf(false) }

    val isSignedIn = !isGuest && currentUser != null
    val resolvedName: String = userProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: (if (isSignedIn) currentUser?.displayName?.takeIf { it.isNotBlank() } else null)
        ?: "Neon Guest"
    val resolvedEmail = userProfile?.email?.takeIf { it.isNotBlank() }
        ?: (if (isSignedIn) currentUser?.email?.takeIf { it.isNotBlank() } else null)
    val resolvedPhotoUrl = userProfile?.photoUrl?.takeIf { it.isNotBlank() }
        ?: (if (isSignedIn) currentUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() } else null)
    val avatarVersion = userProfile?.updatedAt?.seconds ?: 0L

    val handleBackNavigation: () -> Unit = {
        if (ApiKeyPreferencesStore.isLikelyValidGeminiKey(geminiInput)) {
            onSaveGeminiApiKey(geminiInput)
            geminiInput = ""
        }
        if (ApiKeyPreferencesStore.isLikelyValidMusicKey(musicInput)) {
            onSaveMusicApiKey(musicInput)
            musicInput = ""
        }
        if (activeSection != null) {
            activeSection = null
        } else {
            onBack()
        }
    }
    BackHandler(onBack = handleBackNavigation)

    val normalizedQuery = searchQuery.trim().lowercase()
    fun matchesQuery(title: String, subtitle: String, keywords: String): Boolean {
        if (normalizedQuery.isBlank()) return true
        return title.lowercase().contains(normalizedQuery) ||
            subtitle.lowercase().contains(normalizedQuery) ||
            keywords.lowercase().contains(normalizedQuery)
    }

    val coreRows = remember(
        selectedLanguage,
        selectedVoice,
        isHindiLocked,
        isSignedIn,
        resolvedEmail,
        userSettings.codexVersionMode,
        userSettings.codexThreadsSidebar,
        storageBreakdown
    ) {
        listOf(
            SettingsMenuEntry(
                id = "general",
                title = "General & Language",
                subtitle = "Language: ${selectedLanguage.nativeLabel} • Preferences",
                icon = Icons.Default.Tune,
                testTag = "menu_section_general",
                keywords = "general language hindi urdu english auto detect reference photos web search visual answers",
                onClick = { activeSection = SettingsSection.GENERAL }
            ),
            SettingsMenuEntry(
                id = "voice",
                title = "Voice",
                subtitle = "${selectedVoice.displayName} • ${selectedVoice.genderCategoryLabel}${if (isHindiLocked) " • Hindi Lock" else ""}",
                icon = Icons.Default.RecordVoiceOver,
                testTag = "menu_section_voice",
                keywords = "voice audio speech male female hindi lock model background assistant",
                onClick = { activeSection = SettingsSection.VOICE }
            ),
            SettingsMenuEntry(
                id = "security",
                title = "Security and login",
                subtitle = if (isSignedIn && !resolvedEmail.isNullOrBlank()) {
                    "Linked: $resolvedEmail"
                } else {
                    "Gmail login & account security"
                },
                icon = Icons.Default.Security,
                testTag = "menu_section_security",
                keywords = "security login gmail google email account verification sign in sign out password",
                onClick = { activeSection = SettingsSection.SECURITY }
            ),
            SettingsMenuEntry(
                id = "codex",
                title = "Codex",
                subtitle = "${userSettings.codexVersionMode.substringBefore(" (")} • ${userSettings.codexThreadsSidebar}",
                icon = Icons.Default.Computer,
                testTag = "menu_section_codex",
                keywords = "codex version mode threads sidebar follow up shortcut",
                onClick = { activeSection = SettingsSection.CODEX }
            ),
            SettingsMenuEntry(
                id = "storage",
                title = "Storage",
                subtitle = "${storageBreakdown.formattedTotal()} used • Clear Cache / Storage",
                icon = Icons.Default.Storage,
                testTag = "menu_section_storage",
                keywords = "storage cache clear space cleanup media data usage",
                onClick = { activeSection = SettingsSection.STORAGE }
            ),
            SettingsMenuEntry(
                id = "about",
                title = "About",
                subtitle = "NEON Chat • Created by Ayaz Bugti",
                icon = Icons.Default.Info,
                testTag = "menu_section_about",
                keywords = "about creator developer ayaz bugti version credit info",
                onClick = { showAboutDialog = true }
            )
        )
    }

    val extraRows = remember(
        appThemeMode,
        userSettings.connections.size,
        hasGeminiApiKey,
        hasMusicApiKey
    ) {
        listOf(
            SettingsMenuEntry(
                id = "appearance",
                title = "Appearance",
                subtitle = "${appThemeMode.displayName} • 15 Custom Colors & Bubbles",
                icon = Icons.Default.Palette,
                testTag = "menu_section_appearance",
                keywords = "appearance theme dark light black white color bubble button customize",
                onClick = { activeSection = SettingsSection.APPEARANCE }
            ),
            SettingsMenuEntry(
                id = "connections",
                title = "Connections",
                subtitle = "${userSettings.connections.size} active desktop nodes",
                icon = Icons.Default.QrCodeScanner,
                testTag = "menu_section_connections",
                keywords = "connections qr scan desktop node pair device",
                onClick = { activeSection = SettingsSection.CONNECTIONS }
            ),
            SettingsMenuEntry(
                id = "chat_settings",
                title = "Chat Settings & API Keys",
                subtitle = if (hasGeminiApiKey || hasMusicApiKey) {
                    "Saved API keys active • Gemini & Music"
                } else {
                    "Gemini & Music API keys"
                },
                icon = Icons.Default.Key,
                testTag = "menu_section_chat_settings",
                keywords = "chat settings api keys gemini music huggingface token",
                onClick = { activeSection = SettingsSection.CHAT_SETTINGS }
            )
        )
    }

    val showAccountRow = matchesQuery(
        title = "Account",
        subtitle = "$resolvedName ${resolvedEmail.orEmpty()}",
        keywords = "account profile photo avatar display name edit picture"
    )
    val showSwitchAccountRow = matchesQuery(
        title = "Switch account",
        subtitle = resolvedEmail ?: "Google account",
        keywords = "switch account change gmail google login user"
    )
    val filteredCoreRows = coreRows.filter { matchesQuery(it.title, it.subtitle, it.keywords) }
    val filteredExtraRows = extraRows.filter { matchesQuery(it.title, it.subtitle, it.keywords) }
    val hasAnyMatches = showAccountRow || showSwitchAccountRow ||
        filteredCoreRows.isNotEmpty() || filteredExtraRows.isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screenBackground)
            .testTag("main_settings_hub_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Header
            Surface(
                color = palette.surfaceElevated,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    IconButton(
                        onClick = handleBackNavigation,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_hub_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeSection?.title ?: "Settings",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = palette.textPrimary
                        )
                        if (activeSection != null) {
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            if (activeSection == null) {
                // Grouped Rounded-Card ChatGPT-Style Settings List
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .weight(1f)
                ) {
                    // Group 1: Top Account & Profile Card
                    if (showAccountRow || showSwitchAccountRow) {
                        item(key = "group_account") {
                            SettingsGroupedCard {
                                if (showAccountRow) {
                                    AccountProfileGroupedRow(
                                        displayName = resolvedName,
                                        email = resolvedEmail,
                                        photoUrl = resolvedPhotoUrl,
                                        avatarVersion = avatarVersion,
                                        onClick = onOpenEditProfile
                                    )
                                }
                                if (showAccountRow && showSwitchAccountRow) {
                                    HorizontalDivider(
                                        color = palette.border,
                                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                                    )
                                }
                                if (showSwitchAccountRow) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isAuthBusy, onClick = onSwitchAccount)
                                            .padding(horizontal = 16.dp, vertical = 14.dp)
                                            .testTag("settings_row_switch_account")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(palette.surfaceVariant)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.SwapHoriz,
                                                contentDescription = "Switch account",
                                                tint = palette.textPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Switch account",
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = if (isSignedIn && !resolvedEmail.isNullOrBlank()) {
                                                    "Signed in as $resolvedEmail"
                                                } else {
                                                    "Choose or sign in with Google"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isAuthBusy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = mainActionColor.containerColor
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.ChevronRight,
                                                contentDescription = null,
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Group 2: General & Language, Voice, Security and login, Codex, Storage
                    if (filteredCoreRows.isNotEmpty()) {
                        item(key = "group_core") {
                            SettingsGroupedCard {
                                filteredCoreRows.forEachIndexed { index, entry ->
                                    GroupedSettingsRow(
                                        entry = entry,
                                        iconTint = palette.textPrimary
                                    )
                                    if (index < filteredCoreRows.lastIndex) {
                                        HorizontalDivider(
                                            color = palette.border,
                                            modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Group 3: Appearance, Connections, Chat Settings & API Keys
                    if (filteredExtraRows.isNotEmpty()) {
                        item(key = "group_extra") {
                            SettingsGroupedCard {
                                filteredExtraRows.forEachIndexed { index, entry ->
                                    GroupedSettingsRow(
                                        entry = entry,
                                        iconTint = palette.textPrimary
                                    )
                                    if (index < filteredExtraRows.lastIndex) {
                                        HorizontalDivider(
                                            color = palette.border,
                                            modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!hasAnyMatches) {
                        item(key = "search_empty") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Text(
                                        text = "No settings match \"$searchQuery\"",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(onClick = { searchQuery = "" }) {
                                        Text("Clear search")
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Sticky "Search settings" Search Bar
                Surface(
                    color = palette.screenBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = palette.surfaceElevated,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search settings",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search settings",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = palette.textPrimary
                                    ),
                                    cursorBrush = SolidColor(mainActionColor.containerColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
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
                        SettingsSection.GENERAL -> {
                            item {
                                GeneralLanguageSectionContent(
                                    userSettings = userSettings,
                                    selectedLanguage = selectedLanguage,
                                    mainActionColor = mainActionColor,
                                    onSelectLanguage = onSelectLanguage,
                                    onUpdateUserSettings = onUpdateUserSettings
                                )
                            }
                        }
                        SettingsSection.VOICE -> {
                            item {
                                VoiceSectionContent(
                                    userSettings = userSettings,
                                    selectedVoice = selectedVoice,
                                    selectedLanguage = selectedLanguage,
                                    isHindiLocked = isHindiLocked,
                                    playbackState = playbackState,
                                    mainActionColor = mainActionColor,
                                    onSelectVoice = onSelectVoice,
                                    onSelectLanguage = onSelectLanguage,
                                    onToggleHindiLock = onToggleHindiLock,
                                    onPreviewVoice = onPreviewVoice,
                                    onUpdateUserSettings = onUpdateUserSettings
                                )
                            }
                        }
                        SettingsSection.SECURITY -> {
                            item {
                                SecurityLoginSectionContent(
                                    resolvedName = resolvedName,
                                    resolvedEmail = resolvedEmail,
                                    resolvedPhotoUrl = resolvedPhotoUrl,
                                    isSignedIn = isSignedIn,
                                    isAuthBusy = isAuthBusy,
                                    userSettings = userSettings,
                                    mainActionColor = mainActionColor,
                                    onSwitchAccount = onSwitchAccount,
                                    onSignInWithGoogle = onSignInWithGoogle,
                                    onSignOut = onSignOut,
                                    onUpdateUserSettings = onUpdateUserSettings
                                )
                            }
                        }
                        SettingsSection.CODEX -> {
                            item {
                                CodexSectionContent(
                                    userSettings = userSettings,
                                    onUpdateUserSettings = onUpdateUserSettings
                                )
                            }
                        }
                        SettingsSection.STORAGE -> {
                            item {
                                StorageSectionContent(
                                    storageBreakdown = storageBreakdown,
                                    isClearingStorage = isClearingStorage,
                                    storageActionNotice = storageActionNotice,
                                    mainActionColor = mainActionColor,
                                    onClearCache = onClearAppCache,
                                    onClearStorage = onClearAppStorage,
                                    onDismissNotice = onDismissStorageNotice
                                )
                            }
                        }
                        SettingsSection.CONNECTIONS -> {
                            item {
                                ConnectionsSectionContent(
                                    userSettings = userSettings,
                                    mainActionColor = mainActionColor,
                                    onUpdateUserSettings = onUpdateUserSettings
                                )
                            }
                        }
                        SettingsSection.APPEARANCE -> {
                            item {
                                AppearanceCustomizationSection(
                                    appThemeMode = appThemeMode,
                                    themeColorPreference = themeColorPreference,
                                    themeSaveNotice = themeSaveNotice,
                                    onSelectAppTheme = onSelectAppTheme,
                                    onSelectButtonColor = onSelectButtonColor,
                                    onApplyColorToAll = onApplyColorToAll,
                                    onResetColors = onResetColors,
                                    onDismissThemeNotice = onDismissThemeNotice
                                )
                            }
                        }
                        SettingsSection.CHAT_SETTINGS -> {
                            item {
                                ChatSettingsApiKeysContent(
                                    hasGeminiApiKey = hasGeminiApiKey,
                                    maskedGeminiApiKey = maskedGeminiApiKey,
                                    hasMusicApiKey = hasMusicApiKey,
                                    maskedMusicApiKey = maskedMusicApiKey,
                                    apiKeyStatusMessage = apiKeyStatusMessage,
                                    apiKeyErrorMessage = apiKeyErrorMessage,
                                    geminiInput = geminiInput,
                                    musicInput = musicInput,
                                    mainActionColor = mainActionColor,
                                    onGeminiInputChange = { geminiInput = it },
                                    onMusicInputChange = { musicInput = it },
                                    onSaveGeminiApiKey = onSaveGeminiApiKey,
                                    onClearGeminiApiKey = onClearGeminiApiKey,
                                    onSaveMusicApiKey = onSaveMusicApiKey,
                                    onClearMusicApiKey = onClearMusicApiKey
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showAboutDialog) {
            Dialog(onDismissRequest = { showAboutDialog = false }) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 340.dp)
                        .testTag("about_dialog_card")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 26.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF090C10))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_neon_star_glow),
                                contentDescription = "NEON Star",
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "NEON Chat",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 22.sp,
                                letterSpacing = (-0.3).sp
                            ),
                            color = Color(0xFF111827)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFEEF2FF)
                        ) {
                            Text(
                                text = "Created by Ayaz Bugti",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                ),
                                color = Color(0xFF4F46E5),
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .testTag("about_modal_creator")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "High-contrast AI chat, photo generation, and video storyboards powered by Google Gemini.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            ),
                            color = Color(0xFF4B5563),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF3F4F6)
                        ) {
                            Text(
                                text = "Version 1.0.0 • Production Build",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = Color(0xFF6B7280),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = { showAboutDialog = false },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF111827),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("about_dialog_close_button")
                        ) {
                            Text(
                                text = "Close",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupedCard(
    content: @Composable () -> Unit
) {
    val palette = NeonTheme.palette
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun AccountProfileGroupedRow(
    displayName: String,
    email: String?,
    photoUrl: String?,
    avatarVersion: Long,
    onClick: () -> Unit
) {
    val palette = NeonTheme.palette
    val context = LocalContext.current
    var imageFailed by remember(photoUrl, avatarVersion) { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_row_account")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(colors = listOf(NeonBlue, NeonPurple)))
        ) {
            val initial = displayName.firstOrNull()?.uppercaseChar()?.toString()
            if (!initial.isNullOrBlank()) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Account Avatar",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (!photoUrl.isNullOrBlank() && !imageFailed) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(photoUrl)
                        .crossfade(true)
                        .memoryCacheKey("${photoUrl}_$avatarVersion")
                        .build(),
                    contentDescription = "Profile Avatar",
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Account",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary
            )
            Text(
                text = if (!email.isNullOrBlank()) {
                    "$displayName • $email"
                } else {
                    "$displayName • Profile photo & name"
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun GroupedSettingsRow(
    entry: SettingsMenuEntry,
    iconTint: Color
) {
    val palette = NeonTheme.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = entry.onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(entry.testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.surfaceVariant)
        ) {
            Icon(
                imageVector = entry.icon,
                contentDescription = entry.title,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary
            )
            Text(
                text = entry.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}
