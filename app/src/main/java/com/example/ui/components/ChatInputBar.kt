package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.graphics.Matrix as AndroidMatrix
import android.graphics.SweepGradient
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.ai.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.AttachmentType
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.ComposerMode
import com.example.model.PendingAttachment
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.voice.VoiceCaptureState

@Composable
fun ChatInputBar(
    isGenerating: Boolean,
    composerMode: ComposerMode,
    pendingAttachment: PendingAttachment?,
    voiceCaptureState: VoiceCaptureState,
    selectedSpeechLanguage: AppLanguage,
    appThemeMode: com.example.model.AppThemeMode = com.example.model.AppThemeMode.LIGHT,
    sendButtonColor: ButtonColorChoice = ButtonColorTarget.SEND_BUTTON.defaultChoice,
    mainActionColor: ButtonColorChoice = ButtonColorTarget.MAIN_ACTION_BUTTONS.defaultChoice,
    onSelectSpeechLanguage: (AppLanguage) -> Unit,
    onStartVoiceListening: (onTextUpdate: (text: String, isFinal: Boolean) -> Unit) -> Unit,
    onStopVoiceListening: () -> Unit,
    onCancelVoiceListening: () -> Unit,
    onClearVoiceError: () -> Unit,
    onSendMessage: (String, Boolean) -> Unit,
    onStopGeneration: () -> Unit,
    onModeChange: (ComposerMode) -> Unit,
    onRemoveAttachment: () -> Unit,
    onOpenLiveCamera: (() -> Unit)? = null,
    resetTrigger: Int = 0,
    applyNavBarsPadding: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = NeonTheme.palette
    var textInput by remember { mutableStateOf("") }
    var textBeforeVoiceSession by remember { mutableStateOf("") }
    var fromVoiceInput by remember { mutableStateOf(false) }
    var lineCount by remember { mutableIntStateOf(1) }

    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            textInput = ""
            textBeforeVoiceSession = ""
            fromVoiceInput = false
            lineCount = 1
        }
    }

    var showMicRationaleDialog by remember { mutableStateOf(false) }
    var showPermissionDeniedBanner by remember { mutableStateOf(false) }

    // Fallback system speech prompt launcher if device doesn't support inline SpeechRecognizer
    val fallbackSpeechIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                textInput = if (textInput.isBlank()) spokenText else "$textInput $spokenText"
                fromVoiceInput = true
            }
        }
    }

    val beginVoiceCapture: () -> Unit = {
        showPermissionDeniedBanner = false
        textBeforeVoiceSession = textInput
        onStartVoiceListening { spoken, _ ->
            textInput = if (textBeforeVoiceSession.isBlank()) {
                spoken
            } else {
                "${textBeforeVoiceSession.trimEnd()} $spoken"
            }
            fromVoiceInput = true
        }
    }

    // Android runtime RECORD_AUDIO permission launcher
    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginVoiceCapture()
        } else {
            showPermissionDeniedBanner = true
        }
    }

    val isListening = voiceCaptureState is VoiceCaptureState.Listening
    val isVoiceError = voiceCaptureState is VoiceCaptureState.Error

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyNavBarsPadding) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 14.dp, vertical = if (applyNavBarsPadding) 10.dp else 6.dp)
    ) {
        // Permission Denied Graceful Banner
        AnimatedVisibility(
            visible = showPermissionDeniedBanner,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.warningSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, palette.warningBorder),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("mic_permission_denied_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Microphone Permission Needed",
                        tint = NeonPink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Microphone access was denied. Enable it in Settings to use voice input, or type your message.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    ) {
                        Text("Settings", color = NeonBlue, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(
                        onClick = { showPermissionDeniedBanner = false },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Real-Time Microphone Voice Input Control Card (Start/Stop/Cancel/Retry + Languages)
        AnimatedVisibility(
            visible = isListening || isVoiceError,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surfaceElevated,
                shadowElevation = 8.dp,
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = if (isListening) NeonPurple.copy(alpha = 0.4f) else palette.errorBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("voice_capture_panel")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    // Language selector chips: Auto / English / Hindi / Urdu / Arabic
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 8.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = selectedSpeechLanguage == lang
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) NeonPurple else palette.chipUnselectedBg,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        onSelectSpeechLanguage(lang)
                                        if (isListening) {
                                            beginVoiceCapture()
                                        }
                                    }
                                    .testTag("voice_lang_${lang.name.lowercase()}")
                            ) {
                                Text(
                                    text = lang.nativeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) Color.White else palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (voiceCaptureState is VoiceCaptureState.Listening) {
                        val pulseScale by animateFloatAsState(
                            targetValue = 1f + (voiceCaptureState.rmsLevel * 0.28f),
                            label = "micPulse"
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(NeonPink, NeonPurple))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Listening via Microphone",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Listening (${voiceCaptureState.language.nativeLabel})...",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = NeonPurple
                                )
                                Text(
                                    text = if (voiceCaptureState.partialText.isBlank()) {
                                        "Speak in English, Hindi, Urdu, or Arabic — edit text below before sending"
                                    } else {
                                        voiceCaptureState.partialText
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onCancelVoiceListening()
                                    textInput = textBeforeVoiceSession
                                    if (textBeforeVoiceSession.isBlank()) fromVoiceInput = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("voice_cancel_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cancel")
                            }
                            Button(
                                onClick = { onStopVoiceListening() },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = mainActionColor.containerColor,
                                    contentColor = mainActionColor.contentColor
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("voice_stop_button")
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Stop & Edit")
                            }
                        }
                    } else if (voiceCaptureState is VoiceCaptureState.Error) {
                        Text(
                            text = voiceCaptureState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.errorContent,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { onClearVoiceError() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("voice_error_cancel_button")
                            ) {
                                Text("Cancel")
                            }
                            OutlinedButton(
                                onClick = {
                                    onClearVoiceError()
                                    try {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            selectedSpeechLanguage.bcp47Tag?.let {
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, it)
                                            }
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Neon Chat...")
                                        }
                                        fallbackSpeechIntentLauncher.launch(intent)
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Speech service unavailable on this device", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("voice_system_fallback_button")
                            ) {
                                Text("System Mic")
                            }
                            Button(
                                onClick = { beginVoiceCapture() },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = mainActionColor.containerColor,
                                    contentColor = mainActionColor.contentColor
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("voice_retry_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
            }
        }

        // Compact Pending Attachment Preview Pill
        AnimatedVisibility(
            visible = pendingAttachment != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (pendingAttachment != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surfaceElevated,
                    shadowElevation = 4.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        when (pendingAttachment.type) {
                            AttachmentType.IMAGE -> {
                                AsyncImage(
                                    model = pendingAttachment.uri,
                                    contentDescription = "Attached Photo",
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            AttachmentType.VIDEO -> {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFFEE2E2)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Videocam,
                                        contentDescription = "Attached Video",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            AttachmentType.AUDIO -> {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFF3E8FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MusicNote,
                                        contentDescription = "Attached Sound",
                                        tint = NeonPurple,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = pendingAttachment.fileName,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = onRemoveAttachment,
                            modifier = Modifier
                                .size(24.dp)
                                .testTag("remove_attachment_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove Attachment",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Single Floating Rounded Pill Input Bar
        val isDarkBlackTheme = (appThemeMode == AppThemeMode.BLACK)
        val angleState = if (isDarkBlackTheme) {
            val infiniteTransition = rememberInfiniteTransition(label = "borderGlow")
            infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(3500, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "glowAngle"
            )
        } else {
            null
        }
        val rainbowColorsInt = remember {
            intArrayOf(
                Color(0xFFEF4444).toArgb(),
                Color(0xFFF97316).toArgb(),
                Color(0xFFEAB308).toArgb(),
                Color(0xFF22C55E).toArgb(),
                Color(0xFF06B6D4).toArgb(),
                Color(0xFF3B82F6).toArgb(),
                Color(0xFFA855F7).toArgb(),
                Color(0xFFEF4444).toArgb()
            )
        }
        val borderStroke = if (isDarkBlackTheme) {
            null
        } else {
            androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = if (composerMode == ComposerMode.IMAGE_GEN) NeonPink.copy(alpha = 0.45f) else palette.border
            )
        }

        val effectiveLines = if (textInput.isEmpty()) 1 else lineCount
        val cornerRadiusDp by animateDpAsState(
            targetValue = if (effectiveLines > 1) 24.dp else 28.dp,
            animationSpec = tween(durationMillis = 180),
            label = "inputBarCornerRadius"
        )

        Surface(
            shape = RoundedCornerShape(cornerRadiusDp),
            color = palette.surfaceElevated,
            shadowElevation = 10.dp,
            border = borderStroke,
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .then(
                    if (isDarkBlackTheme) {
                        Modifier.drawWithContent {
                            drawContent()
                            val currentAngle = angleState?.value ?: 0f
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val shader = SweepGradient(cx, cy, rainbowColorsInt, null).apply {
                                setLocalMatrix(AndroidMatrix().apply { setRotate(currentAngle, cx, cy) })
                            }
                            val rotatingBrush = ShaderBrush(shader)
                            val cornerPx = cornerRadiusDp.toPx()
                            val glowStrokePx = 3.5.dp.toPx()
                            val glowInset = glowStrokePx / 2f
                            drawRoundRect(
                                brush = rotatingBrush,
                                topLeft = Offset(glowInset, glowInset),
                                size = Size(size.width - glowStrokePx, size.height - glowStrokePx),
                                cornerRadius = CornerRadius(cornerPx, cornerPx),
                                alpha = 0.28f,
                                style = Stroke(width = glowStrokePx)
                            )
                            val crispStrokePx = 1.5.dp.toPx()
                            val crispInset = crispStrokePx / 2f
                            drawRoundRect(
                                brush = rotatingBrush,
                                topLeft = Offset(crispInset, crispInset),
                                size = Size(size.width - crispStrokePx, size.height - crispStrokePx),
                                cornerRadius = CornerRadius(cornerPx, cornerPx),
                                alpha = 0.95f,
                                style = Stroke(width = crispStrokePx)
                            )
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                val isImageMode = composerMode == ComposerMode.IMAGE_GEN
                Box(
                    modifier = Modifier
                        .padding(bottom = 1.dp)
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (onOpenLiveCamera != null) {
                                Brush.linearGradient(listOf(NeonBlue, NeonPurple, NeonPink))
                            } else if (isImageMode) {
                                Brush.linearGradient(listOf(NeonPink, NeonPurple))
                            } else {
                                Brush.linearGradient(listOf(palette.sparkleIdleStart, palette.sparkleIdleEnd))
                            }
                        )
                        .clickable {
                            if (onOpenLiveCamera != null) {
                                onOpenLiveCamera()
                            } else {
                                onModeChange(if (isImageMode) ComposerMode.CHAT else ComposerMode.IMAGE_GEN)
                            }
                        }
                        .testTag("toggle_image_mode_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = if (onOpenLiveCamera != null) {
                            "Open Live Camera AI Vision"
                        } else if (isImageMode) {
                            "Switch to Chat Mode"
                        } else {
                            "Switch to Image Creation Mode"
                        },
                        tint = if (onOpenLiveCamera != null || isImageMode) Color.White else NeonBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Editable Text Input ("Ask anything...") — expands smoothly upward as lines wrap
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 42.dp)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (textInput.isEmpty()) {
                        Text(
                            text = if (isImageMode) "Describe an image to create..." else "Ask anything...",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                            color = palette.textSecondary.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = textInput,
                        onValueChange = {
                            textInput = it
                            if (it.isEmpty()) {
                                lineCount = 1
                            }
                            if (it.isBlank()) fromVoiceInput = false
                        },
                        onTextLayout = { layoutResult ->
                            lineCount = if (textInput.isEmpty()) {
                                1
                            } else {
                                layoutResult.lineCount.coerceAtLeast(1)
                            }
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            lineHeight = 21.sp
                        ),
                        cursorBrush = SolidColor(NeonPurple),
                        singleLine = false,
                        minLines = 1,
                        maxLines = 10,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_input_text_field")
                    )
                }

                // Microphone Button inside Input Bar (Start / Stop toggle + rationale permission request)
                Box(
                    modifier = Modifier
                        .padding(bottom = 1.dp)
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (isListening) {
                                Brush.linearGradient(listOf(NeonPink, NeonPurple))
                            } else {
                                SolidColor(palette.micIdleBg)
                            }
                        )
                        .clickable {
                            if (isListening) {
                                onStopVoiceListening()
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    beginVoiceCapture()
                                } else {
                                    showMicRationaleDialog = true
                                }
                            }
                        }
                        .testTag("action_voice_input"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = if (isListening) "Stop Listening" else "Start Voice Input",
                        tint = if (isListening) Color.White else palette.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Far-right circular Send / Stop button
                if (isGenerating) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(elevation = 4.dp, shape = CircleShape)
                            .clip(CircleShape)
                            .background(NeonPink)
                            .clickable(onClick = onStopGeneration)
                            .testTag("action_send_stop"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop Generation",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    val canSend = textInput.isNotBlank() || pendingAttachment != null
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(elevation = if (canSend) 6.dp else 2.dp, shape = CircleShape)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = if (isImageMode) {
                                        listOf(NeonPink, NeonPurple)
                                    } else {
                                        listOf(
                                            sendButtonColor.containerColor,
                                            sendButtonColor.gradientSecondaryColor
                                        )
                                    }
                                ),
                                alpha = if (canSend) 1f else 0.72f
                            )
                            .border(
                                width = if (!isImageMode && sendButtonColor == ButtonColorChoice.WHITE) 1.5.dp else 0.dp,
                                color = if (!isImageMode && sendButtonColor == ButtonColorChoice.WHITE) sendButtonColor.borderColor else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable(enabled = canSend) {
                                val toSend = textInput
                                val voiceTriggered = fromVoiceInput
                                textInput = ""
                                textBeforeVoiceSession = ""
                                fromVoiceInput = false
                                lineCount = 1
                                onSendMessage(toSend, voiceTriggered)
                            }
                            .testTag("action_send_message"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send Message",
                            tint = if (isImageMode) Color.White else sendButtonColor.contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    // Clear Microphone Permission Explanation Dialog before triggering system prompt
    if (showMicRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showMicRationaleDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = "Microphone Access for Voice Input",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = "Neon Chat uses your microphone only while you tap the mic button to transcribe speech in English, Hindi, Urdu, or Arabic. Audio is never recorded in the background.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMicRationaleDialog = false
                        recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = mainActionColor.containerColor,
                        contentColor = mainActionColor.contentColor
                    ),
                    modifier = Modifier.testTag("mic_rationale_allow_button")
                ) {
                    Text("Allow Microphone")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMicRationaleDialog = false },
                    modifier = Modifier.testTag("mic_rationale_cancel_button")
                ) {
                    Text("Not Now")
                }
            }
        )
    }
}
