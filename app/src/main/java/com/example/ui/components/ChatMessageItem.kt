package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.ChatMessage
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.voice.SpeechPlaybackState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Triggers [onHoldCompleted] rapidly (~500ms hold, <= 1s) so the popup opens cleanly.
 * Cancels immediately on pointer release or scroll movement.
 */
private fun Modifier.longPressHoldDetector(
    key: Any,
    holdDurationMs: Long = 500L,
    onHoldStateChanged: (Boolean) -> Unit = {},
    onHoldCompleted: () -> Unit
): Modifier = composed {
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    pointerInput(key, holdDurationMs) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            onHoldStateChanged(true)
            var fired = false
            val holdJob = coroutineScope.launch {
                delay(holdDurationMs)
                fired = true
                onHoldStateChanged(false)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onHoldCompleted()
            }
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed || change.isConsumed) {
                        if (fired) {
                            event.changes.forEach { it.consume() }
                        }
                        break
                    }
                    val distance = (change.position - down.position).getDistance()
                    if (distance > viewConfiguration.touchSlop * 2f) {
                        break
                    }
                }
            } finally {
                holdJob.cancel()
                onHoldStateChanged(false)
            }
        }
    }
}

@Composable
fun ChatMessageItem(
    message: ChatMessage,
    speechPlaybackState: SpeechPlaybackState = SpeechPlaybackState.Idle,
    playAudioButtonColor: ButtonColorChoice = ButtonColorTarget.PLAY_AUDIO_BUTTON.defaultChoice,
    userBubbleColor: ButtonColorChoice? = null,
    onSpeakToggle: (messageId: String, text: String) -> Unit = { _, _ -> },
    onStopSpeech: () -> Unit = {},
    onRegenerate: () -> Unit,
    onFeedback: (isLiked: Boolean?, isDisliked: Boolean?) -> Unit,
    onPreviewImage: (String) -> Unit,
    onSaveImage: (String) -> Unit,
    onSaveMusic: (fileUri: String, title: String) -> Unit = { _, _ -> },
    onLongPressMessage: (ChatMessage) -> Unit = {},
    longPressDelayMs: Long = 500L,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = NeonTheme.palette
    var isHolding by remember(message.id) { mutableStateOf(false) }
    var suppressImageClickAfterLongPress by remember(message.id) { mutableStateOf(false) }
    val holdScale by animateFloatAsState(
        targetValue = if (isHolding) 0.97f else 1f,
        label = "messageHoldScale"
    )

    if (message.isUser) {
        // User message bubble (Aligned Right) with fast <=1s long-press popup menu
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .scale(holdScale)
                    .longPressHoldDetector(
                        key = message.id,
                        holdDurationMs = longPressDelayMs,
                        onHoldStateChanged = { holding ->
                            if (holding) suppressImageClickAfterLongPress = false
                            isHolding = holding
                        },
                        onHoldCompleted = {
                            suppressImageClickAfterLongPress = true
                            onLongPressMessage(message)
                        }
                    )
                    .testTag("user_message_bubble_${message.id}")
            ) {
                when {
                    message.messageType == ChatMessage.TYPE_VIDEO_QA && !message.imageUrl.isNullOrBlank() -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.errorSurface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, palette.errorBorder),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = "Attached Video",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Video attached",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                    message.messageType == ChatMessage.TYPE_AUDIO_QA && !message.imageUrl.isNullOrBlank() -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.tintedAccentSurface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, NeonPurple.copy(alpha = 0.25f)),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = "Attached Audio",
                                    tint = NeonPurple,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Sound attached",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                    !message.imageUrl.isNullOrBlank() -> {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                                .clickable {
                                    if (suppressImageClickAfterLongPress) {
                                        suppressImageClickAfterLongPress = false
                                    } else {
                                        onPreviewImage(message.imageUrl)
                                    }
                                }
                        ) {
                            SubcomposeAsyncImage(
                                model = message.imageUrl,
                                contentDescription = "User Attachment",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp),
                                contentScale = ContentScale.Crop,
                                loading = {
                                    Box(modifier = Modifier.size(100.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    }
                                }
                            )
                        }
                    }
                }

                if (message.text.isNotBlank()) {
                    val bubbleShape = RoundedCornerShape(topStart = 20.dp, topEnd = 4.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
                    val bubbleTextColor = userBubbleColor?.contentColor ?: palette.userBubbleText
                    Surface(
                        shape = bubbleShape,
                        color = if (userBubbleColor != null) Color.Transparent else palette.userBubbleBg,
                        border = if (userBubbleColor == ButtonColorChoice.WHITE) {
                            androidx.compose.foundation.BorderStroke(1.dp, userBubbleColor.borderColor)
                        } else {
                            null
                        },
                        shadowElevation = 2.dp
                    ) {
                        Box(
                            modifier = if (userBubbleColor != null) {
                                Modifier.background(
                                    Brush.linearGradient(
                                        listOf(
                                            userBubbleColor.containerColor,
                                            userBubbleColor.gradientSecondaryColor
                                        )
                                    )
                                )
                            } else {
                                Modifier
                            }
                        ) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    lineHeight = 22.sp
                                ),
                                color = bubbleTextColor,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    } else {
        // AI response: clean full-width open layout without left badge or narrow box
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .scale(holdScale)
                    .longPressHoldDetector(
                        key = message.id,
                        holdDurationMs = longPressDelayMs,
                        onHoldStateChanged = { holding ->
                            if (holding) suppressImageClickAfterLongPress = false
                            isHolding = holding
                        },
                        onHoldCompleted = {
                            suppressImageClickAfterLongPress = true
                            onLongPressMessage(message)
                        }
                    )
                    .testTag("ai_message_bubble_${message.id}")
            ) {
                // Grounding Source chip if active
                if (!message.groundingSources.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(NeonCyan.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Grounding Source",
                            tint = NeonCyan,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Google Search Grounded",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Generated AI Music track player
                if (message.messageType == ChatMessage.TYPE_MUSIC_GEN && !message.imageUrl.isNullOrBlank()) {
                    MusicTrackPlayerCard(
                        fileUri = message.imageUrl,
                        title = message.text.removePrefix("Original AI Music: ").trim('"'),
                        onDownload = { onSaveMusic(message.imageUrl, message.text) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                } else if (!message.imageUrl.isNullOrBlank()) {
                    // Generated or Edited AI Image — large prominent full-width presentation
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                            .clickable {
                                if (suppressImageClickAfterLongPress) {
                                    suppressImageClickAfterLongPress = false
                                } else {
                                    onPreviewImage(message.imageUrl)
                                }
                            }
                    ) {
                        SubcomposeAsyncImage(
                            model = message.imageUrl,
                            contentDescription = "Generated Image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 260.dp, max = 460.dp),
                            contentScale = ContentScale.FillWidth,
                            loading = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(320.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(32.dp), color = NeonPink)
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Action button to save image
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceVariant)
                            .clickable { onSaveImage(message.imageUrl) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Save Image",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Save Image",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                    }

                    if (message.text.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                // Full-width Message Text
                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.5.sp,
                            lineHeight = 24.sp
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // AI Action Row: Copy, Like, Dislike, Regenerate
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("Neon Chat AI", message.text)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "Text Copied", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("action_copy_message")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy message",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val newLiked = if (message.isLiked == true) null else true
                            onFeedback(newLiked, null)
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("action_like_message")
                    ) {
                        Icon(
                            imageVector = if (message.isLiked == true) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = "Like message",
                            tint = if (message.isLiked == true) NeonCyan else palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val newDisliked = if (message.isDisliked == true) null else true
                            onFeedback(null, newDisliked)
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("action_dislike_message")
                    ) {
                        Icon(
                            imageVector = if (message.isDisliked == true) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                            contentDescription = "Dislike message",
                            tint = if (message.isDisliked == true) NeonPink else palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = onRegenerate,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("action_regenerate_message")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Regenerate answer",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Play Audio / Pause / Resume / Stop / Replay control on EVERY AI response
                    val spokenContent = message.text.ifBlank { "Image generated." }
                    val isSpeakingThis = speechPlaybackState is SpeechPlaybackState.Speaking &&
                        speechPlaybackState.utteranceKey == message.id
                    val isPausedThis = speechPlaybackState is SpeechPlaybackState.Paused &&
                        speechPlaybackState.utteranceKey == message.id
                    val isCompletedThis = speechPlaybackState is SpeechPlaybackState.Completed &&
                        speechPlaybackState.utteranceKey == message.id

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = playAudioButtonColor.containerColor,
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (isSpeakingThis || isPausedThis) 1.5.dp else 1.dp,
                            color = playAudioButtonColor.borderColor
                        ),
                        shadowElevation = if (playAudioButtonColor == ButtonColorChoice.WHITE || isSpeakingThis) 2.dp else 0.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onSpeakToggle(message.id, spokenContent) }
                            .testTag("action_speak_message")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isSpeakingThis -> Icons.Default.Pause
                                    isPausedThis -> Icons.Default.PlayArrow
                                    isCompletedThis -> Icons.Default.Replay
                                    else -> Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = when {
                                    isSpeakingThis -> "Pause Audio"
                                    isPausedThis -> "Resume Audio"
                                    isCompletedThis -> "Replay Audio"
                                    else -> "Play Audio"
                                },
                                tint = playAudioButtonColor.contentColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = when {
                                    isSpeakingThis -> "Pause"
                                    isPausedThis -> "Resume"
                                    isCompletedThis -> "Replay"
                                    else -> "Play Audio"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = playAudioButtonColor.contentColor
                            )
                        }
                    }

                    if (isSpeakingThis || isPausedThis) {
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = onStopSpeech,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("action_stop_speak_message")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop Audio",
                                tint = NeonPink,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
        }
    }
}
