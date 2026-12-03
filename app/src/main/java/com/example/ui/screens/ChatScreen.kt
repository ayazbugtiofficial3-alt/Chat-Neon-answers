package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AttachmentType
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.ChatMessage
import com.example.model.GeneratedMusicTrack
import com.example.ui.components.ChatInputBar
import com.example.ui.components.ChatMessageItem
import com.example.ui.components.ChatTopBar
import com.example.ui.components.ClearAllMessagesConfirmDialog
import com.example.ui.components.DeleteMessageConfirmDialog
import com.example.ui.components.HistoryDrawerContent
import com.example.ui.components.ImagePreviewDialog
import com.example.ui.components.MakeMusicSheet
import com.example.ui.components.MessageLongPressOverlay
import com.example.ui.components.PlusActionOverlay
import com.example.ui.components.StreamingMessageItem
import com.example.ui.components.SwipeUpNewChatDock
import com.example.ui.components.VipInfoDialog
import com.example.ui.components.VoiceSettingsSheet
import com.example.ui.components.saveImageToMediaStore
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.ChatViewModel
import com.example.voice.SpeechPlaybackState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val palette = NeonTheme.palette

    var showProfileSettings by remember { mutableStateOf(false) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showVipDialog by remember { mutableStateOf(false) }
    var isPlusMenuOpen by remember { mutableStateOf(false) }
    var selectedMessageForMenu by remember { mutableStateOf<ChatMessage?>(null) }
    var messagePendingDelete by remember { mutableStateOf<ChatMessage?>(null) }
    var showClearAllMessagesConfirm by remember { mutableStateOf(false) }
    var showTextCopiedNotice by remember { mutableStateOf(false) }
    var showNewChatBanner by remember { mutableStateOf(false) }

    LaunchedEffect(showTextCopiedNotice) {
        if (showTextCopiedNotice) {
            delay(2200L)
            showTextCopiedNotice = false
        }
    }

    LaunchedEffect(showNewChatBanner) {
        if (showNewChatBanner) {
            delay(1500L)
            showNewChatBanner = false
        }
    }

    LaunchedEffect(uiState.authSuccessNotice) {
        val notice = uiState.authSuccessNotice
        if (!notice.isNullOrBlank()) {
            Toast.makeText(context, notice, Toast.LENGTH_LONG).show()
        }
    }

    // Zero-permission Android Photo Picker for Images
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachMedia(uri, AttachmentType.IMAGE)
        }
    }

    // Zero-permission Android Photo Picker for Videos
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachMedia(uri, AttachmentType.VIDEO)
        }
    }

    // System Audio Document Picker
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.attachMedia(uri, AttachmentType.AUDIO)
        }
    }

    // Sync drawer open state
    LaunchedEffect(uiState.isHistoryDrawerOpen) {
        if (uiState.isHistoryDrawerOpen) {
            drawerState.open()
        } else {
            drawerState.close()
        }
    }

    LaunchedEffect(drawerState.isOpen) {
        if (!drawerState.isOpen && uiState.isHistoryDrawerOpen) {
            viewModel.setHistoryDrawerOpen(false)
        }
    }

    // Handle back button for drawer or popup when full-screen profile views are closed
    BackHandler(
        enabled = (drawerState.isOpen || isPlusMenuOpen) &&
            !showProfileSettings &&
            !showEditProfile &&
            selectedMessageForMenu == null
    ) {
        if (isPlusMenuOpen) {
            isPlusMenuOpen = false
        } else {
            scope.launch { drawerState.close() }
            viewModel.setHistoryDrawerOpen(false)
        }
    }

    // Auto-scroll on new message or streaming token
    LaunchedEffect(uiState.messages.size, uiState.streamingChunk) {
        if (uiState.messages.isNotEmpty() || uiState.isGenerating) {
            val targetIndex = (uiState.messages.size + if (uiState.isGenerating) 1 else 0) - 1
            if (targetIndex >= 0) {
                listState.animateScrollToItem(targetIndex)
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            HistoryDrawerContent(
                conversations = uiState.conversations,
                activeConversation = uiState.activeConversation,
                currentUser = uiState.currentUser,
                userProfile = uiState.userProfile,
                isGuest = uiState.isGuest,
                isAuthBusy = uiState.isAuthBusy,
                authErrorMessage = uiState.authErrorMessage,
                selectedVoice = uiState.selectedVoice,
                themeColorPreference = uiState.themeColorPreference,
                onSelectConversation = { conv ->
                    viewModel.selectConversation(conv)
                    scope.launch { drawerState.close() }
                },
                onNewChat = {
                    viewModel.createNewConversation()
                    scope.launch { drawerState.close() }
                },
                onRenameConversation = { id, title ->
                    viewModel.renameConversation(id, title)
                },
                onDeleteConversation = { id ->
                    viewModel.deleteConversation(id)
                },
                onOpenVoiceSettings = {
                    scope.launch { drawerState.close() }
                    viewModel.openVoiceSettings()
                },
                onOpenSettingsHub = {
                    scope.launch { drawerState.close() }
                    viewModel.openSettingsHub(null)
                },
                onSignInWithGoogle = {
                    viewModel.signInWithGoogle(context)
                },
                onSignOut = {
                    viewModel.signOut()
                }
            )
        }
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(color = palette.screenBackground)
                    if (palette.useAtmosphericWash) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(palette.washTopRight, Color.Transparent),
                                center = Offset(size.width * 0.92f, size.height * 0.08f),
                                radius = size.width * 0.7f
                            ),
                            center = Offset(size.width * 0.92f, size.height * 0.08f),
                            radius = size.width * 0.7f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(palette.washBottomLeft, Color.Transparent),
                                center = Offset(size.width * 0.12f, size.height * 0.92f),
                                radius = size.width * 0.85f
                            ),
                            center = Offset(size.width * 0.12f, size.height * 0.92f),
                            radius = size.width * 0.85f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(palette.washBottomRight, Color.Transparent),
                                center = Offset(size.width * 0.92f, size.height * 0.88f),
                                radius = size.width * 0.8f
                            ),
                            center = Offset(size.width * 0.92f, size.height * 0.88f),
                            radius = size.width * 0.8f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(palette.washBottomCenter, Color.Transparent),
                                center = Offset(size.width * 0.55f, size.height * 0.98f),
                                radius = size.width * 0.65f
                            ),
                            center = Offset(size.width * 0.55f, size.height * 0.98f),
                            radius = size.width * 0.65f
                        )
                    }
                }
        ) {
            Scaffold(
                topBar = {
                    ChatTopBar(
                        activeConversation = uiState.activeConversation,
                        isOnline = uiState.isOnline,
                        currentUser = uiState.currentUser,
                        userProfile = uiState.userProfile,
                        isGuest = uiState.isGuest,
                        onOpenDrawer = {
                            viewModel.setHistoryDrawerOpen(true)
                        },
                        onOpenSettingsHub = {
                            viewModel.openSettingsHub(null)
                        },
                        onVipClick = {
                            showVipDialog = true
                        },
                        onAccountClick = {
                            viewModel.openSettingsHub(null)
                        },
                        onSignOutAndSignIn = {
                            viewModel.switchGoogleAccount(context)
                        }
                    )
                },
                bottomBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    ) {
                        ChatInputBar(
                            isGenerating = uiState.isGenerating,
                            composerMode = uiState.composerMode,
                            pendingAttachment = uiState.pendingAttachment,
                            voiceCaptureState = uiState.voiceCaptureState,
                            selectedSpeechLanguage = uiState.selectedSpeechLanguage,
                            appThemeMode = uiState.appThemeMode,
                            sendButtonColor = uiState.themeColorPreference.colorFor(ButtonColorTarget.SEND_BUTTON),
                            mainActionColor = uiState.themeColorPreference.colorFor(ButtonColorTarget.MAIN_ACTION_BUTTONS),
                            onSelectSpeechLanguage = { lang ->
                                viewModel.setSpeechLanguage(lang)
                            },
                            onStartVoiceListening = { callback ->
                                viewModel.startVoiceListening(callback)
                            },
                            onStopVoiceListening = {
                                viewModel.stopVoiceListening()
                            },
                            onCancelVoiceListening = {
                                viewModel.cancelVoiceListening()
                            },
                            onClearVoiceError = {
                                viewModel.clearVoiceInputError()
                            },
                            onSendMessage = { prompt, fromVoice ->
                                viewModel.sendMessage(prompt, fromVoiceInput = fromVoice)
                            },
                            onStopGeneration = {
                                viewModel.stopGeneration()
                            },
                            onModeChange = { mode ->
                                viewModel.setComposerMode(mode)
                            },
                            onRemoveAttachment = {
                                viewModel.removeAttachment()
                            },
                            resetTrigger = uiState.newChatTransitionNonce,
                            applyNavBarsPadding = false
                        )
                    }
                },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                containerColor = Color.Transparent,
                modifier = Modifier.fillMaxSize()
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    AnimatedContent(
                        targetState = (uiState.activeConversation?.id ?: "new") to uiState.newChatTransitionNonce,
                        transitionSpec = {
                            (slideInVertically(
                                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                                initialOffsetY = { fullHeight -> (fullHeight * 0.24f).toInt() }
                            ) + fadeIn(animationSpec = tween(320)) + scaleIn(
                                initialScale = 0.96f,
                                animationSpec = tween(380, easing = FastOutSlowInEasing)
                            )).togetherWith(
                                slideOutVertically(
                                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                                    targetOffsetY = { fullHeight -> -(fullHeight * 0.16f).toInt() }
                                ) + fadeOut(animationSpec = tween(220)) + scaleOut(
                                    targetScale = 0.97f,
                                    animationSpec = tween(260)
                                )
                            )
                        },
                        label = "newChatSwipeTransition",
                        modifier = Modifier.fillMaxSize()
                    ) { _ ->
                        if (uiState.messages.isEmpty() && !uiState.isGenerating) {
                            NeonHeroEmptyState(
                                isGuest = uiState.isGuest,
                                isAuthBusy = uiState.isAuthBusy,
                                signInButtonColor = uiState.themeColorPreference.colorFor(ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON),
                                onSignInWithGoogle = { viewModel.signInWithGoogle(context) }
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(top = 8.dp, bottom = 84.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("chat_messages_list")
                            ) {
                                items(uiState.messages, key = { it.id }) { msg ->
                                    ChatMessageItem(
                                        message = msg,
                                        speechPlaybackState = uiState.speechPlaybackState,
                                        playAudioButtonColor = uiState.themeColorPreference.colorFor(ButtonColorTarget.PLAY_AUDIO_BUTTON),
                                        userBubbleColor = uiState.themeColorPreference.colorFor(ButtonColorTarget.CHAT_BUBBLES),
                                        longPressDelayMs = 1000L,
                                        onSpeakToggle = { id, text ->
                                            viewModel.speakMessage(id, text)
                                        },
                                        onStopSpeech = {
                                            viewModel.stopSpeech()
                                        },
                                        onRegenerate = {
                                            viewModel.regenerateLastMessage()
                                        },
                                        onFeedback = { isLiked, isDisliked ->
                                            viewModel.updateMessageFeedback(msg.id, isLiked, isDisliked)
                                        },
                                        onPreviewImage = { url ->
                                            viewModel.setPreviewingImageUrl(url)
                                        },
                                        onSaveImage = { url ->
                                            scope.launch {
                                                val saved = saveImageToMediaStore(context, url)
                                                Toast.makeText(
                                                    context,
                                                    if (saved) "Saved to Pictures!" else "Failed to save image",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        onSaveMusic = { fileUri, title ->
                                            scope.launch {
                                                val saved = viewModel.saveMusicTrack(
                                                    GeneratedMusicTrack(
                                                        fileUri = fileUri,
                                                        fileName = "neon_track.wav",
                                                        mimeType = "audio/wav",
                                                        prompt = title
                                                    )
                                                )
                                                Toast.makeText(
                                                    context,
                                                    if (saved) "Saved to Music/NeonChat!" else "Failed to save music track",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        onLongPressMessage = { pressedMessage ->
                                            selectedMessageForMenu = pressedMessage
                                        }
                                    )
                                }

                                if (uiState.isGenerating) {
                                    item(key = "streaming_bubble") {
                                        StreamingMessageItem(
                                            streamingChunk = uiState.streamingChunk,
                                            composerMode = uiState.composerMode,
                                            isGeneratingImage = uiState.isGeneratingImage,
                                            isGeneratingVideo = uiState.isGeneratingVideo,
                                            retryStatus = uiState.retryStatus,
                                            onStop = { viewModel.stopGeneration() }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Smooth confirmation pill when Swipe Up starts a fresh New Chat
                    AnimatedVisibility(
                        visible = showNewChatBanner,
                        enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { -it / 2 },
                        exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { -it / 2 },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.popupMenuBg,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("new_chat_started_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "New Chat Started",
                                    tint = NeonPurple,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "New Chat Ready",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }

                    // Clean user-friendly notice card
                    AnimatedVisibility(
                        visible = uiState.errorMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = 16.dp, end = 80.dp, bottom = 14.dp)
                    ) {
                        uiState.errorMessage?.let { friendlyText ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.surfaceElevated,
                                border = BorderStroke(1.dp, palette.border),
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("friendly_error_card")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = "Notice",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = friendlyText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val showApiKeyShortcut = (!uiState.hasGeminiApiKey && (
                                        friendlyText.contains("api", ignoreCase = true) ||
                                            friendlyText.contains("key", ignoreCase = true) ||
                                            friendlyText.contains("403", ignoreCase = true)
                                        )) || friendlyText.contains("was rejected", ignoreCase = true)
                                    if (showApiKeyShortcut) {
                                        TextButton(
                                            onClick = {
                                                viewModel.clearError()
                                                viewModel.openSettingsHub(SettingsSection.CHAT_SETTINGS)
                                            },
                                            modifier = Modifier.testTag("error_api_keys_button")
                                        ) {
                                            Text(
                                                text = "API Keys",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = NeonCyan,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    if (uiState.messages.any { it.isUser } && !uiState.isGenerating) {
                                        TextButton(
                                            onClick = {
                                                viewModel.clearError()
                                                viewModel.regenerateLastMessage()
                                            },
                                            modifier = Modifier.testTag("error_retry_button")
                                        ) {
                                            Text(
                                                text = "Retry",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = NeonPink,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.clearError() },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Dismiss notice",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Active Voice Playback Banner (Pause / Resume / Stop / Replay)
                    val playback = uiState.speechPlaybackState
                    val showPlaybackBar = (playback is SpeechPlaybackState.Speaking && !playback.isPreview) ||
                        (playback is SpeechPlaybackState.Paused && !playback.isPreview) ||
                        playback is SpeechPlaybackState.Completed
                    AnimatedVisibility(
                        visible = showPlaybackBar,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        val isPaused = playback is SpeechPlaybackState.Paused
                        val isCompleted = playback is SpeechPlaybackState.Completed
                        val voiceLabel = when (playback) {
                            is SpeechPlaybackState.Speaking -> playback.voiceOption.displayName
                            is SpeechPlaybackState.Paused -> playback.voiceOption.displayName
                            is SpeechPlaybackState.Completed -> playback.voiceOption.displayName
                            else -> uiState.selectedVoice.displayName
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.surfaceElevated.copy(alpha = 0.96f),
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.25f)),
                            modifier = Modifier.testTag("speech_playback_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Voice Playback",
                                    tint = NeonPurple,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        isCompleted -> "Audio Ready ($voiceLabel)"
                                        isPaused -> "Paused ($voiceLabel)"
                                        else -> "Speaking ($voiceLabel)"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                if (!isCompleted) {
                                    IconButton(
                                        onClick = {
                                            if (isPaused) viewModel.resumeSpeech() else viewModel.pauseSpeech()
                                        },
                                        modifier = Modifier
                                            .size(30.dp)
                                            .testTag("speech_banner_pause_resume")
                                    ) {
                                        Icon(
                                            imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                            contentDescription = if (isPaused) "Resume Speech" else "Pause Speech",
                                            tint = NeonBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.replayLastSpeech() },
                                    modifier = Modifier
                                        .size(30.dp)
                                        .testTag("speech_banner_replay")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Replay,
                                        contentDescription = "Replay Speech",
                                        tint = NeonPurple,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (isCompleted) viewModel.dismissSpeechBanner() else viewModel.stopSpeech()
                                    },
                                    modifier = Modifier
                                        .size(30.dp)
                                        .testTag("speech_banner_stop")
                                ) {
                                    Icon(
                                        imageVector = if (isCompleted) Icons.Default.Close else Icons.Default.Stop,
                                        contentDescription = if (isCompleted) "Dismiss Audio Banner" else "Stop Speech",
                                        tint = if (isCompleted) palette.textSecondary else NeonPink,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Floating Plus (+) button & compact 4-option popup anchored above the bottom input
                    PlusActionOverlay(
                        expanded = isPlusMenuOpen,
                        plusButtonColor = uiState.themeColorPreference.colorFor(ButtonColorTarget.PLUS_BUTTON),
                        onToggle = { isPlusMenuOpen = !isPlusMenuOpen },
                        onDismiss = { isPlusMenuOpen = false },
                        onAddVideo = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onAddSound = {
                            audioPickerLauncher.launch(arrayOf("audio/*"))
                        },
                        onMakeMusic = {
                            viewModel.openMusicSheet()
                        },
                        onAddPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }
            }
        }
    }

    // Message Long-Press Popup Menu (~2.2s hold) + Confirmation Dialogs + "Text Copied" Banner
    MessageLongPressOverlay(
        selectedMessage = selectedMessageForMenu,
        onDismiss = { selectedMessageForMenu = null },
        onCopyText = { msg ->
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Neon Chat Message", msg.text)
            clipboard.setPrimaryClip(clip)
            showTextCopiedNotice = true
            Toast.makeText(context, "Text Copied", Toast.LENGTH_SHORT).show()
        },
        onRequestDeleteMessage = { msg ->
            messagePendingDelete = msg
        },
        onRequestClearAllMessages = {
            showClearAllMessagesConfirm = true
        }
    )

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(bottom = 92.dp)
    ) {
        AnimatedVisibility(
            visible = showTextCopiedNotice,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = palette.popupMenuBg,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("text_copied_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Text Copied",
                        tint = SuccessGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Text Copied",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }
            }
        }
    }

    DeleteMessageConfirmDialog(
        message = messagePendingDelete,
        onCancel = { messagePendingDelete = null },
        onConfirmDelete = { msg ->
            messagePendingDelete = null
            viewModel.deleteMessage(msg.id)
        }
    )

    ClearAllMessagesConfirmDialog(
        visible = showClearAllMessagesConfirm,
        onCancel = { showClearAllMessagesConfirm = false },
        onConfirmClearAll = {
            showClearAllMessagesConfirm = false
            viewModel.clearCurrentConversationMessages()
        }
    )

    // Image fullscreen preview modal
    ImagePreviewDialog(
        imageUrl = uiState.previewingImageUrl,
        onDismiss = { viewModel.setPreviewingImageUrl(null) }
    )

    // Full-Screen Profile & Settings screen
    if (showProfileSettings && !showEditProfile) {
        ProfileSettingsScreen(
            currentUser = uiState.currentUser,
            userProfile = uiState.userProfile,
            isGuest = uiState.isGuest,
            isAuthBusy = uiState.isAuthBusy,
            authErrorMessage = uiState.authErrorMessage,
            authSuccessNotice = uiState.authSuccessNotice,
            searchGroundingEnabled = uiState.searchGroundingEnabled,
            selectedVoice = uiState.selectedVoice,
            autoSpeakResponses = uiState.autoSpeakResponses,
            selectedLanguage = uiState.selectedSpeechLanguage,
            appThemeMode = uiState.appThemeMode,
            themeColorPreference = uiState.themeColorPreference,
            themeSaveNotice = uiState.themeSaveNotice,
            onBack = {
                viewModel.clearThemeSaveNotice()
                showProfileSettings = false
            },
            onOpenEditProfile = {
                viewModel.clearProfileMessages()
                showEditProfile = true
            },
            onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
            onSignOut = { viewModel.signOut() },
            onDismissAuthNotice = { viewModel.clearAuthMessages() },
            onToggleGrounding = { viewModel.toggleSearchGrounding() },
            onOpenVoiceSettings = { viewModel.openVoiceSettings() },
            onSelectLanguage = { lang -> viewModel.setSpeechLanguage(lang) },
            onSelectAppTheme = { mode -> viewModel.setAppThemeMode(mode) },
            onNewChat = { viewModel.createNewConversation() },
            onSelectButtonColor = { target, choice -> viewModel.updateButtonColor(target, choice) },
            onApplyColorToAll = { choice -> viewModel.applyColorToAllButtons(choice) },
            onResetColors = { viewModel.resetButtonColorsToDefault() },
            onDismissThemeNotice = { viewModel.clearThemeSaveNotice() }
        )
    }

    // Main Settings Hub (Account, Switch Account, General & Language, Voice, Security, Codex, Storage, Appearance, Connections, API Keys)
    if (uiState.isSettingsHubOpen) {
        val isHindiLocked = uiState.selectedSpeechLanguage == com.example.ai.AppLanguage.HINDI ||
            uiState.lockedReplyLanguage == com.example.ai.AppLanguage.HINDI
        MainSettingsHubScreen(
            userSettings = uiState.userSettings,
            appThemeMode = uiState.appThemeMode,
            selectedVoice = uiState.selectedVoice,
            autoSpeakResponses = uiState.autoSpeakResponses,
            selectedLanguage = uiState.selectedSpeechLanguage,
            themeColorPreference = uiState.themeColorPreference,
            themeSaveNotice = uiState.themeSaveNotice,
            hasGeminiApiKey = uiState.hasGeminiApiKey,
            maskedGeminiApiKey = uiState.maskedGeminiApiKey,
            hasMusicApiKey = uiState.hasMusicApiKey,
            maskedMusicApiKey = uiState.maskedMusicApiKey,
            apiKeyStatusMessage = uiState.apiKeyStatusMessage,
            apiKeyErrorMessage = uiState.apiKeyErrorMessage,
            initialSection = uiState.settingsHubInitialSection,
            currentUser = uiState.currentUser,
            userProfile = uiState.userProfile,
            isGuest = uiState.isGuest,
            isAuthBusy = uiState.isAuthBusy,
            storageBreakdown = uiState.storageBreakdown,
            isClearingStorage = uiState.isClearingStorage,
            storageActionNotice = uiState.storageActionNotice,
            isHindiLocked = isHindiLocked,
            playbackState = uiState.speechPlaybackState,
            onBack = {
                viewModel.clearThemeSaveNotice()
                viewModel.clearStorageActionNotice()
                viewModel.setSettingsHubOpen(false)
            },
            onUpdateUserSettings = { viewModel.updateUserSettings(it) },
            onSelectAppTheme = { viewModel.setAppThemeMode(it) },
            onSelectVoice = { viewModel.saveVoicePreference(it) },
            onSelectLanguage = { viewModel.setSpeechLanguage(it) },
            onToggleHindiLock = { viewModel.setHindiVoiceLock(it) },
            onPreviewVoice = { viewModel.previewVoice(it) },
            onSelectButtonColor = { target, choice -> viewModel.updateButtonColor(target, choice) },
            onApplyColorToAll = { choice -> viewModel.applyColorToAllButtons(choice) },
            onResetColors = { viewModel.resetButtonColorsToDefault() },
            onDismissThemeNotice = { viewModel.clearThemeSaveNotice() },
            onSaveGeminiApiKey = { viewModel.saveGeminiApiKey(it) },
            onClearGeminiApiKey = { viewModel.clearGeminiApiKey() },
            onSaveMusicApiKey = { viewModel.saveMusicApiKey(it) },
            onClearMusicApiKey = { viewModel.clearMusicApiKey() },
            onOpenEditProfile = {
                viewModel.clearProfileMessages()
                showEditProfile = true
            },
            onSwitchAccount = { viewModel.switchGoogleAccount(context) },
            onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
            onSignOut = { viewModel.signOut() },
            onClearAppCache = { viewModel.clearAppCache() },
            onClearAppStorage = { viewModel.clearAppStorage() },
            onDismissStorageNotice = { viewModel.clearStorageActionNotice() }
        )
    }

    // Full-Screen Edit Profile screen rendered above Settings Hub & Profile Settings
    if (showEditProfile) {
        EditProfileScreen(
            currentUser = uiState.currentUser,
            userProfile = uiState.userProfile,
            isGuest = uiState.isGuest,
            isAuthBusy = uiState.isAuthBusy,
            isSaving = uiState.isSavingProfile,
            errorMessage = uiState.profileErrorMessage,
            themeColorPreference = uiState.themeColorPreference,
            onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
            onSaveChanges = { displayName, pickedPhotoUri ->
                viewModel.saveUserProfile(displayName, pickedPhotoUri) {
                    Toast.makeText(context, "Profile changes saved!", Toast.LENGTH_SHORT).show()
                    showEditProfile = false
                }
            },
            onCancel = {
                viewModel.clearProfileMessages()
                showEditProfile = false
            }
        )
    }

    // AI Voice Settings Sheet (7 distinct voices + persistent Hindi/voice lock, rendered above Settings)
    if (uiState.isVoiceSettingsOpen) {
        val activeLang = uiState.lockedReplyLanguage ?: uiState.selectedSpeechLanguage
        val isHindiLocked = uiState.selectedSpeechLanguage == com.example.ai.AppLanguage.HINDI ||
            uiState.lockedReplyLanguage == com.example.ai.AppLanguage.HINDI
        VoiceSettingsSheet(
            savedVoice = uiState.selectedVoice,
            autoSpeakResponses = uiState.autoSpeakResponses,
            voiceIdentityConsent = uiState.voiceIdentityConsent,
            playbackState = uiState.speechPlaybackState,
            saveNotice = uiState.voiceSaveNotice,
            mainActionColor = uiState.themeColorPreference.colorFor(ButtonColorTarget.MAIN_ACTION_BUTTONS),
            activeLanguage = activeLang,
            isHindiLocked = isHindiLocked,
            onToggleHindiLock = { enabled -> viewModel.setHindiVoiceLock(enabled) },
            onDismiss = { viewModel.closeVoiceSettings() },
            onPreviewVoice = { voice -> viewModel.previewVoice(voice) },
            onSaveVoice = { voice, autoSpeak, consent ->
                viewModel.saveVoicePreference(voice, autoSpeak, consent)
            },
            onClearVoiceData = { viewModel.clearStoredVoiceData() }
        )
    }

    // VIP features overview dialog
    if (showVipDialog) {
        VipInfoDialog(onDismiss = { showVipDialog = false })
    }

    // Functional Make Music bottom sheet
    if (uiState.isMusicSheetOpen) {
        MakeMusicSheet(
            uiState = uiState.musicGenUiState,
            isMusicConfigured = uiState.isMusicConfigured,
            savedMusicApiKeyMasked = uiState.maskedMusicApiKey,
            apiKeyError = uiState.apiKeyErrorMessage,
            mainActionColor = uiState.themeColorPreference.colorFor(ButtonColorTarget.MAIN_ACTION_BUTTONS),
            onDismiss = { viewModel.closeMusicSheet() },
            onSaveMusicApiKey = { key -> viewModel.saveMusicApiKey(key) },
            onGenerateMusic = { prompt -> viewModel.generateMusic(prompt) },
            onShareToChat = { track -> viewModel.shareMusicToChat(track) },
            onSaveTrack = { track -> viewModel.saveMusicTrack(track) }
        )
    }
}

@Composable
private fun NeonHeroEmptyState(
    isGuest: Boolean,
    isAuthBusy: Boolean,
    signInButtonColor: ButtonColorChoice = ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON.defaultChoice,
    onSignInWithGoogle: () -> Unit
) {
    val palette = NeonTheme.palette
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 78.dp)
            .testTag("new_chat_empty_state")
    ) {
        // Original Mascot Illustration (no N logo)
        Image(
            painter = painterResource(id = R.drawable.img_neon_mascot),
            contentDescription = "Neon Chat Assistant Mascot",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(210.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Welcome to",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            ),
            color = palette.textPrimary,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Neon Chat",
            style = TextStyle(
                fontSize = 38.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        NeonBlue,
                        Color(0xFF38BDF8),
                        NeonPurple,
                        Color(0xFFA855F7)
                    )
                )
            ),
            textAlign = TextAlign.Center
        )

        // Curved purple-to-lavender swoop underline matching reference screenshot
        Canvas(
            modifier = Modifier
                .width(196.dp)
                .height(14.dp)
                .padding(top = 2.dp)
        ) {
            val w = size.width
            val h = size.height
            val swoop = Path().apply {
                moveTo(w * 0.04f, h * 0.72f)
                quadraticTo(w * 0.48f, h * 0.05f, w * 0.96f, h * 0.55f)
            }
            drawPath(
                path = swoop,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        NeonBlue,
                        NeonPurple,
                        Color(0xFFE9D5FF)
                    )
                ),
                style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Your AI assistant is here!",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = palette.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Chat, create images, and explore\nthe power of AI. 🚀",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.5.sp,
                lineHeight = 20.sp
            ),
            color = palette.textSecondary,
            textAlign = TextAlign.Center
        )

        if (isGuest) {
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onSignInWithGoogle,
                enabled = !isAuthBusy,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = signInButtonColor.containerColor,
                    contentColor = signInButtonColor.contentColor
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (signInButtonColor == ButtonColorChoice.WHITE) {
                        signInButtonColor.borderColor
                    } else {
                        signInButtonColor.borderColor.copy(alpha = 0.65f)
                    }
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = Modifier.testTag("hero_signin_button")
            ) {
                if (isAuthBusy) {
                    CircularProgressIndicator(
                        color = signInButtonColor.contentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Opening Google Sign-In...",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Login,
                        contentDescription = "Sign in with Google",
                        tint = signInButtonColor.contentColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sign in with Google",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}
