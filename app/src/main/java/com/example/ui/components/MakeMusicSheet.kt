package com.example.ui.components

import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.GeneratedMusicTrack
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.MusicGenUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MakeMusicSheet(
    uiState: MusicGenUiState,
    isMusicConfigured: Boolean,
    savedMusicApiKeyMasked: String = "",
    apiKeyError: String? = null,
    mainActionColor: ButtonColorChoice = ButtonColorTarget.MAIN_ACTION_BUTTONS.defaultChoice,
    onDismiss: () -> Unit,
    onSaveMusicApiKey: (String) -> Unit = {},
    onGenerateMusic: (String) -> Unit,
    onShareToChat: (GeneratedMusicTrack) -> Unit,
    onSaveTrack: suspend (GeneratedMusicTrack) -> Boolean
) {
    val palette = NeonTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var keyInput by remember { mutableStateOf("") }
    var showKeyEditor by remember(isMusicConfigured) { mutableStateOf(!isMusicConfigured) }
    var revealKey by remember { mutableStateOf(false) }

    val quickMoods = listOf(
        "Lo-fi chill beat with warm Rhodes piano",
        "Futuristic neon synthwave with driving bass",
        "Acoustic guitar and soft rain ambience",
        "Uplifting orchestral cinematic score"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        modifier = Modifier.testTag("make_music_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(NeonPink, NeonPurple))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "Make Music",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Music Studio",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Describe the mood, genre, or instruments",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                if (isMusicConfigured) {
                    TextButton(
                        onClick = { showKeyEditor = !showKeyEditor },
                        modifier = Modifier.testTag("toggle_music_key_editor")
                    ) {
                        Text(
                            text = if (showKeyEditor) "Hide Key" else "API Key ✓",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = SuccessGreen
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Interactive Music API Key Entry / Status Card
            if (showKeyEditor || !isMusicConfigured) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.tintedAccentSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, NeonPurple.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("music_not_configured_banner")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = "Music API Key",
                                tint = NeonPurple,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isMusicConfigured) {
                                    "Music API Key Active (${savedMusicApiKeyMasked.ifBlank { "Configured" }})"
                                } else {
                                    "Add Music API Key (Hugging Face Token)"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = keyInput,
                                onValueChange = { keyInput = it },
                                singleLine = true,
                                label = { Text("Music API Token (e.g. hf_...)") },
                                visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { revealKey = !revealKey }) {
                                        Icon(
                                            imageVector = if (revealKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (revealKey) "Hide key" else "Show key"
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("music_api_key_input")
                            )
                            Button(
                                onClick = {
                                    onSaveMusicApiKey(keyInput)
                                    keyInput = ""
                                    showKeyEditor = false
                                },
                                enabled = keyInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = mainActionColor.containerColor,
                                    contentColor = mainActionColor.contentColor
                                ),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("save_music_api_key_button")
                            ) {
                                Text("Save", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (!apiKeyError.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = apiKeyError,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.errorContent
                            )
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.successSurface)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Saved Music API key ready (${savedMusicApiKeyMasked.ifBlank { "Active" }})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }
            }

            // Style chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                quickMoods.forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.surfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .clickable { prompt = preset }
                    ) {
                        Text(
                            text = preset.substringBefore(" with").substringBefore(" and"),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Music description") },
                placeholder = { Text("e.g., Dreamy synthwave melody at 110 BPM") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("music_prompt_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            val isLoading = uiState is MusicGenUiState.Loading
            Button(
                onClick = { onGenerateMusic(prompt) },
                enabled = !isLoading && prompt.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = mainActionColor.containerColor,
                    contentColor = mainActionColor.contentColor
                ),
                border = if (mainActionColor == ButtonColorChoice.WHITE) {
                    androidx.compose.foundation.BorderStroke(1.dp, mainActionColor.borderColor)
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("generate_music_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = mainActionColor.contentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text((uiState as MusicGenUiState.Loading).status)
                } else {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Generate Music",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            // Error display
            if (uiState is MusicGenUiState.Error) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.warningSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, palette.warningBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Generated Track Preview + Download + Share
            if (uiState is MusicGenUiState.Success) {
                val track = uiState.track
                Spacer(modifier = Modifier.height(16.dp))
                MusicTrackPlayerCard(
                    fileUri = track.fileUri,
                    title = track.prompt,
                    mainActionColor = mainActionColor,
                    onDownload = {
                        scope.launch {
                            val ok = onSaveTrack(track)
                            Toast.makeText(
                                context,
                                if (ok) "Saved to Music/NeonChat!" else "Unable to save audio file",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onShareToChat = { onShareToChat(track) }
                )
            }
        }
    }
}

@Composable
fun MusicTrackPlayerCard(
    fileUri: String,
    title: String,
    mainActionColor: ButtonColorChoice = ButtonColorTarget.MAIN_ACTION_BUTTONS.defaultChoice,
    onDownload: () -> Unit,
    onShareToChat: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember(fileUri) { mutableStateOf(false) }
    var progress by remember(fileUri) { mutableFloatStateOf(0f) }
    var durationMs by remember(fileUri) { mutableIntStateOf(0) }
    var currentMs by remember(fileUri) { mutableIntStateOf(0) }
    var playerError by remember(fileUri) { mutableStateOf(false) }

    val mediaPlayer = remember(fileUri) {
        try {
            MediaPlayer().apply {
                setDataSource(context, Uri.parse(fileUri))
                prepare()
                durationMs = duration.coerceAtLeast(1)
                setOnCompletionListener {
                    isPlaying = false
                    progress = 0f
                    currentMs = 0
                }
            }
        } catch (e: Exception) {
            playerError = true
            null
        }
    }

    DisposableEffect(fileUri) {
        onDispose {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
        }
    }

    LaunchedEffect(isPlaying, mediaPlayer) {
        while (isPlaying && mediaPlayer != null) {
            runCatching {
                if (mediaPlayer.isPlaying) {
                    currentMs = mediaPlayer.currentPosition
                    progress = (currentMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                }
            }
            delay(200)
        }
    }

    val palette = NeonTheme.palette
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(NeonBlue, NeonPurple)))
                        .clickable(enabled = !playerError && mediaPlayer != null) {
                            mediaPlayer?.let { mp ->
                                if (isPlaying) {
                                    mp.pause()
                                    isPlaying = false
                                } else {
                                    mp.start()
                                    isPlaying = true
                                }
                            }
                        }
                        .testTag("music_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause Music" else "Play Music",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = if (playerError) "Audio file unavailable on this device" else "${formatSeconds(currentMs)} / ${formatSeconds(durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            if (!playerError && mediaPlayer != null) {
                Slider(
                    value = progress,
                    onValueChange = { fraction ->
                        progress = fraction
                        val seekMs = (fraction * durationMs).toInt()
                        currentMs = seekMs
                        runCatching { mediaPlayer.seekTo(seekMs) }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = NeonPurple,
                        activeTrackColor = NeonPurple
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDownload,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("music_download_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Download Music",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download")
                }

                if (onShareToChat != null) {
                    Button(
                        onClick = onShareToChat,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = mainActionColor.containerColor,
                            contentColor = mainActionColor.contentColor
                        ),
                        border = if (mainActionColor == ButtonColorChoice.WHITE) {
                            androidx.compose.foundation.BorderStroke(1.dp, mainActionColor.borderColor)
                        } else {
                            null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("music_share_to_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Add to Chat",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add to Chat")
                    }
                }
            }
        }
    }
}

private fun formatSeconds(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%d:%02d".format(min, sec)
}
