package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ChatMessage
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonTheme

internal fun isPhotoOrImageMessage(message: ChatMessage): Boolean {
    val isNonPhotoMedia = message.messageType == ChatMessage.TYPE_VIDEO_QA ||
        message.messageType == ChatMessage.TYPE_AUDIO_QA ||
        message.messageType == ChatMessage.TYPE_MUSIC_GEN
    if (isNonPhotoMedia) return false
    return message.messageType == ChatMessage.TYPE_IMAGE_GEN ||
        message.messageType == ChatMessage.TYPE_PHOTO_QA ||
        !message.imageUrl.isNullOrBlank()
}

@Composable
fun MessageLongPressOverlay(
    selectedMessage: ChatMessage?,
    onDismiss: () -> Unit,
    onCopyText: (ChatMessage) -> Unit,
    onRequestDeleteMessage: (ChatMessage) -> Unit,
    onRequestClearAllMessages: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = NeonTheme.palette

    BackHandler(enabled = selectedMessage != null) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = selectedMessage != null,
        enter = fadeIn(),
        exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(150)),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.24f))
                .then(
                    if (selectedMessage != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                    } else {
                        Modifier
                    }
                )
                .testTag("message_menu_scrim")
        ) {
            AnimatedVisibility(
                visible = selectedMessage != null,
                enter = fadeIn() + scaleIn(initialScale = 0.9f, animationSpec = spring()),
                exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(120)) + scaleOut(targetScale = 0.9f)
            ) {
                if (selectedMessage != null) {
                    val showCopyOption = !isPhotoOrImageMessage(selectedMessage) &&
                        selectedMessage.text.isNotBlank()

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.popupMenuBg,
                        shadowElevation = 14.dp,
                        border = BorderStroke(1.dp, palette.popupMenuBorder),
                        modifier = Modifier
                            .padding(horizontal = 32.dp)
                            .widthIn(min = 216.dp, max = 264.dp)
                            // Consume clicks on the menu container itself so tapping blank padding doesn't dismiss prematurely
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .testTag("message_long_press_popup")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (showCopyOption) {
                                MessagePopupActionRow(
                                    label = "Copy",
                                    icon = Icons.Default.ContentCopy,
                                    iconTint = NeonBlue,
                                    textColor = palette.textPrimary,
                                    testTag = "message_menu_copy",
                                    onClick = {
                                        onCopyText(selectedMessage)
                                        onDismiss()
                                    }
                                )

                                HorizontalDivider(
                                    color = palette.border.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }

                            MessagePopupActionRow(
                                label = "Delete",
                                icon = Icons.Default.DeleteOutline,
                                iconTint = ErrorRed,
                                textColor = ErrorRed,
                                testTag = "message_menu_delete",
                                onClick = {
                                    onDismiss()
                                    onRequestDeleteMessage(selectedMessage)
                                }
                            )

                            HorizontalDivider(
                                color = palette.border.copy(alpha = 0.6f),
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )

                            MessagePopupActionRow(
                                label = "Clear All Messages",
                                icon = Icons.Default.DeleteSweep,
                                iconTint = ErrorRed,
                                textColor = ErrorRed,
                                testTag = "message_menu_clear_all",
                                onClick = {
                                    onDismiss()
                                    onRequestClearAllMessages()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessagePopupActionRow(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    textColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            ),
            color = textColor
        )
    }
}

@Composable
fun DeleteMessageConfirmDialog(
    message: ChatMessage?,
    onCancel: () -> Unit,
    onConfirmDelete: (ChatMessage) -> Unit
) {
    if (message == null) return
    val palette = NeonTheme.palette

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = palette.surface,
        title = {
            Text(
                text = "Delete Message",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
        },
        text = {
            Text(
                text = "Are you sure you want to delete this message from the current conversation? This cannot be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirmDelete(message) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ErrorRed,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_delete_message_confirm")
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("confirm_delete_message_cancel")
            ) {
                Text("Cancel", color = palette.textPrimary)
            }
        },
        modifier = Modifier.testTag("delete_message_confirm_dialog")
    )
}

@Composable
fun ClearAllMessagesConfirmDialog(
    visible: Boolean,
    onCancel: () -> Unit,
    onConfirmClearAll: () -> Unit
) {
    if (!visible) return
    val palette = NeonTheme.palette

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = palette.surface,
        title = {
            Text(
                text = "Clear All Messages",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
        },
        text = {
            Text(
                text = "Clear all messages from this conversation only? Your other conversations and account data will stay safe.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmClearAll,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ErrorRed,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_clear_messages_confirm")
            ) {
                Text("Clear All")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("confirm_clear_messages_cancel")
            ) {
                Text("Cancel", color = palette.textPrimary)
            }
        },
        modifier = Modifier.testTag("clear_all_messages_confirm_dialog")
    )
}
