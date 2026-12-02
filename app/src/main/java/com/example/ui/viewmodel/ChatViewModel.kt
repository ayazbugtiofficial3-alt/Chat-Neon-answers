package com.example.ui.viewmodel

import android.app.Application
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
import com.example.config.CreatorIdentityConfig
import com.example.data.ChatRepository
import com.example.data.ColorPreferencesStore
import com.example.data.UserSettingsStore
import com.example.data.VoicePreferencesStore
import com.example.model.AiVoiceOption
import com.example.model.UserSettingsState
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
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
    val streamingChunk: String = "",
    val retryStatus: String? = null,
    val errorMessage: String? = null,
    val composerMode: ComposerMode = ComposerMode.CHAT,
    val pendingAttachment: PendingAttachment? = null,
    val isOnline: Boolean = true,
    val searchGroundingEnabled: Boolean = false,
    val currentUser: FirebaseUser? = null,
    val userProfile: UserProfile? = null,
    val isGuest: Boolean = true,
    val isAuthBusy: Boolean = false,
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
    val isSettingsHubOpen: Boolean = false
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val authManager = AuthManager(application)
    private val repository = ChatRepository(application)
    private val voicePreferencesStore = VoicePreferencesStore(application)
    private val colorPreferencesStore = ColorPreferencesStore(application)
    private val userSettingsStore = UserSettingsStore(application)
    private val aiService = GeminiAiService(application)
    private val musicService = MusicGenerationService(application)
    private val voiceInputManager = VoiceInputManager(application)
    private val voiceOutputManager = VoiceOutputManager(application)
    private val networkMonitor = NetworkMonitor(application)

    private val _uiState = MutableStateFlow(
        ChatUiState(
            isMusicConfigured = musicService.isConfigured(),
            appThemeMode = colorPreferencesStore.getAppThemeModeSync()
        )
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var observeMessagesJob: Job? = null
    private var observeConversationsJob: Job? = null

    init {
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
                        _uiState.value = _uiState.value.copy(
                            currentUser = null,
                            userProfile = null,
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
            // Immediate baseline from FirebaseAuth user while Firestore profile fetches
            if (_uiState.value.userProfile?.userId != user.uid) {
                _uiState.value = _uiState.value.copy(
                    userProfile = UserProfile(
                        userId = user.uid,
                        displayName = user.displayName,
                        email = user.email,
                        photoUrl = user.photoUrl?.toString()
                    )
                )
            }
            repository.ensureUserProfileInitialized(user).onSuccess { loaded ->
                if (_uiState.value.currentUser?.uid == user.uid) {
                    _uiState.value = _uiState.value.copy(userProfile = loaded)
                }
            }
        }
    }

    private fun restoreThemeAndLanguageForUser(userId: String?) {
        viewModelScope.launch {
            val cachedTheme = colorPreferencesStore.getThemePreference(userId)
            val cachedLang = colorPreferencesStore.getPreferredLanguage(userId)
            _uiState.value = _uiState.value.copy(
                themeColorPreference = cachedTheme,
                selectedSpeechLanguage = cachedLang
            )

            if (!userId.isNullOrBlank()) {
                repository.loadThemePreference(userId).onSuccess { remoteTheme ->
                    if (remoteTheme != null) {
                        _uiState.value = _uiState.value.copy(themeColorPreference = remoteTheme)
                        colorPreferencesStore.saveThemePreference(userId, remoteTheme)
                    } else {
                        repository.saveThemePreference(userId, cachedTheme)
                    }
                }
            }
        }
    }

    private fun restoreUserSettingsForUser(userId: String?) {
        viewModelScope.launch {
            val settings = userSettingsStore.getSettings(userId)
            _uiState.value = _uiState.value.copy(userSettings = settings)
        }
    }

    private fun restoreVoicePreferenceForUser(userId: String?) {
        viewModelScope.launch {
            val cached = voicePreferencesStore.getPreference(userId)
            _uiState.value = _uiState.value.copy(
                selectedVoice = cached.selectedVoice,
                autoSpeakResponses = cached.autoSpeakResponses,
                voiceIdentityConsent = cached.voiceIdentityConsent
            )

            if (!userId.isNullOrBlank()) {
                repository.loadVoicePreference(userId).onSuccess { remotePref ->
                    if (remotePref != null) {
                        _uiState.value = _uiState.value.copy(
                            selectedVoice = remotePref.selectedVoice,
                            autoSpeakResponses = remotePref.autoSpeakResponses,
                            voiceIdentityConsent = remotePref.voiceIdentityConsent
                        )
                        voicePreferencesStore.savePreference(
                            userId = userId,
                            voice = remotePref.selectedVoice,
                            autoSpeakResponses = remotePref.autoSpeakResponses,
                            voiceIdentityConsent = remotePref.voiceIdentityConsent
                        )
                    } else {
                        repository.saveVoicePreference(
                            userId = userId,
                            voice = cached.selectedVoice,
                            autoSpeakResponses = cached.autoSpeakResponses,
                            voiceIdentityConsent = cached.voiceIdentityConsent
                        )
                    }
                }
            }
        }
    }

    private fun loadConversations(userId: String?) {
        observeConversationsJob?.cancel()
        observeConversationsJob = viewModelScope.launch {
            repository.observeConversations(userId).collectLatest { list ->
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
        _uiState.value = _uiState.value.copy(isSettingsHubOpen = isOpen)
    }

    fun updateUserSettings(newState: UserSettingsState) {
        val userId = _uiState.value.currentUser?.uid
        val clean = newState.copy(userId = userId ?: "guest")
        _uiState.value = _uiState.value.copy(userSettings = clean)
        viewModelScope.launch {
            userSettingsStore.saveSettings(userId, clean)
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
            repository.observeMessages(userId, conversationId).collectLatest { messages ->
                _uiState.value = _uiState.value.copy(messages = messages)
            }
        }
    }

    fun createNewConversation(initialTitle: String = "New Conversation") {
        viewModelScope.launch {
            val userId = _uiState.value.currentUser?.uid
            val result = repository.createConversation(userId, initialTitle)
            result.onSuccess { conv ->
                selectConversation(conv)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(errorMessage = "Failed to create conversation: ${e.message}")
            }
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
        _uiState.value = _uiState.value.copy(selectedSpeechLanguage = language)
        viewModelScope.launch {
            colorPreferencesStore.savePreferredLanguage(userId, language)
        }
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
        _uiState.value = _uiState.value.copy(
            selectedVoice = voice,
            autoSpeakResponses = autoSpeakResponses,
            voiceIdentityConsent = voiceIdentityConsent
        )

        viewModelScope.launch {
            voicePreferencesStore.savePreference(
                userId = userId,
                voice = voice,
                autoSpeakResponses = autoSpeakResponses,
                voiceIdentityConsent = voiceIdentityConsent
            )

            if (!userId.isNullOrBlank()) {
                repository.saveVoicePreference(
                    userId = userId,
                    voice = voice,
                    autoSpeakResponses = autoSpeakResponses,
                    voiceIdentityConsent = voiceIdentityConsent
                ).onSuccess {
                    _uiState.value = _uiState.value.copy(
                        voiceSaveNotice = "${voice.displayName} saved to your Google account."
                    )
                }.onFailure {
                    _uiState.value = _uiState.value.copy(
                        voiceSaveNotice = "${voice.displayName} saved locally (cloud sync pending)."
                    )
                }
            } else {
                _uiState.value = _uiState.value.copy(
                    voiceSaveNotice = "${voice.displayName} saved on this device. Sign in to sync across devices."
                )
            }
        }
    }

    fun clearStoredVoiceData() {
        val userId = _uiState.value.currentUser?.uid
        voiceOutputManager.stop()
        _uiState.value = _uiState.value.copy(
            selectedVoice = AiVoiceOption.DEFAULT_VOICE,
            autoSpeakResponses = false,
            voiceIdentityConsent = false,
            voiceSaveNotice = "Voice recognition consent revoked and voice data reset to default."
        )
        viewModelScope.launch {
            voicePreferencesStore.clearVoiceIdentityData(userId)
            voicePreferencesStore.savePreference(
                userId = userId,
                voice = AiVoiceOption.DEFAULT_VOICE,
                autoSpeakResponses = false,
                voiceIdentityConsent = false
            )
            if (!userId.isNullOrBlank()) {
                repository.saveVoicePreference(
                    userId = userId,
                    voice = AiVoiceOption.DEFAULT_VOICE,
                    autoSpeakResponses = false,
                    voiceIdentityConsent = false
                )
            }
        }
    }

    fun previewVoice(voice: AiVoiceOption) {
        val current = _uiState.value.speechPlaybackState
        if (current is SpeechPlaybackState.Speaking && current.isPreview && current.voiceOption == voice) {
            voiceOutputManager.stop()
        } else {
            voiceOutputManager.previewVoice(voice)
        }
    }

    fun speakMessage(messageId: String, text: String) {
        val current = _uiState.value.speechPlaybackState
        when {
            current is SpeechPlaybackState.Speaking && current.utteranceKey == messageId -> {
                voiceOutputManager.pause()
            }
            current is SpeechPlaybackState.Paused && current.utteranceKey == messageId -> {
                voiceOutputManager.resume(_uiState.value.selectedVoice)
            }
            else -> {
                voiceOutputManager.speakMessage(messageId, text, _uiState.value.selectedVoice)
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
        voiceOutputManager.replayLast(_uiState.value.selectedVoice)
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
        _uiState.value = _uiState.value.copy(
            searchGroundingEnabled = !_uiState.value.searchGroundingEnabled
        )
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

    fun sendMessage(inputText: String, fromVoiceInput: Boolean = false) {
        val trimmed = inputText.trim()
        val attachment = _uiState.value.pendingAttachment
        if (trimmed.isEmpty() && attachment == null) return

        val conv = _uiState.value.activeConversation ?: return
        val userId = _uiState.value.currentUser?.uid
        val mode = _uiState.value.composerMode
        val grounding = _uiState.value.searchGroundingEnabled
        val currentVoice = _uiState.value.selectedVoice
        val speechLangHint = _uiState.value.selectedSpeechLanguage
        val shouldSpeakResult = _uiState.value.autoSpeakResponses || fromVoiceInput

        // Stop any active mic session before sending
        voiceInputManager.cancel()

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isGenerating = true,
                isGeneratingImage = mode == ComposerMode.IMAGE_GEN,
                streamingChunk = "",
                retryStatus = null,
                errorMessage = null
            )

            // 1. Analyze intent & language when sending text without video/audio attachment
            val canTriggerVoiceToImage = (attachment == null || attachment.type == AttachmentType.IMAGE)
            val intentResult = if (mode == ComposerMode.CHAT && canTriggerVoiceToImage && trimmed.isNotEmpty()) {
                if (fromVoiceInput) {
                    _uiState.value = _uiState.value.copy(retryStatus = "Understanding voice command...")
                    aiService.analyzeVoiceIntent(trimmed, speechLangHint)
                } else {
                    com.example.ai.MultilingualVoiceIntentAnalyzer.analyzeFast(trimmed, AppLanguage.AUTO)
                }
            } else {
                com.example.ai.VoiceIntentResult(
                    intent = if (mode == ComposerMode.IMAGE_GEN) VoiceIntentType.IMAGE_GENERATION else VoiceIntentType.QUESTION_OR_EDUCATION,
                    detectedLanguage = AppLanguage.AUTO,
                    imagePrompt = trimmed
                )
            }

            val dispatchAsImageGen = mode == ComposerMode.IMAGE_GEN ||
                (canTriggerVoiceToImage && intentResult.intent == VoiceIntentType.IMAGE_GENERATION)

            _uiState.value = _uiState.value.copy(
                isGeneratingImage = dispatchAsImageGen,
                retryStatus = null
            )

            // 2. Determine message type & save user message
            val messageType = when {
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
            repository.saveMessage(userId, conv.id, userMsg)

            if (conv.title == "New Conversation" && userDisplayText.isNotEmpty()) {
                val autoTitle = if (userDisplayText.length > 30) userDisplayText.take(30) + "..." else userDisplayText
                renameConversation(conv.id, autoTitle)
            }

            _uiState.value = _uiState.value.copy(pendingAttachment = null)

            // 2b. Check canonical Neon Chat creator identity queries when in standard chat mode
            if (!dispatchAsImageGen && attachment == null) {
                val directCreatorReply = CreatorIdentityConfig.matchDirectCreatorResponse(userDisplayText)
                if (directCreatorReply != null) {
                    val modelMsg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        conversationId = conv.id,
                        sender = ChatMessage.SENDER_MODEL,
                        text = directCreatorReply,
                        messageType = ChatMessage.TYPE_TEXT
                    )
                    repository.saveMessage(userId, conv.id, modelMsg)
                    _uiState.value = _uiState.value.copy(
                        isGenerating = false,
                        isGeneratingImage = false,
                        streamingChunk = "",
                        retryStatus = null
                    )
                    if (shouldSpeakResult) {
                        voiceOutputManager.speakMessage(modelMsg.id, directCreatorReply, currentVoice)
                    }
                    return@launch
                }
            }

            // 3. Dispatch to Real Image Generation or Multilingual Streaming Chat
            if (dispatchAsImageGen) {
                val promptForApi = intentResult.imagePrompt.ifBlank { trimmed }.ifBlank {
                    "A stunning neon cyberpunk cityscape at sunset"
                }
                val onStatus: (String) -> Unit = { status ->
                    _uiState.value = _uiState.value.copy(retryStatus = status.ifBlank { null })
                }
                val imageResult = if (attachment?.bitmap != null) {
                    aiService.editImage(attachment.bitmap, promptForApi, onStatus)
                } else {
                    aiService.generateImage(promptForApi, onStatus)
                }

                imageResult.onSuccess { bitmap ->
                    val savedUri = aiService.saveImageLocally(bitmap)
                    val captionText = localizedImageCaption(intentResult.detectedLanguage, userDisplayText)
                    val modelMsg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        conversationId = conv.id,
                        sender = ChatMessage.SENDER_MODEL,
                        text = captionText,
                        messageType = ChatMessage.TYPE_IMAGE_GEN,
                        imageUrl = savedUri
                    )
                    repository.saveMessage(userId, conv.id, modelMsg)
                    _uiState.value = _uiState.value.copy(
                        isGenerating = false,
                        isGeneratingImage = false,
                        streamingChunk = "",
                        retryStatus = null
                    )
                    if (shouldSpeakResult) {
                        voiceOutputManager.speakMessage(
                            modelMsg.id,
                            captionText,
                            currentVoice,
                            intentResult.detectedLanguage
                        )
                    }
                }.onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isGenerating = false,
                        isGeneratingImage = false,
                        streamingChunk = "",
                        retryStatus = null,
                        errorMessage = AiErrorHandler.toUserFriendlyMessage(err)
                    )
                }
            } else {
                val accumulated = StringBuilder()
                try {
                    val history = _uiState.value.messages
                    aiService.streamChatResponse(
                        prompt = userDisplayText,
                        history = history,
                        attachmentBitmap = attachment?.bitmap,
                        enableSearchGrounding = grounding,
                        voiceOption = currentVoice,
                        targetLanguage = intentResult.detectedLanguage,
                        inlineMediaBytes = attachment?.mediaBytes,
                        inlineMediaMimeType = attachment?.mimeType,
                        onStatusUpdate = { status ->
                            _uiState.value = _uiState.value.copy(retryStatus = status.ifBlank { null })
                        }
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
                        repository.saveMessage(userId, conv.id, modelMsg)
                        if (shouldSpeakResult) {
                            voiceOutputManager.speakMessage(
                                modelMsg.id,
                                finalResponseText,
                                currentVoice,
                                intentResult.detectedLanguage
                            )
                        }
                    }
                    _uiState.value = _uiState.value.copy(
                        isGenerating = false,
                        isGeneratingImage = false,
                        streamingChunk = "",
                        retryStatus = null
                    )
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
                        repository.saveMessage(userId, conv.id, modelMsg)
                    }
                    _uiState.value = _uiState.value.copy(
                        isGenerating = false,
                        isGeneratingImage = false,
                        streamingChunk = "",
                        retryStatus = null
                    )
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Chat generation failed", e)
                    _uiState.value = _uiState.value.copy(
                        isGenerating = false,
                        isGeneratingImage = false,
                        streamingChunk = "",
                        retryStatus = null,
                        errorMessage = AiErrorHandler.toUserFriendlyMessage(e)
                    )
                }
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
            streamingChunk = "",
            retryStatus = null
        )
    }

    fun regenerateLastMessage() {
        val lastUserMsg = _uiState.value.messages.lastOrNull { it.sender == ChatMessage.SENDER_USER } ?: return
        sendMessage(lastUserMsg.text)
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
        if (user == null || uid.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                profileErrorMessage = "Please sign in with Google to save your profile to Cloud Firestore."
            )
            return
        }
        val cleanName = displayName.trim()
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

            var finalPhotoUrl = _uiState.value.userProfile?.photoUrl ?: user.photoUrl?.toString()
            if (pickedImageUri != null) {
                val uploadResult = repository.uploadProfilePhoto(uid, pickedImageUri)
                if (uploadResult.isFailure) {
                    _uiState.value = _uiState.value.copy(
                        isSavingProfile = false,
                        profileErrorMessage = uploadResult.exceptionOrNull()?.localizedMessage
                            ?: "Profile photo upload failed."
                    )
                    return@launch
                }
                finalPhotoUrl = uploadResult.getOrNull()
            }

            val saveResult = repository.saveUserProfile(
                userId = uid,
                displayName = cleanName,
                photoUrl = finalPhotoUrl,
                email = _uiState.value.userProfile?.email ?: user.email
            )

            saveResult.onSuccess { updatedProfile ->
                authManager.updateAuthProfile(cleanName, finalPhotoUrl)
                _uiState.value = _uiState.value.copy(
                    userProfile = updatedProfile,
                    isSavingProfile = false,
                    profileSuccessMessage = "Profile changes saved!"
                )
                onSaved()
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isSavingProfile = false,
                    profileErrorMessage = err.localizedMessage ?: "Failed to save profile."
                )
            }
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
            googleSignInButtonColor = choice.id,
            signOutButtonColor = choice.id,
            playAudioButtonColor = choice.id,
            mainActionButtonsColor = choice.id
        )
        _uiState.value = _uiState.value.copy(
            themeColorPreference = updated,
            themeSaveNotice = "All customizable buttons updated to ${choice.displayName}"
        )
        persistThemeColorPreference(userId, updated)
    }

    fun resetButtonColorsToDefault() {
        val userId = _uiState.value.currentUser?.uid
        val updated = ThemeColorPreference.DEFAULT.sanitized(userId ?: "guest")
        _uiState.value = _uiState.value.copy(
            themeColorPreference = updated,
            themeSaveNotice = "Button colors restored to defaults"
        )
        persistThemeColorPreference(userId, updated)
    }

    fun clearThemeSaveNotice() {
        _uiState.value = _uiState.value.copy(themeSaveNotice = null)
    }

    private fun persistThemeColorPreference(userId: String?, preference: ThemeColorPreference) {
        viewModelScope.launch {
            colorPreferencesStore.saveThemePreference(userId, preference)
            if (!userId.isNullOrBlank()) {
                repository.saveThemePreference(userId, preference)
            }
        }
    }

    fun signInWithGoogle() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAuthBusy = true, errorMessage = null)
            authManager.signInWithGoogle()
                .onFailure { e ->
                    Log.w(TAG, "Sign in result failed", e)
                    _uiState.value = _uiState.value.copy(isAuthBusy = false)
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
                userProfile = null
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
