package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiErrorHandler
import com.example.ai.AppLanguage
import com.example.ai.GeminiAiService
import com.example.ai.MusicGenerationService
import com.example.ai.VoiceIntentType
import com.example.auth.AuthManager
import com.example.auth.AuthState
import com.example.auth.GoogleSignInCancelledException
import com.example.config.CreatorIdentityConfig
import com.example.data.ApiKeyPreferencesStore
import com.example.data.AppStorageBreakdown
import com.example.data.AppStorageHelper
import com.example.data.ChatRepository
import com.example.data.ColorPreferencesStore
import com.example.data.ProfileLocalStore
import com.example.data.UserSettingsStore
import com.example.data.VoicePreferencesStore
import com.example.model.AiVoiceOption
import com.example.model.UserSettingsState
import com.example.ui.screens.SettingsSection
import com.example.model.AppThemeMode
import com.example.model.AttachmentType
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.ChatMessage
import com.example.model.ComposerMode
import com.example.model.Conversation
import com.example.model.GeneratedMusicTrack
import com.example.model.PendingAttachment
import com.example.model.ThemeColorPreference
import com.example.model.UserProfile
import com.example.network.NetworkMonitor
import com.example.voice.SpeechPlaybackState
import com.example.voice.VoiceCaptureState
import com.example.voice.VoiceInputManager
import com.example.voice.VoiceOutputManager
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

private const val TAG = "ChatViewModel"

sealed interface MusicGenUiState {
    data object Idle : MusicGenUiState
    data class Loading(val status: String) : MusicGenUiState
    data class Success(val track: GeneratedMusicTrack) : MusicGenUiState
    data class Error(val message: String, val isConfigError: Boolean = false) : MusicGenUiState
}

data class ChatUiState(
    val activeConversation: Conversation? = null,
    val conversations: List<Conversation> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val isGenerating: Boolean = false,
    val isGeneratingImage: Boolean = false,
    val isGeneratingVideo: Boolean = false,
    val streamingChunk: String = "",
    val retryStatus: String? = null,
    val errorMessage: String? = null,
    val composerMode: ComposerMode = ComposerMode.CHAT,
    val pendingAttachment: PendingAttachment? = null,
    val isOnline: Boolean = true,
    val searchGroundingEnabled: Boolean = true,
    val currentUser: FirebaseUser? = null,
    val userProfile: UserProfile? = null,
    val isGuest: Boolean = true,
    val isAuthBusy: Boolean = false,
    val authErrorMessage: String? = null,
    val authSuccessNotice: String? = null,
    val isSavingProfile: Boolean = false,
    val profileErrorMessage: String? = null,
    val profileSuccessMessage: String? = null,
    val isHistoryDrawerOpen: Boolean = false,
    val previewingImageUrl: String? = null,
    val isMusicSheetOpen: Boolean = false,
    val musicGenUiState: MusicGenUiState = MusicGenUiState.Idle,
    val isMusicConfigured: Boolean = false,
    // AI Voice Preferences, Real-Time Mic Capture & Multilingual Playback
    val selectedVoice: AiVoiceOption = AiVoiceOption.DEFAULT_VOICE,
    val autoSpeakResponses: Boolean = false,
    val voiceIdentityConsent: Boolean = false,
    val isVoiceSettingsOpen: Boolean = false,
    val selectedSpeechLanguage: AppLanguage = AppLanguage.AUTO,
    val lockedReplyLanguage: AppLanguage? = null,
    val voiceCaptureState: VoiceCaptureState = VoiceCaptureState.Idle,
    val speechPlaybackState: SpeechPlaybackState = SpeechPlaybackState.Idle,
    val voiceSaveNotice: String? = null,
    // Global App Theme (Light Theme, White Theme, Black Theme) & Button Color Preferences
    val appThemeMode: AppThemeMode = AppThemeMode.LIGHT,
    val themeColorPreference: ThemeColorPreference = ThemeColorPreference.DEFAULT,
    val themeSaveNotice: String? = null,
    // Incremented when user triggers Swipe Up to Start New Chat so screen transition replays smoothly
    val newChatTransitionNonce: Int = 0,
    val userSettings: UserSettingsState = UserSettingsState(),
    val isSettingsHubOpen: Boolean = false,
    val settingsHubInitialSection: SettingsSection? = null,
    // Storage Usage & Cleanup State
    val storageBreakdown: AppStorageBreakdown = AppStorageBreakdown(),
    val isClearingStorage: Boolean = false,
    val storageActionNotice: String? = null,
    // Saved API Key state (Gemini + Music)
    val hasGeminiApiKey: Boolean = false,
    val maskedGeminiApiKey: String = "",
    val hasMusicApiKey: Boolean = false,
    val maskedMusicApiKey: String = "",
    val apiKeyStatusMessage: String? = null,
    val apiKeyErrorMessage: String? = null
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val authManager = AuthManager(application)
    private val repository = ChatRepository(application)
    private val profileLocalStore = ProfileLocalStore(application)
    private val apiKeyStore = ApiKeyPreferencesStore(application)
    private val voicePreferencesStore = VoicePreferencesStore(application)
    private val colorPreferencesStore = ColorPreferencesStore(application)
    private val userSettingsStore = UserSettingsStore(application)
    private val aiService = GeminiAiService(application, apiKeyStore)
    private val musicService = MusicGenerationService(application, apiKeyStore)
    private val voiceInputManager = VoiceInputManager(application)
    private val voiceOutputManager = VoiceOutputManager(application)
    private val networkMonitor = NetworkMonitor(application)

    private val initialApiKeys = apiKeyStore.loadSync()
    private val initialGuestProfile = profileLocalStore.loadProfile(null)
    private val initialVoicePref = voicePreferencesStore.getPreferenceSync(authManager.currentUserId)
    private val initialSpeechLanguage = colorPreferencesStore.getPreferredLanguageSync(authManager.currentUserId)
    private val initialUserSettings = userSettingsStore.getSettingsSync(authManager.currentUserId)

    private val _uiState = MutableStateFlow(
        ChatUiState(
            userProfile = initialGuestProfile,
            isMusicConfigured = initialApiKeys.isMusicConfigured,
            hasGeminiApiKey = initialApiKeys.hasValidGeminiKey,
            maskedGeminiApiKey = ApiKeyPreferencesStore.maskKey(initialApiKeys.geminiApiKey),
            hasMusicApiKey = initialApiKeys.hasValidMusicKey,
            maskedMusicApiKey = ApiKeyPreferencesStore.maskKey(initialApiKeys.effectiveMusicKey),
            selectedVoice = initialVoicePref.selectedVoice,
            autoSpeakResponses = initialVoicePref.autoSpeakResponses,
            voiceIdentityConsent = initialVoicePref.voiceIdentityConsent,
            selectedSpeechLanguage = initialSpeechLanguage,
            lockedReplyLanguage = initialSpeechLanguage.takeIf { it != AppLanguage.AUTO },
            userSettings = initialUserSettings,
            searchGroundingEnabled = initialUserSettings.webSearchEnabled,
            appThemeMode = colorPreferencesStore.getAppThemeModeSync(),
            themeColorPreference = colorPreferencesStore.getThemePreferenceSync(authManager.currentUserId)
        )
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var observeMessagesJob: Job? = null
    private var observeConversationsJob: Job? = null
    private val pendingOptimisticMessages = linkedMapOf<String, ChatMessage>()

    init {
        // Keep API key availability and masked status synchronized reactively
        viewModelScope.launch {
            apiKeyStore.config.collectLatest { cfg ->
                _uiState.value = _uiState.value.copy(
                    isMusicConfigured = cfg.isMusicConfigured,
                    hasGeminiApiKey = cfg.hasValidGeminiKey,
                    maskedGeminiApiKey = ApiKeyPreferencesStore.maskKey(cfg.geminiApiKey),
                    hasMusicApiKey = cfg.hasValidMusicKey,
                    maskedMusicApiKey = ApiKeyPreferencesStore.maskKey(cfg.effectiveMusicKey)
                )
            }
        }
        // Restore persisted global app theme without ever resetting it on login/logout
        viewModelScope.launch {
            val savedAppTheme = colorPreferencesStore.getAppThemeMode()
            _uiState.value = _uiState.value.copy(appThemeMode = savedAppTheme)
        }
        // Monitor connectivity
        viewModelScope.launch {
            networkMonitor.isOnline.collectLatest { online ->
                _uiState.value = _uiState.value.copy(isOnline = online)
            }
        }

        // Monitor live microphone speech capture state
        viewModelScope.launch {
            voiceInputManager.captureState.collectLatest { capture ->
                _uiState.value = _uiState.value.copy(voiceCaptureState = capture)
            }
        }

        // Monitor TTS speech playback state
        viewModelScope.launch {
            voiceOutputManager.playbackState.collectLatest { playback ->
                _uiState.value = _uiState.value.copy(speechPlaybackState = playback)
            }
        }

        // Monitor Auth state and restore per-user profile, voice, color, and language preferences
        viewModelScope.launch {
            authManager.authState.collectLatest { authState ->
                when (authState) {
                    is AuthState.Authenticated -> {
                        val user = authState.user
                        val switchedAccount = _uiState.value.currentUser?.uid != user.uid
                        _uiState.value = _uiState.value.copy(
                            currentUser = user,
                            isGuest = false,
                            isAuthBusy = false,
                            authErrorMessage = null,
                            activeConversation = if (switchedAccount) null else _uiState.value.activeConversation
                        )
                        restoreUserProfile(user)
                        restoreVoicePreferenceForUser(user.uid)
                        restoreThemeAndLanguageForUser(user.uid)
                        restoreUserSettingsForUser(user.uid)
                        loadConversations(user.uid)
                    }
                    is AuthState.Guest -> {
                        val wasAuthenticated = !_uiState.value.isGuest
                        val guestProfile = profileLocalStore.loadProfile(null)
                        _uiState.value = _uiState.value.copy(
                            currentUser = null,
                            userProfile = guestProfile,
                            isGuest = true,
                            isAuthBusy = false,
                            activeConversation = if (wasAuthenticated) null else _uiState.value.activeConversation
                        )
                        restoreVoicePreferenceForUser(null)
                        restoreThemeAndLanguageForUser(null)
                        restoreUserSettingsForUser(null)
                        loadConversations(null)
                    }
                    is AuthState.Error -> {
                        _uiState.value = _uiState.value.copy(
                            isAuthBusy = false,
                            authErrorMessage = authState.message,
                            errorMessage = authState.message
                        )
                    }
                    AuthState.Loading -> {
                        _uiState.value = _uiState.value.copy(isAuthBusy = true)
                    }
                }
            }
        }

        // Silent auto sign-in check only if no cached Firebase session is present
        viewModelScope.launch {
            authManager.attemptAutoSignIn()
        }
    }

    private fun restoreUserProfile(user: FirebaseUser) {
        viewModelScope.launch {
            val localProfile = profileLocalStore.loadProfile(user.uid)
            val baselineName = localProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
            val baselinePhoto = localProfile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: user.photoUrl?.toString()?.takeIf { it.isNotBlank() }
            val baselineEmail = localProfile?.email ?: user.email

            if (_uiState.value.userProfile?.userId != user.uid) {
                _uiState.value = _uiState.value.copy(
                    userProfile = UserProfile(
                        userId = user.uid,
                        displayName = baselineName,
                        email = baselineEmail,
                        photoUrl = baselinePhoto,
                        updatedAt = localProfile?.updatedAt
                    )
                )
            }

            repository.ensureUserProfileInitialized(user).onSuccess { loaded ->
                if (_uiState.value.currentUser?.uid == user.uid) {
                    val pendingProfileSync = profileLocalStore.hasPendingCloudSync(user.uid)
                    val localUpdatedMs = profileLocalStore.getUpdatedAtMsSync(user.uid)
                    val remoteUpdatedMs = loaded.updatedAt?.toDate()?.time ?: 0L
                    val preferLocalProfile = pendingProfileSync ||
                        (localProfile != null && (remoteUpdatedMs == 0L || localUpdatedMs > remoteUpdatedMs + 5_000L))

                    val hasLocalCustomAvatar = localProfile?.photoUrl?.startsWith("file://") == true &&
                        (loaded.photoUrl.isNullOrBlank() || loaded.photoUrl == user.photoUrl?.toString() || preferLocalProfile)
                    val mergedPhoto = when {
                        preferLocalProfile && !localProfile?.photoUrl.isNullOrBlank() -> localProfile?.photoUrl
                        hasLocalCustomAvatar -> localProfile?.photoUrl
                        else -> loaded.photoUrl?.takeIf { it.isNotBlank() }
                            ?: localProfile?.photoUrl?.takeIf { it.isNotBlank() }
                            ?: user.photoUrl?.toString()
                    }
                    val mergedName = if (preferLocalProfile && !localProfile?.displayName.isNullOrBlank()) {
                        localProfile?.displayName
                    } else {
                        loaded.displayName?.takeIf { it.isNotBlank() }
                            ?: localProfile?.displayName?.takeIf { it.isNotBlank() }
                            ?: user.displayName
                    }
                    val mergedEmail = loaded.email ?: localProfile?.email ?: user.email
                    val merged = loaded.copy(
                        displayName = mergedName,
                        photoUrl = mergedPhoto,
                        email = mergedEmail,
                        updatedAt = if (preferLocalProfile) localProfile?.updatedAt else (loaded.updatedAt ?: localProfile?.updatedAt)
                    )
                    profileLocalStore.saveProfile(user.uid, mergedName, mergedPhoto, mergedEmail, markPendingCloudSync = pendingProfileSync)
                    _uiState.value = _uiState.value.copy(userProfile = merged)

                    if (pendingProfileSync && !mergedName.isNullOrBlank()) {
                        repository.saveUserProfile(user.uid, mergedName, mergedPhoto, mergedEmail).onSuccess {
                            profileLocalStore.markCloudSynced(user.uid)
                        }
                    }
                }
            }
        }
    }

    private fun restoreThemeAndLanguageForUser(userId: String?) {
        val syncCached = colorPreferencesStore.getThemePreferenceSync(userId)
        val syncLang = colorPreferencesStore.getPreferredLanguageSync(userId)
        _uiState.value = _uiState.value.copy(
            themeColorPreference = syncCached,
            selectedSpeechLanguage = syncLang,
            lockedReplyLanguage = syncLang.takeIf { it != AppLanguage.AUTO }
        )
        viewModelScope.launch {
            val cachedTheme = colorPreferencesStore.getThemePreference(userId)
            val localUpdatedAtMs = colorPreferencesStore.getThemeUpdatedAtMsSync(userId)
            val pendingCloudSync = colorPreferencesStore.hasPendingThemeCloudSync(userId)
            val cachedLang = colorPreferencesStore.getPreferredLanguage(userId)
            _uiState.value = _uiState.value.copy(
                themeColorPreference = cachedTheme,
                selectedSpeechLanguage = cachedLang,
                lockedReplyLanguage = cachedLang.takeIf { it != AppLanguage.AUTO } ?: _uiState.value.lockedReplyLanguage
            )

            if (!userId.isNullOrBlank()) {
                repository.loadThemePreference(userId).onSuccess { remoteTheme ->
                    val remoteUpdatedAtMs = remoteTheme?.updatedAt?.toDate()?.time ?: 0L
                    when {
                        pendingCloudSync -> {
                            repository.saveThemePreference(userId, cachedTheme).onSuccess {
                                colorPreferencesStore.markThemeCloudSynced(userId)
                            }
                        }
                        remoteTheme != null && (localUpdatedAtMs == 0L || remoteUpdatedAtMs > localUpdatedAtMs + 5_000L) -> {
                            _uiState.value = _uiState.value.copy(themeColorPreference = remoteTheme)
                            colorPreferencesStore.saveThemePreference(
                                userId = userId,
                                preference = remoteTheme,
                                updatedAtMs = remoteUpdatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                            )
                            colorPreferencesStore.markThemeCloudSynced(userId)
                        }
                        localUpdatedAtMs > 0L -> {
                            repository.saveThemePreference(userId, cachedTheme).onSuccess {
                                colorPreferencesStore.markThemeCloudSynced(userId)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun restoreUserSettingsForUser(userId: String?) {
        val syncSettings = userSettingsStore.getSettingsSync(userId)
        _uiState.value = _uiState.value.copy(
            userSettings = syncSettings,
            searchGroundingEnabled = syncSettings.webSearchEnabled
        )
        viewModelScope.launch {
            val settings = userSettingsStore.getSettings(userId)
            val hasLocalSettings = userSettingsStore.hasLocalSettingsSync(userId)
            val localUpdatedAtMs = userSettingsStore.getUpdatedAtMsSync(userId)
            val pendingCloudSync = userSettingsStore.hasPendingCloudSync(userId)
            val hasLocalVoice = voicePreferencesStore.hasLocalPreference(userId)
            val syncedVoice = if (hasLocalVoice) {
                voicePreferencesStore.getPreference(userId).selectedVoice
            } else {
                settings.selectedVoice
            }
            _uiState.value = _uiState.value.copy(
                userSettings = settings.copy(selectedVoiceId = syncedVoice.id),
                selectedVoice = syncedVoice,
                searchGroundingEnabled = settings.webSearchEnabled
            )

            if (!userId.isNullOrBlank()) {
                repository.loadAppSettings(userId).onSuccess { remoteSettings ->
                    val remoteUpdatedAtMs = remoteSettings?.updatedAt?.toDate()?.time ?: 0L
                    when {
                        pendingCloudSync -> {
                            repository.saveAppSettings(userId, settings).onSuccess {
                                userSettingsStore.markCloudSynced(userId)
                            }
                        }
                        remoteSettings != null && (!hasLocalSettings || remoteUpdatedAtMs > localUpdatedAtMs + 5_000L) -> {
                            val mergedVoice = if (hasLocalVoice) syncedVoice else remoteSettings.selectedVoice
                            val finalRemote = remoteSettings.copy(
                                userId = userId,
                                selectedVoiceId = mergedVoice.id
                            )
                            userSettingsStore.saveSettings(
                                userId = userId,
                                state = finalRemote,
                                updatedAtMs = remoteUpdatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                                markPendingCloudSync = false
                            )
                            userSettingsStore.markCloudSynced(userId)
                            _uiState.value = _uiState.value.copy(
                                userSettings = finalRemote,
                                searchGroundingEnabled = finalRemote.webSearchEnabled
                            )
                        }
                        hasLocalSettings -> {
                            repository.saveAppSettings(userId, settings).onSuccess {
                                userSettingsStore.markCloudSynced(userId)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun restoreVoicePreferenceForUser(userId: String?) {
        val syncCached = voicePreferencesStore.getPreferenceSync(userId)
        if (voicePreferencesStore.hasLocalPreferenceSync(userId)) {
            _uiState.value = _uiState.value.copy(
                selectedVoice = syncCached.selectedVoice,
                autoSpeakResponses = syncCached.autoSpeakResponses,
                voiceIdentityConsent = syncCached.voiceIdentityConsent,
                userSettings = _uiState.value.userSettings.copy(selectedVoiceId = syncCached.selectedVoice.id)
            )
        }
        viewModelScope.launch {
            val cached = voicePreferencesStore.getPreference(userId)
            val hasLocalSaved = voicePreferencesStore.hasLocalPreference(userId)
            val localUpdatedAtMs = voicePreferencesStore.getUpdatedAtMsSync(userId)
            val pendingCloudSync = voicePreferencesStore.hasPendingCloudSync(userId)

            _uiState.value = _uiState.value.copy(
                selectedVoice = cached.selectedVoice,
                autoSpeakResponses = cached.autoSpeakResponses,
                voiceIdentityConsent = cached.voiceIdentityConsent,
                userSettings = _uiState.value.userSettings.copy(selectedVoiceId = cached.selectedVoice.id)
            )

            if (!userId.isNullOrBlank()) {
                repository.loadVoicePreference(userId).onSuccess { remotePref ->
                    val remoteUpdatedAtMs = remotePref?.updatedAt?.toDate()?.time ?: 0L
                    when {
                        pendingCloudSync -> {
                            repository.saveVoicePreference(
                                userId = userId,
                                voice = cached.selectedVoice,
                                autoSpeakResponses = cached.autoSpeakResponses,
                                voiceIdentityConsent = cached.voiceIdentityConsent
                            ).onSuccess {
                                voicePreferencesStore.markCloudSynced(userId)
                            }
                        }
                        remotePref != null && (!hasLocalSaved || remoteUpdatedAtMs > localUpdatedAtMs + 5_000L) -> {
                            _uiState.value = _uiState.value.copy(
                                selectedVoice = remotePref.selectedVoice,
                                autoSpeakResponses = remotePref.autoSpeakResponses,
                                voiceIdentityConsent = remotePref.voiceIdentityConsent,
                                userSettings = _uiState.value.userSettings.copy(selectedVoiceId = remotePref.selectedVoice.id)
                            )
                            voicePreferencesStore.savePreference(
                                userId = userId,
                                voice = remotePref.selectedVoice,
                                autoSpeakResponses = remotePref.autoSpeakResponses,
                                voiceIdentityConsent = remotePref.voiceIdentityConsent,
                                updatedAtMs = remoteUpdatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                                markPendingCloudSync = false
                            )
                            voicePreferencesStore.markCloudSynced(userId)
                        }
                        hasLocalSaved -> {
                            repository.saveVoicePreference(
                                userId = userId,
                                voice = cached.selectedVoice,
                                autoSpeakResponses = cached.autoSpeakResponses,
                                voiceIdentityConsent = cached.voiceIdentityConsent
                            ).onSuccess {
                                voicePreferencesStore.markCloudSynced(userId)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun loadConversations(userId: String?) {
        observeConversationsJob?.cancel()
        observeConversationsJob = viewModelScope.launch {
            repository.observeConversations(userId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.e(TAG, "Error observing conversations for $userId; ensuring local fallback", firestoreError ?: error)
                    if (_uiState.value.activeConversation == null) {
                        val fallbackConv = repository.createConversation(null, "New Conversation").getOrElse {
                            Conversation(
                                id = UUID.randomUUID().toString(),
                                userId = userId ?: "guest",
                                title = "New Conversation"
                            )
                        }
                        _uiState.value = _uiState.value.copy(
                            activeConversation = fallbackConv,
                            conversations = listOf(fallbackConv)
                        )
                    }
                }
                .collectLatest { list ->
                    _uiState.value = _uiState.value.copy(conversations = list)
                    if (_uiState.value.activeConversation == null) {
                        if (list.isNotEmpty()) {
                            selectConversation(list.first())
                        } else {
                            createNewConversation("New Conversation")
                        }
                    }
                }
        }
    }

    fun setSettingsHubOpen(isOpen: Boolean) {
        _uiState.value = _uiState.value.copy(
            isSettingsHubOpen = isOpen,
            settingsHubInitialSection = if (isOpen) _uiState.value.settingsHubInitialSection else null,
            apiKeyStatusMessage = if (isOpen) _uiState.value.apiKeyStatusMessage else null,
            apiKeyErrorMessage = if (isOpen) _uiState.value.apiKeyErrorMessage else null,
            storageActionNotice = if (isOpen) _uiState.value.storageActionNotice else null
        )
        if (isOpen) {
            refreshStorageUsage()
        }
    }

    fun openSettingsHub(section: SettingsSection? = null) {
        _uiState.value = _uiState.value.copy(
            isSettingsHubOpen = true,
            settingsHubInitialSection = section,
            apiKeyStatusMessage = null,
            apiKeyErrorMessage = null,
            storageActionNotice = null
        )
        refreshStorageUsage()
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            val breakdown = AppStorageHelper.inspectStorage(getApplication())
            _uiState.value = _uiState.value.copy(storageBreakdown = breakdown)
        }
    }

    fun clearAppCache() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isClearingStorage = true, storageActionNotice = null)
            val freed = AppStorageHelper.clearCache(getApplication())
            val updated = AppStorageHelper.inspectStorage(getApplication())
            val freedLabel = AppStorageBreakdown.formatBytes(freed)
            _uiState.value = _uiState.value.copy(
                storageBreakdown = updated,
                isClearingStorage = false,
                storageActionNotice = if (freed > 0L) {
                    "Cache cleared ($freedLabel freed). Profile & settings preserved."
                } else {
                    "App cache is already clean."
                }
            )
        }
    }

    fun clearAppStorage() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isClearingStorage = true, storageActionNotice = null)
            val freed = AppStorageHelper.clearMediaAndCacheStorage(getApplication())
            val updated = AppStorageHelper.inspectStorage(getApplication())
            val freedLabel = AppStorageBreakdown.formatBytes(freed)
            _uiState.value = _uiState.value.copy(
                storageBreakdown = updated,
                isClearingStorage = false,
                storageActionNotice = "Storage cleaned ($freedLabel freed). Profile, Gmail & settings saved."
            )
        }
    }

    fun clearStorageActionNotice() {
        _uiState.value = _uiState.value.copy(storageActionNotice = null)
    }

    fun clearApiKeyMessages() {
        _uiState.value = _uiState.value.copy(
            apiKeyStatusMessage = null,
            apiKeyErrorMessage = null
        )
    }

    fun saveGeminiApiKey(rawKey: String) {
        apiKeyStore.saveGeminiApiKey(rawKey).onSuccess { cfg ->
            _uiState.value = _uiState.value.copy(
                hasGeminiApiKey = cfg.hasValidGeminiKey,
                maskedGeminiApiKey = ApiKeyPreferencesStore.maskKey(cfg.geminiApiKey),
                apiKeyStatusMessage = "Gemini API key saved! Ready for images, video storyboards & chat.",
                apiKeyErrorMessage = null,
                errorMessage = null
            )
        }.onFailure { err ->
            _uiState.value = _uiState.value.copy(
                apiKeyStatusMessage = null,
                apiKeyErrorMessage = err.localizedMessage ?: "Invalid Gemini API key."
            )
        }
    }

    fun clearGeminiApiKey() {
        val cfg = apiKeyStore.clearGeminiApiKey()
        _uiState.value = _uiState.value.copy(
            hasGeminiApiKey = cfg.hasValidGeminiKey,
            maskedGeminiApiKey = "",
            apiKeyStatusMessage = "Saved Gemini API key removed (using built-in Firebase AI).",
            apiKeyErrorMessage = null
        )
    }

    fun saveMusicApiKey(rawKey: String) {
        apiKeyStore.saveMusicApiKey(rawKey).onSuccess { cfg ->
            val currentMusicState = _uiState.value.musicGenUiState
            _uiState.value = _uiState.value.copy(
                isMusicConfigured = cfg.isMusicConfigured,
                hasMusicApiKey = cfg.hasValidMusicKey,
                maskedMusicApiKey = ApiKeyPreferencesStore.maskKey(cfg.effectiveMusicKey),
                apiKeyStatusMessage = "Music API key saved! You can generate audio tracks now.",
                apiKeyErrorMessage = null,
                musicGenUiState = if (currentMusicState is MusicGenUiState.Error) MusicGenUiState.Idle else currentMusicState
            )
        }.onFailure { err ->
            _uiState.value = _uiState.value.copy(
                apiKeyStatusMessage = null,
                apiKeyErrorMessage = err.localizedMessage ?: "Invalid Music API key."
            )
        }
    }

    fun clearMusicApiKey() {
        val cfg = apiKeyStore.clearMusicApiKey()
        _uiState.value = _uiState.value.copy(
            isMusicConfigured = cfg.isMusicConfigured,
            hasMusicApiKey = cfg.hasValidMusicKey,
            maskedMusicApiKey = ApiKeyPreferencesStore.maskKey(cfg.effectiveMusicKey),
            apiKeyStatusMessage = "Saved Music API key removed.",
            apiKeyErrorMessage = null
        )
    }

    fun updateUserSettings(newState: UserSettingsState) {
        val userId = _uiState.value.currentUser?.uid
        val clean = newState.copy(
            userId = userId ?: "guest",
            backgroundConversationsEnabled = newState.backgroundConversations,
            codexThreadsOptionId = newState.codexThreadsSidebar,
            codexFollowUpBehaviorId = newState.followUpBehavior
        )
        val voiceChanged = clean.selectedVoice != _uiState.value.selectedVoice
        val nowMs = System.currentTimeMillis()
        userSettingsStore.saveSettingsSync(userId, clean, updatedAtMs = nowMs, markPendingCloudSync = true)
        _uiState.value = _uiState.value.copy(
            userSettings = clean,
            searchGroundingEnabled = clean.webSearchEnabled
        )
        viewModelScope.launch {
            userSettingsStore.saveSettings(userId, clean, updatedAtMs = nowMs, markPendingCloudSync = true)
            if (!userId.isNullOrBlank()) {
                repository.saveAppSettings(userId, clean).onSuccess {
                    userSettingsStore.markCloudSynced(userId)
                }
            }
        }
        if (voiceChanged) {
            saveVoicePreference(clean.selectedVoice)
        }
    }

    fun selectConversation(conversation: Conversation) {
        _uiState.value = _uiState.value.copy(
            activeConversation = conversation,
            isHistoryDrawerOpen = false,
            errorMessage = null
        )
        observeMessages(conversation.id)
    }

    private fun observeMessages(conversationId: String) {
        observeMessagesJob?.cancel()
        observeMessagesJob = viewModelScope.launch {
            val userId = _uiState.value.currentUser?.uid
            repository.observeMessages(userId, conversationId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.e(TAG, "Error observing messages for $conversationId", firestoreError ?: error)
                }
                .collectLatest { remoteMessages ->
                    val remoteIds = remoteMessages.map { it.id }.toSet()
                    remoteIds.forEach { pendingOptimisticMessages.remove(it) }
                    val pendingForConv = pendingOptimisticMessages.values.filter {
                        it.conversationId == conversationId && it.id !in remoteIds
                    }
                    _uiState.value = _uiState.value.copy(messages = remoteMessages + pendingForConv)
                }
        }
    }

    fun createNewConversation(initialTitle: String = "New Conversation") {
        viewModelScope.launch {
            val userId = _uiState.value.currentUser?.uid
            val result = withTimeoutOrNull(4_500L) {
                repository.createConversation(userId, initialTitle)
            }
            val conv = result?.getOrNull() ?: repository.createConversation(null, initialTitle).getOrElse {
                Conversation(
                    id = UUID.randomUUID().toString(),
                    userId = userId ?: "guest",
                    title = initialTitle.ifBlank { "New Conversation" }
                )
            }
            selectConversation(conv)
        }
    }

    fun startFreshNewChat() {
        activeGenerationJob?.cancel()
        voiceInputManager.cancel()
        voiceOutputManager.stop()

        val current = _uiState.value
        val currentConv = current.activeConversation
        val alreadyEmptyFreshChat = currentConv != null &&
            currentConv.title == "New Conversation" &&
            current.messages.isEmpty()

        _uiState.value = current.copy(
            isGenerating = false,
            isGeneratingImage = false,
            streamingChunk = "",
            retryStatus = null,
            errorMessage = null,
            composerMode = ComposerMode.CHAT,
            pendingAttachment = null,
            isHistoryDrawerOpen = false,
            previewingImageUrl = null,
            messages = emptyList(),
            newChatTransitionNonce = current.newChatTransitionNonce + 1
        )

        if (!alreadyEmptyFreshChat) {
            createNewConversation("New Conversation")
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            val userId = _uiState.value.currentUser?.uid
            repository.renameConversation(userId, conversationId, newTitle)
                .onSuccess {
                    if (_uiState.value.activeConversation?.id == conversationId) {
                        _uiState.value = _uiState.value.copy(
                            activeConversation = _uiState.value.activeConversation?.copy(title = newTitle)
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.value = _uiState.value.copy(errorMessage = "Failed to rename: ${e.message}")
                }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            val userId = _uiState.value.currentUser?.uid
            repository.deleteConversation(userId, conversationId)
                .onSuccess {
                    if (_uiState.value.activeConversation?.id == conversationId) {
                        val remaining = _uiState.value.conversations.filterNot { it.id == conversationId }
                        if (remaining.isNotEmpty()) {
                            selectConversation(remaining.first())
                        } else {
                            createNewConversation()
                        }
                    }
                }
                .onFailure { e ->
                    _uiState.value = _uiState.value.copy(errorMessage = "Failed to delete: ${e.message}")
                }
        }
    }

    // --- REAL-TIME MICROPHONE INPUT CONTROLS ---

    fun isSpeechRecognitionAvailable(): Boolean = voiceInputManager.isSpeechRecognitionAvailable()

    fun setSpeechLanguage(language: AppLanguage) {
        val userId = _uiState.value.currentUser?.uid
        colorPreferencesStore.savePreferredLanguageSync(userId, language)
        val updatedSettings = _uiState.value.userSettings.copy(
            appLanguageTag = language.nativeLabel,
            voiceLanguageTag = language.nativeLabel
        )
        val nowMs = System.currentTimeMillis()
        userSettingsStore.saveSettingsSync(userId, updatedSettings, updatedAtMs = nowMs, markPendingCloudSync = true)
        _uiState.value = _uiState.value.copy(
            selectedSpeechLanguage = language,
            lockedReplyLanguage = language.takeIf { it != AppLanguage.AUTO },
            userSettings = updatedSettings
        )
        viewModelScope.launch {
            colorPreferencesStore.savePreferredLanguage(userId, language)
            userSettingsStore.saveSettings(userId, updatedSettings, updatedAtMs = nowMs, markPendingCloudSync = true)
            if (!userId.isNullOrBlank()) {
                repository.saveAppSettings(userId, updatedSettings).onSuccess {
                    userSettingsStore.markCloudSynced(userId)
                }
            }
        }
    }

    fun setHindiVoiceLock(enabled: Boolean) {
        val target = if (enabled) AppLanguage.HINDI else AppLanguage.AUTO
        setSpeechLanguage(target)
        _uiState.value = _uiState.value.copy(
            voiceSaveNotice = if (enabled) {
                "Strict Hindi voice (hi-IN) locked."
            } else {
                "Auto language detection restored."
            }
        )
    }

    fun startVoiceListening(onRecognizedText: (text: String, isFinal: Boolean) -> Unit) {
        voiceOutputManager.interruptForUserSpeech()
        voiceInputManager.startListening(_uiState.value.selectedSpeechLanguage, onRecognizedText)
    }

    fun stopVoiceListening() {
        voiceInputManager.stopListening()
    }

    fun cancelVoiceListening() {
        voiceInputManager.cancel()
    }

    fun clearVoiceInputError() {
        voiceInputManager.clearError()
    }

    // --- VOICE SETTINGS & CONVERSATION PLAYBACK CONTROLS ---

    fun openVoiceSettings() {
        _uiState.value = _uiState.value.copy(
            isVoiceSettingsOpen = true,
            voiceSaveNotice = null
        )
    }

    fun closeVoiceSettings() {
        val currentSpeech = _uiState.value.speechPlaybackState
        if (currentSpeech is SpeechPlaybackState.Speaking && currentSpeech.isPreview) {
            voiceOutputManager.stop()
        }
        _uiState.value = _uiState.value.copy(
            isVoiceSettingsOpen = false,
            voiceSaveNotice = null
        )
    }

    fun clearVoiceSaveNotice() {
        _uiState.value = _uiState.value.copy(voiceSaveNotice = null)
    }

    fun saveVoicePreference(
        voice: AiVoiceOption,
        autoSpeakResponses: Boolean = _uiState.value.autoSpeakResponses,
        voiceIdentityConsent: Boolean = _uiState.value.voiceIdentityConsent
    ) {
        val userId = _uiState.value.currentUser?.uid
        val previousVoice = _uiState.value.selectedVoice
        val updatedUserSettings = _uiState.value.userSettings.copy(selectedVoiceId = voice.id)
        if (previousVoice != voice && _uiState.value.speechPlaybackState is SpeechPlaybackState.Speaking) {
            val active = _uiState.value.speechPlaybackState as SpeechPlaybackState.Speaking
            if (!active.isPreview) {
                voiceOutputManager.stop()
            }
        }
        val nowMs = System.currentTimeMillis()
        voicePreferencesStore.savePreferenceSync(
            userId = userId,
            voice = voice,
            autoSpeakResponses = autoSpeakResponses,
            voiceIdentityConsent = voiceIdentityConsent,
            updatedAtMs = nowMs,
            markPendingCloudSync = true
        )
        _uiState.value = _uiState.value.copy(
            selectedVoice = voice,
            autoSpeakResponses = autoSpeakResponses,
            voiceIdentityConsent = voiceIdentityConsent,
            userSettings = updatedUserSettings,
            voiceSaveNotice = "${voice.displayName} locked for all replies."
        )

        viewModelScope.launch {
            userSettingsStore.saveSettings(userId, updatedUserSettings)
            voicePreferencesStore.savePreference(
                userId = userId,
                voice = voice,
                autoSpeakResponses = autoSpeakResponses,
                voiceIdentityConsent = voiceIdentityConsent,
                updatedAtMs = nowMs,
                markPendingCloudSync = true
            )

            if (!userId.isNullOrBlank()) {
                repository.saveVoicePreference(
                    userId = userId,
                    voice = voice,
                    autoSpeakResponses = autoSpeakResponses,
                    voiceIdentityConsent = voiceIdentityConsent
                ).onSuccess {
                    voicePreferencesStore.markCloudSynced(userId)
                    _uiState.value = _uiState.value.copy(
                        voiceSaveNotice = "${voice.displayName} locked & synced to your Google account."
                    )
                }.onFailure {
                    _uiState.value = _uiState.value.copy(
                        voiceSaveNotice = "${voice.displayName} locked locally (cloud sync pending)."
                    )
                }
            } else {
                _uiState.value = _uiState.value.copy(
                    voiceSaveNotice = "${voice.displayName} locked on this device across restarts."
                )
            }
        }
    }

    fun clearStoredVoiceData() {
        val userId = _uiState.value.currentUser?.uid
        voiceOutputManager.stop()
        val resetSettings = _uiState.value.userSettings.copy(selectedVoiceId = AiVoiceOption.DEFAULT_VOICE.id)
        val nowMs = System.currentTimeMillis()
        voicePreferencesStore.savePreferenceSync(
            userId = userId,
            voice = AiVoiceOption.DEFAULT_VOICE,
            autoSpeakResponses = false,
            voiceIdentityConsent = false,
            updatedAtMs = nowMs,
            markPendingCloudSync = true
        )
        _uiState.value = _uiState.value.copy(
            selectedVoice = AiVoiceOption.DEFAULT_VOICE,
            autoSpeakResponses = false,
            voiceIdentityConsent = false,
            userSettings = resetSettings,
            voiceSaveNotice = "Voice recognition consent revoked and voice data reset to default."
        )
        viewModelScope.launch {
            userSettingsStore.saveSettings(userId, resetSettings)
            voicePreferencesStore.clearVoiceIdentityData(userId)
            voicePreferencesStore.savePreference(
                userId = userId,
                voice = AiVoiceOption.DEFAULT_VOICE,
                autoSpeakResponses = false,
                voiceIdentityConsent = false,
                updatedAtMs = nowMs,
                markPendingCloudSync = true
            )
            if (!userId.isNullOrBlank()) {
                repository.saveVoicePreference(
                    userId = userId,
                    voice = AiVoiceOption.DEFAULT_VOICE,
                    autoSpeakResponses = false,
                    voiceIdentityConsent = false
                ).onSuccess {
                    voicePreferencesStore.markCloudSynced(userId)
                }
            }
        }
    }

    fun previewVoice(voice: AiVoiceOption) {
        val current = _uiState.value.speechPlaybackState
        val activeLang = _uiState.value.lockedReplyLanguage ?: _uiState.value.selectedSpeechLanguage
        if (current is SpeechPlaybackState.Speaking && current.isPreview && current.voiceOption == voice) {
            voiceOutputManager.stop()
        } else {
            voiceOutputManager.previewVoice(voice, activeLang)
        }
    }

    fun speakMessage(messageId: String, text: String) {
        val current = _uiState.value.speechPlaybackState
        val activeLang = _uiState.value.lockedReplyLanguage ?: _uiState.value.selectedSpeechLanguage
        when {
            current is SpeechPlaybackState.Speaking && current.utteranceKey == messageId -> {
                voiceOutputManager.pause()
            }
            current is SpeechPlaybackState.Paused && current.utteranceKey == messageId -> {
                voiceOutputManager.resume(_uiState.value.selectedVoice)
            }
            else -> {
                voiceOutputManager.speakMessage(messageId, text, _uiState.value.selectedVoice, activeLang)
            }
        }
    }

    fun pauseSpeech() {
        voiceOutputManager.pause()
    }

    fun resumeSpeech() {
        voiceOutputManager.resume(_uiState.value.selectedVoice)
    }

    fun stopSpeech() {
        voiceOutputManager.stop()
    }

    fun replayLastSpeech() {
        val activeLang = _uiState.value.lockedReplyLanguage ?: _uiState.value.selectedSpeechLanguage
        voiceOutputManager.replayLast(_uiState.value.selectedVoice, activeLang)
    }

    fun dismissSpeechBanner() {
        voiceOutputManager.dismissCompleted()
    }

    fun interruptSpeechForMic() {
        voiceOutputManager.interruptForUserSpeech()
    }

    // --- EXISTING CHAT & MEDIA CONTROLS ---

    fun setComposerMode(mode: ComposerMode) {
        _uiState.value = _uiState.value.copy(composerMode = mode)
    }

    fun toggleSearchGrounding() {
        val next = !_uiState.value.searchGroundingEnabled
        val updatedSettings = _uiState.value.userSettings.copy(webSearchEnabled = next)
        _uiState.value = _uiState.value.copy(
            searchGroundingEnabled = next,
            userSettings = updatedSettings
        )
        val userId = _uiState.value.currentUser?.uid
        viewModelScope.launch {
            userSettingsStore.saveSettings(userId, updatedSettings)
        }
    }

    fun setHistoryDrawerOpen(isOpen: Boolean) {
        _uiState.value = _uiState.value.copy(isHistoryDrawerOpen = isOpen)
    }

    fun setPreviewingImageUrl(url: String?) {
        _uiState.value = _uiState.value.copy(previewingImageUrl = url)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun attachImage(uri: Uri) {
        attachMedia(uri, AttachmentType.IMAGE)
    }

    fun attachMedia(uri: Uri, type: AttachmentType) {
        viewModelScope.launch {
            try {
                val attachment = aiService.processUploadedMedia(uri, type)
                _uiState.value = _uiState.value.copy(pendingAttachment = attachment, errorMessage = null)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to attach media ($type)", e)
                _uiState.value = _uiState.value.copy(
                    errorMessage = e.localizedMessage ?: "Unable to attach the selected file."
                )
            }
        }
    }

    fun removeAttachment() {
        _uiState.value = _uiState.value.copy(pendingAttachment = null)
    }

    fun openMusicSheet() {
        _uiState.value = _uiState.value.copy(
            isMusicSheetOpen = true,
            isMusicConfigured = musicService.isConfigured()
        )
    }

    fun closeMusicSheet() {
        _uiState.value = _uiState.value.copy(isMusicSheetOpen = false)
    }

    fun generateMusic(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                musicGenUiState = MusicGenUiState.Loading("Connecting to AI Music Engine...")
            )
            val result = musicService.generateMusic(cleanPrompt) { status ->
                _uiState.value = _uiState.value.copy(
                    musicGenUiState = MusicGenUiState.Loading(status)
                )
            }
            result.onSuccess { track ->
                _uiState.value = _uiState.value.copy(
                    musicGenUiState = MusicGenUiState.Success(track)
                )
            }.onFailure { err ->
                val isConfig = err is com.example.ai.MusicNotConfiguredException
                _uiState.value = _uiState.value.copy(
                    musicGenUiState = MusicGenUiState.Error(
                        message = err.localizedMessage ?: "Music generation failed.",
                        isConfigError = isConfig
                    )
                )
            }
        }
    }

    fun shareMusicToChat(track: GeneratedMusicTrack) {
        val conv = _uiState.value.activeConversation ?: return
        val userId = _uiState.value.currentUser?.uid
        viewModelScope.launch {
            val modelMsg = ChatMessage(
                id = UUID.randomUUID().toString(),
                conversationId = conv.id,
                sender = ChatMessage.SENDER_MODEL,
                text = "Original AI Music: \"${track.prompt}\"",
                messageType = ChatMessage.TYPE_MUSIC_GEN,
                imageUrl = track.fileUri
            )
            repository.saveMessage(userId, conv.id, modelMsg)
            _uiState.value = _uiState.value.copy(isMusicSheetOpen = false)
        }
    }

    suspend fun saveMusicTrack(track: GeneratedMusicTrack): Boolean {
        return musicService.saveMusicToMediaStore(track.fileUri, track.prompt)
    }

    private suspend fun persistMessageNonBlocking(
        userId: String?,
        conversationId: String,
        message: ChatMessage
    ) {
        pendingOptimisticMessages[message.id] = message
        val currentMessages = _uiState.value.messages
        if (currentMessages.none { it.id == message.id }) {
            _uiState.value = _uiState.value.copy(messages = currentMessages + message)
        }
        val saveResult = withTimeoutOrNull(4_500L) {
            repository.saveMessage(userId, conversationId, message)
        }
        if (saveResult == null || saveResult.isFailure) {
            Log.w(
                TAG,
                "Cloud message sync timed out or deferred for ${message.id}: ${saveResult?.exceptionOrNull()?.message}"
            )
        }
    }

    fun sendMessage(
        inputText: String,
        fromVoiceInput: Boolean = false,
        forceImageMode: Boolean = false
    ) {
        val trimmed = inputText.trim()
        val attachment = _uiState.value.pendingAttachment
        if (trimmed.isEmpty() && attachment == null) return

        val userId = _uiState.value.currentUser?.uid
        val conv = _uiState.value.activeConversation ?: Conversation(
            id = UUID.randomUUID().toString(),
            userId = userId ?: "guest",
            title = "New Conversation"
        ).also { fallbackConv ->
            _uiState.value = _uiState.value.copy(
                activeConversation = fallbackConv,
                conversations = listOf(fallbackConv) + _uiState.value.conversations
            )
        }
        val mode = if (forceImageMode) ComposerMode.IMAGE_GEN else _uiState.value.composerMode
        val grounding = _uiState.value.searchGroundingEnabled
        val currentVoice = _uiState.value.selectedVoice
        val speechLangHint = _uiState.value.selectedSpeechLanguage
        val shouldSpeakResult = _uiState.value.autoSpeakResponses || fromVoiceInput

        // Stop any active mic session before sending
        voiceInputManager.cancel()

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(
                    isGenerating = true,
                    isGeneratingImage = mode == ComposerMode.IMAGE_GEN,
                    isGeneratingVideo = false,
                    streamingChunk = "",
                    retryStatus = null,
                    errorMessage = null
                )

                // 1. Analyze intent & resolve sticky conversation language (keeps Hindi locked strictly across turns)
                val stickyLanguage = if (trimmed.isNotEmpty()) {
                    com.example.ai.MultilingualVoiceIntentAnalyzer.resolveStickyConversationLanguage(
                        text = trimmed,
                        selectedSpeechLanguage = speechLangHint,
                        currentLockedLanguage = _uiState.value.lockedReplyLanguage
                    )
                } else {
                    _uiState.value.lockedReplyLanguage ?: speechLangHint
                }
                val effectiveLanguageHint = when {
                    speechLangHint != AppLanguage.AUTO -> speechLangHint
                    stickyLanguage == AppLanguage.HINDI -> AppLanguage.HINDI
                    else -> speechLangHint
                }
                val canTriggerMediaIntent = (attachment == null || attachment.type == AttachmentType.IMAGE)
                val intentResult = if (canTriggerMediaIntent && trimmed.isNotEmpty()) {
                    if (fromVoiceInput) {
                        _uiState.value = _uiState.value.copy(retryStatus = "Understanding voice command...")
                        aiService.analyzeVoiceIntent(trimmed, effectiveLanguageHint)
                    } else {
                        com.example.ai.MultilingualVoiceIntentAnalyzer.analyzeFast(trimmed, effectiveLanguageHint)
                    }
                } else {
                    com.example.ai.VoiceIntentResult(
                        intent = if (mode == ComposerMode.IMAGE_GEN) VoiceIntentType.IMAGE_GENERATION else VoiceIntentType.QUESTION_OR_EDUCATION,
                        detectedLanguage = effectiveLanguageHint,
                        imagePrompt = trimmed
                    )
                }

                val explicitSwitch = if (trimmed.isNotEmpty()) {
                    com.example.ai.MultilingualVoiceIntentAnalyzer.detectExplicitLanguageRequest(trimmed)
                } else {
                    null
                }
                val resolvedResponseLanguage = when {
                    speechLangHint != AppLanguage.AUTO -> speechLangHint
                    stickyLanguage == AppLanguage.HINDI -> AppLanguage.HINDI
                    intentResult.detectedLanguage != AppLanguage.AUTO -> intentResult.detectedLanguage
                    else -> stickyLanguage
                }
                val nextLockedLanguage = when {
                    speechLangHint != AppLanguage.AUTO -> speechLangHint
                    explicitSwitch != null -> explicitSwitch
                    resolvedResponseLanguage == AppLanguage.HINDI -> AppLanguage.HINDI
                    else -> _uiState.value.lockedReplyLanguage
                }
                if (nextLockedLanguage != _uiState.value.lockedReplyLanguage) {
                    _uiState.value = _uiState.value.copy(lockedReplyLanguage = nextLockedLanguage)
                }

                val dispatchAsVideoGen = canTriggerMediaIntent && intentResult.intent == VoiceIntentType.VIDEO_GENERATION
                val dispatchAsImageGen = !dispatchAsVideoGen && (
                    mode == ComposerMode.IMAGE_GEN ||
                        (canTriggerMediaIntent && intentResult.intent == VoiceIntentType.IMAGE_GENERATION)
                    )

                _uiState.value = _uiState.value.copy(
                    isGeneratingImage = dispatchAsImageGen,
                    isGeneratingVideo = dispatchAsVideoGen,
                    retryStatus = null
                )

                // 2. Determine message type & optimistically display + persist user message
                val messageType = when {
                    dispatchAsVideoGen -> ChatMessage.TYPE_VIDEO_QA
                    dispatchAsImageGen -> ChatMessage.TYPE_IMAGE_GEN
                    attachment?.type == AttachmentType.VIDEO -> ChatMessage.TYPE_VIDEO_QA
                    attachment?.type == AttachmentType.AUDIO -> ChatMessage.TYPE_AUDIO_QA
                    attachment != null -> ChatMessage.TYPE_PHOTO_QA
                    else -> ChatMessage.TYPE_TEXT
                }

                val userDisplayText = trimmed.ifBlank {
                    when (attachment?.type) {
                        AttachmentType.VIDEO -> "Analyze this video"
                        AttachmentType.AUDIO -> "Listen to and describe this audio"
                        AttachmentType.IMAGE -> "Analyze this photo"
                        null -> ""
                    }
                }
                val userMsg = ChatMessage(
                    id = UUID.randomUUID().toString(),
                    conversationId = conv.id,
                    sender = ChatMessage.SENDER_USER,
                    text = userDisplayText,
                    messageType = messageType,
                    imageUrl = attachment?.uri?.toString()
                )
                persistMessageNonBlocking(userId, conv.id, userMsg)

                if (conv.title == "New Conversation" && userDisplayText.isNotEmpty()) {
                    val autoTitle = if (userDisplayText.length > 30) userDisplayText.take(30) + "..." else userDisplayText
                    renameConversation(conv.id, autoTitle)
                }

                _uiState.value = _uiState.value.copy(pendingAttachment = null)

                // 2b. Check canonical Neon Chat creator identity queries when in standard chat mode
                if (!dispatchAsImageGen && !dispatchAsVideoGen && attachment == null) {
                    val directCreatorReply = CreatorIdentityConfig.matchDirectCreatorResponse(userDisplayText)
                    if (directCreatorReply != null) {
                        val modelMsg = ChatMessage(
                            id = UUID.randomUUID().toString(),
                            conversationId = conv.id,
                            sender = ChatMessage.SENDER_MODEL,
                            text = directCreatorReply,
                            messageType = ChatMessage.TYPE_TEXT
                        )
                        persistMessageNonBlocking(userId, conv.id, modelMsg)
                        if (shouldSpeakResult) {
                            voiceOutputManager.speakMessage(
                                modelMsg.id,
                                directCreatorReply,
                                currentVoice,
                                resolvedResponseLanguage
                            )
                        }
                        return@launch
                    }
                }

                // 3. Dispatch to Video Storyboard+Keyframe, Image Generation, or Streaming Chat/Video QA
                val onStatus: (String) -> Unit = { status ->
                    _uiState.value = _uiState.value.copy(retryStatus = status.ifBlank { null })
                }
                val hasSavedKey = aiService.hasSavedGeminiApiKey()

                if (dispatchAsVideoGen) {
                    val videoPrompt = intentResult.imagePrompt.ifBlank { trimmed }
                    val videoResult = aiService.generateVideoStoryboardPlan(
                        prompt = videoPrompt,
                        targetLanguage = resolvedResponseLanguage,
                        voiceOption = currentVoice,
                        attachmentBitmap = attachment?.bitmap,
                        onStatusUpdate = onStatus
                    )

                    videoResult.onSuccess { result ->
                        val savedKeyframeUri = result.keyframeBitmap?.let { bmp ->
                            aiService.saveImageLocally(bmp)
                        }
                        val fullText = when {
                            savedKeyframeUri != null && !result.keyframeErrorNote.isNullOrBlank() ->
                                "${result.storyboardText}\n\nNote: ${result.keyframeErrorNote}"
                            savedKeyframeUri == null && !result.keyframeErrorNote.isNullOrBlank() ->
                                "${result.storyboardText}\n\n_(Keyframe visual preview skipped: ${result.keyframeErrorNote})_"
                            else -> result.storyboardText
                        }
                        val modelMsg = ChatMessage(
                            id = UUID.randomUUID().toString(),
                            conversationId = conv.id,
                            sender = ChatMessage.SENDER_MODEL,
                            text = fullText,
                            messageType = if (savedKeyframeUri != null) ChatMessage.TYPE_IMAGE_GEN else ChatMessage.TYPE_TEXT,
                            imageUrl = savedKeyframeUri
                        )
                        persistMessageNonBlocking(userId, conv.id, modelMsg)
                        if (shouldSpeakResult) {
                            voiceOutputManager.speakMessage(
                                modelMsg.id,
                                result.storyboardText,
                                currentVoice,
                                resolvedResponseLanguage
                            )
                        }
                    }.onFailure { err ->
                        _uiState.value = _uiState.value.copy(
                            errorMessage = AiErrorHandler.toUserFriendlyMessage(err, hasSavedGeminiKey = hasSavedKey)
                        )
                    }
                } else if (dispatchAsImageGen) {
                    val promptForApi = intentResult.imagePrompt.ifBlank { trimmed }.ifBlank {
                        "A stunning neon cyberpunk cityscape at sunset"
                    }
                    val imageResult = if (attachment?.bitmap != null) {
                        aiService.editImage(attachment.bitmap, promptForApi, onStatus)
                    } else {
                        aiService.generateImage(promptForApi, onStatus)
                    }

                    imageResult.onSuccess { generated ->
                        val savedUri = aiService.saveImageLocally(generated.bitmap)
                        val baseCaption = localizedImageCaption(resolvedResponseLanguage, userDisplayText)
                        val fullCaption = if (!generated.fallbackNotice.isNullOrBlank()) {
                            "$baseCaption\n\nNote: ${generated.fallbackNotice}"
                        } else {
                            baseCaption
                        }
                        val modelMsg = ChatMessage(
                            id = UUID.randomUUID().toString(),
                            conversationId = conv.id,
                            sender = ChatMessage.SENDER_MODEL,
                            text = fullCaption,
                            messageType = ChatMessage.TYPE_IMAGE_GEN,
                            imageUrl = savedUri
                        )
                        persistMessageNonBlocking(userId, conv.id, modelMsg)
                        if (shouldSpeakResult) {
                            voiceOutputManager.speakMessage(
                                modelMsg.id,
                                baseCaption,
                                currentVoice,
                                resolvedResponseLanguage
                            )
                        }
                    }.onFailure { err ->
                        _uiState.value = _uiState.value.copy(
                            errorMessage = AiErrorHandler.toUserFriendlyMessage(err, hasSavedGeminiKey = hasSavedKey)
                        )
                    }
                } else {
                    val accumulated = StringBuilder()
                    try {
                        val history = _uiState.value.messages.filterNot { it.id == userMsg.id }
                        aiService.streamChatResponse(
                            prompt = userDisplayText,
                            history = history,
                            attachmentBitmap = attachment?.bitmap,
                            enableSearchGrounding = grounding,
                            voiceOption = currentVoice,
                            targetLanguage = resolvedResponseLanguage,
                            inlineMediaBytes = attachment?.mediaBytes,
                            inlineMediaMimeType = attachment?.mimeType,
                            onStatusUpdate = onStatus
                        ).collect { chunk ->
                            accumulated.append(chunk)
                            _uiState.value = _uiState.value.copy(streamingChunk = accumulated.toString())
                        }

                        val finalResponseText = accumulated.toString()
                        if (finalResponseText.isNotBlank()) {
                            val modelMsg = ChatMessage(
                                id = UUID.randomUUID().toString(),
                                conversationId = conv.id,
                                sender = ChatMessage.SENDER_MODEL,
                                text = finalResponseText,
                                messageType = messageType,
                                groundingSources = if (grounding) "[Grounding active]" else null
                            )
                            persistMessageNonBlocking(userId, conv.id, modelMsg)
                            if (shouldSpeakResult) {
                                voiceOutputManager.speakMessage(
                                    modelMsg.id,
                                    finalResponseText,
                                    currentVoice,
                                    resolvedResponseLanguage
                                )
                            }
                        }
                    } catch (e: CancellationException) {
                        val partialText = accumulated.toString()
                        if (partialText.isNotBlank()) {
                            val modelMsg = ChatMessage(
                                id = UUID.randomUUID().toString(),
                                conversationId = conv.id,
                                sender = ChatMessage.SENDER_MODEL,
                                text = "$partialText [stopped]",
                                messageType = messageType
                            )
                            persistMessageNonBlocking(userId, conv.id, modelMsg)
                        }
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Chat generation failed", e)
                        _uiState.value = _uiState.value.copy(
                            errorMessage = AiErrorHandler.toUserFriendlyMessage(e, hasSavedGeminiKey = hasSavedKey)
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected generation error", e)
                _uiState.value = _uiState.value.copy(
                    errorMessage = AiErrorHandler.toUserFriendlyMessage(
                        e,
                        hasSavedGeminiKey = aiService.hasSavedGeminiApiKey()
                    )
                )
            } finally {
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    isGeneratingImage = false,
                    isGeneratingVideo = false,
                    streamingChunk = "",
                    retryStatus = null
                )
            }
        }
    }

    private fun localizedImageCaption(language: AppLanguage, originalRequest: String): String {
        return when (language) {
            AppLanguage.HINDI -> "यहाँ आपकी तस्वीर तैयार है: \"$originalRequest\""
            AppLanguage.URDU -> "آپ کی تصویر تیار ہے: \"$originalRequest\""
            AppLanguage.ARABIC -> "تم إنشاء الصورة لـ: \"$originalRequest\""
            AppLanguage.ENGLISH, AppLanguage.AUTO -> "Generated image for: \"$originalRequest\""
        }
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        _uiState.value = _uiState.value.copy(
            isGenerating = false,
            isGeneratingImage = false,
            isGeneratingVideo = false,
            streamingChunk = "",
            retryStatus = null
        )
    }

    fun regenerateLastMessage() {
        val lastUserMsg = _uiState.value.messages.lastOrNull { it.sender == ChatMessage.SENDER_USER } ?: return
        sendMessage(
            inputText = lastUserMsg.text,
            forceImageMode = lastUserMsg.messageType == ChatMessage.TYPE_IMAGE_GEN
        )
    }

    fun updateMessageFeedback(messageId: String, isLiked: Boolean?, isDisliked: Boolean?) {
        viewModelScope.launch {
            val conv = _uiState.value.activeConversation ?: return@launch
            val userId = _uiState.value.currentUser?.uid
            repository.updateMessageFeedback(userId, conv.id, messageId, isLiked, isDisliked)
        }
    }

    fun deleteMessage(messageId: String) {
        val conv = _uiState.value.activeConversation ?: return
        val userId = _uiState.value.currentUser?.uid
        val playback = _uiState.value.speechPlaybackState
        val activeUtteranceKey = when (playback) {
            is SpeechPlaybackState.Speaking -> playback.utteranceKey
            is SpeechPlaybackState.Paused -> playback.utteranceKey
            is SpeechPlaybackState.Completed -> playback.utteranceKey
            else -> null
        }
        if (activeUtteranceKey == messageId) {
            voiceOutputManager.stop()
        }

        pendingOptimisticMessages.remove(messageId)
        val remaining = _uiState.value.messages.filterNot { it.id == messageId }
        _uiState.value = _uiState.value.copy(messages = remaining)

        viewModelScope.launch {
            repository.deleteMessage(
                userId = userId,
                conversationId = conv.id,
                messageId = messageId,
                remainingCountHint = remaining.size
            ).onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Could not delete message: ${err.localizedMessage ?: "Please try again."}"
                )
            }
        }
    }

    fun clearCurrentConversationMessages() {
        val conv = _uiState.value.activeConversation ?: return
        val userId = _uiState.value.currentUser?.uid
        activeGenerationJob?.cancel()
        voiceOutputManager.stop()
        pendingOptimisticMessages.values.removeAll { it.conversationId == conv.id }

        _uiState.value = _uiState.value.copy(
            messages = emptyList(),
            isGenerating = false,
            isGeneratingImage = false,
            streamingChunk = "",
            retryStatus = null,
            errorMessage = null
        )

        viewModelScope.launch {
            repository.clearConversationMessages(
                userId = userId,
                conversationId = conv.id
            ).onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Could not clear messages: ${err.localizedMessage ?: "Please try again."}"
                )
            }
        }
    }

    fun setAppThemeMode(mode: AppThemeMode) {
        _uiState.value = _uiState.value.copy(
            appThemeMode = mode,
            themeSaveNotice = "${mode.displayName} applied and saved"
        )
        viewModelScope.launch {
            colorPreferencesStore.saveAppThemeMode(mode)
        }
    }

    // --- PROFILE EDITING & THEME COLOR CUSTOMIZATION ---

    fun clearProfileMessages() {
        _uiState.value = _uiState.value.copy(
            profileErrorMessage = null,
            profileSuccessMessage = null
        )
    }

    fun saveUserProfile(
        displayName: String,
        pickedImageUri: Uri?,
        onSaved: () -> Unit = {}
    ) {
        val user = _uiState.value.currentUser
        val uid = user?.uid
        val scopeId = uid ?: "guest"
        val cleanName = displayName.trim().ifBlank {
            _uiState.value.userProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: user?.displayName?.takeIf { it.isNotBlank() }
                ?: if (pickedImageUri != null) "Neon User" else ""
        }
        if (cleanName.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                profileErrorMessage = "Please enter your display name."
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSavingProfile = true,
                profileErrorMessage = null,
                profileSuccessMessage = null
            )

            var finalPhotoUrl = _uiState.value.userProfile?.photoUrl ?: user?.photoUrl?.toString()
            if (pickedImageUri != null) {
                val localAvatarResult = profileLocalStore.savePickedAvatarLocally(scopeId, pickedImageUri)
                if (localAvatarResult.isFailure) {
                    _uiState.value = _uiState.value.copy(
                        isSavingProfile = false,
                        profileErrorMessage = localAvatarResult.exceptionOrNull()?.localizedMessage
                            ?: "Unable to process selected profile image."
                    )
                    return@launch
                }
                finalPhotoUrl = localAvatarResult.getOrNull()
            }

            val currentEmail = _uiState.value.userProfile?.email ?: user?.email
            // Save synchronously to local store with pending cloud flag so TopBar/Drawer/Settings update immediately and survive restarts
            val immediateProfile = profileLocalStore.saveProfile(
                userId = scopeId,
                displayName = cleanName,
                photoUrl = finalPhotoUrl,
                email = currentEmail,
                markPendingCloudSync = !uid.isNullOrBlank()
            )
            _uiState.value = _uiState.value.copy(userProfile = immediateProfile)

            if (!uid.isNullOrBlank()) {
                var cloudPhotoUrl = finalPhotoUrl
                if (pickedImageUri != null) {
                    val uploadResult = repository.uploadProfilePhoto(uid, pickedImageUri)
                    if (uploadResult.isSuccess) {
                        cloudPhotoUrl = uploadResult.getOrNull()
                    } else {
                        Log.w(TAG, "Cloud Storage upload skipped/failed; keeping durable local avatar: ${uploadResult.exceptionOrNull()?.message}")
                    }
                }

                repository.saveUserProfile(
                    userId = uid,
                    displayName = cleanName,
                    photoUrl = cloudPhotoUrl,
                    email = currentEmail
                ).onSuccess { synced ->
                    val merged = profileLocalStore.saveProfile(
                        userId = uid,
                        displayName = synced.displayName ?: cleanName,
                        photoUrl = cloudPhotoUrl ?: finalPhotoUrl,
                        email = currentEmail,
                        markPendingCloudSync = false
                    )
                    authManager.updateAuthProfile(cleanName, cloudPhotoUrl?.takeIf { it.startsWith("http") })
                    _uiState.value = _uiState.value.copy(userProfile = merged)
                }.onFailure { err ->
                    Log.w(TAG, "Firestore profile sync failed; kept local update: ${err.message}")
                }
            }

            _uiState.value = _uiState.value.copy(
                isSavingProfile = false,
                profileSuccessMessage = "Profile changes saved!"
            )
            onSaved()
        }
    }

    fun updateButtonColor(target: ButtonColorTarget, choice: ButtonColorChoice) {
        val userId = _uiState.value.currentUser?.uid
        val updated = _uiState.value.themeColorPreference
            .withTargetColor(target, choice)
            .sanitized(userId ?: "guest")

        _uiState.value = _uiState.value.copy(
            themeColorPreference = updated,
            themeSaveNotice = "${target.displayName} updated to ${choice.displayName}"
        )

        persistThemeColorPreference(userId, updated)
    }

    fun applyColorToAllButtons(choice: ButtonColorChoice) {
        val userId = _uiState.value.currentUser?.uid
        val updated = ThemeColorPreference(
            userId = userId ?: "guest",
            sendButtonColor = choice.id,
            plusButtonColor = choice.id,
            chatBubbleColor = choice.id,
            googleSignInButtonColor = choice.id,
            signOutButtonColor = choice.id,
            playAudioButtonColor = choice.id,
            mainActionButtonsColor = choice.id
        )
        _uiState.value = _uiState.value.copy(
            themeColorPreference = updated,
            themeSaveNotice = "All customizable elements updated to ${choice.displayName}"
        )
        persistThemeColorPreference(userId, updated)
    }

    fun resetButtonColorsToDefault() {
        val userId = _uiState.value.currentUser?.uid
        val updated = ThemeColorPreference.DEFAULT.sanitized(userId ?: "guest")
        _uiState.value = _uiState.value.copy(
            themeColorPreference = updated,
            themeSaveNotice = "All colors restored to defaults"
        )
        persistThemeColorPreference(userId, updated)
    }

    fun clearThemeSaveNotice() {
        _uiState.value = _uiState.value.copy(themeSaveNotice = null)
    }

    private fun persistThemeColorPreference(userId: String?, preference: ThemeColorPreference) {
        val nowMs = System.currentTimeMillis()
        colorPreferencesStore.saveThemePreferenceSync(userId, preference, updatedAtMs = nowMs, markPendingCloudSync = true)
        viewModelScope.launch {
            colorPreferencesStore.saveThemePreference(userId, preference, updatedAtMs = nowMs)
            if (!userId.isNullOrBlank()) {
                repository.saveThemePreference(userId, preference).onSuccess {
                    colorPreferencesStore.markThemeCloudSynced(userId)
                }
            }
        }
    }

    fun clearAuthMessages() {
        authManager.clearAuthError()
        _uiState.value = _uiState.value.copy(
            authErrorMessage = null,
            authSuccessNotice = null
        )
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isAuthBusy = true,
                errorMessage = null,
                authErrorMessage = null,
                authSuccessNotice = null,
                profileErrorMessage = null
            )
            authManager.signInWithGoogle(activityContext)
                .onSuccess { user ->
                    val identity = user.email ?: user.displayName ?: "Google Account"
                    _uiState.value = _uiState.value.copy(
                        isAuthBusy = false,
                        authErrorMessage = null,
                        profileErrorMessage = null,
                        authSuccessNotice = "Signed in as $identity — all features unlocked!"
                    )
                }
                .onFailure { e ->
                    Log.w(TAG, "Sign in result failed: ${e.message}", e)
                    if (e is GoogleSignInCancelledException) {
                        _uiState.value = _uiState.value.copy(
                            isAuthBusy = false,
                            authErrorMessage = null
                        )
                    } else {
                        val msg = e.localizedMessage ?: "Google Sign-In failed. Please try again."
                        _uiState.value = _uiState.value.copy(
                            isAuthBusy = false,
                            authErrorMessage = msg,
                            profileErrorMessage = msg,
                            errorMessage = msg
                        )
                    }
                }
        }
    }

    fun switchGoogleAccount(activityContext: Context) {
        voiceInputManager.cancel()
        voiceOutputManager.stop()
        activeGenerationJob?.cancel()
        observeMessagesJob?.cancel()
        observeConversationsJob?.cancel()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isAuthBusy = true,
                errorMessage = null,
                authErrorMessage = null,
                authSuccessNotice = null,
                profileErrorMessage = null
            )
            authManager.signOut()
            authManager.signInWithGoogle(activityContext)
                .onSuccess { user ->
                    val identity = user.email ?: user.displayName ?: "Google Account"
                    _uiState.value = _uiState.value.copy(
                        isAuthBusy = false,
                        authErrorMessage = null,
                        profileErrorMessage = null,
                        authSuccessNotice = "Switched account to $identity"
                    )
                }
                .onFailure { e ->
                    Log.w(TAG, "Switch account result: ${e.message}", e)
                    if (e is GoogleSignInCancelledException) {
                        _uiState.value = _uiState.value.copy(
                            isAuthBusy = false,
                            authErrorMessage = null
                        )
                    } else {
                        val msg = e.localizedMessage ?: "Unable to switch Google account. Please try again."
                        _uiState.value = _uiState.value.copy(
                            isAuthBusy = false,
                            authErrorMessage = msg,
                            profileErrorMessage = msg,
                            errorMessage = msg
                        )
                    }
                }
        }
    }

    fun signOut() {
        voiceInputManager.cancel()
        voiceOutputManager.stop()
        activeGenerationJob?.cancel()
        observeMessagesJob?.cancel()
        observeConversationsJob?.cancel()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isAuthBusy = true,
                activeConversation = null,
                conversations = emptyList(),
                messages = emptyList(),
                userProfile = null,
                authErrorMessage = null,
                authSuccessNotice = null
            )
            authManager.signOut()
        }
    }

    fun continueAsGuest() {
        authManager.continueAsGuest()
    }

    override fun onCleared() {
        voiceInputManager.shutdown()
        voiceOutputManager.shutdown()
        super.onCleared()
    }
}
