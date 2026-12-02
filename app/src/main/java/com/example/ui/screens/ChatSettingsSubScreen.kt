package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.Conversation
import com.example.model.UserProfile
import com.example.ui.components.ClearAllMessagesConfirmDialog
import com.example.ui.components.DeleteMessageConfirmDialog
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsCard
import com.example.ui.components.SettingsDivider
import com.example.ui.components.SettingsHeaderBar
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.SettingsToggleRow
import com.example.ui.theme.NeonTheme
import com.google.firebase.auth.FirebaseUser

@Composable
fun ChatSettingsSubScreen(
    activeConversation: Conversation?,
    searchGroundingEnabled: Boolean,
    autoSpeakResponses: Boolean,
    currentUser: FirebaseUser?,
    userProfile: UserProfile?,
    isGuest: Boolean,
    isAuthBusy: Boolean,
    onBack: () -> Unit,
    onNewChat: () -> Unit,
    onClearCurrentMessages: () -> Unit,
    onDeleteCurrentConversation: () -> Unit,
    onToggleGrounding: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val palette = NeonTheme.palette
    var showClearConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screenBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("chat_settings_sub_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            SettingsHeaderBar(
                title = "Chat Settings",
                subtitle = "Conversation controls, search grounding, and account sync",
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
                // Section 1: CONVERSATION ACTIONS
                item {
                    SettingsSectionHeader(title = "Current Conversation")
                    SettingsCard {
                        SettingsActionRow(
                            label = "Start New Conversation",
                            subtitle = "Begin a fresh chat session immediately",
                            icon = Icons.Default.AddComment,
                            onClick = {
                                onNewChat()
                                onBack()
                            },
                            testTag = "chat_setting_new_conversation"
                        )

                        SettingsDivider()

                        SettingsActionRow(
                            label = "Clear Current Messages",
                            subtitle = "Remove all messages in this conversation only",
                            icon = Icons.Default.DeleteSweep,
                            onClick = { showClearConfirm = true },
                            testTag = "chat_setting_clear_messages"
                        )

                        if (activeConversation != null) {
                            SettingsDivider()

                            SettingsActionRow(
                                label = "Delete Conversation",
                                subtitle = "Delete '${activeConversation.title}' completely",
                                icon = Icons.Default.DeleteOutline,
                                onClick = {
                                    onDeleteCurrentConversation()
                                    onBack()
                                },
                                testTag = "chat_setting_delete_conversation"
                            )
                        }
                    }
                }

                // Section 2: BEHAVIOR & SPEECH
                item {
                    SettingsSectionHeader(title = "Behavior & Speech")
                    SettingsCard {
                        SettingsToggleRow(
                            label = "Web Search Grounding",
                            subtitle = "Reference Google Search sources for answers",
                            checked = searchGroundingEnabled,
                            onCheckedChange = { onToggleGrounding() },
                            testTag = "toggle_search_grounding_chat"
                        )

                        SettingsDivider()

                        SettingsToggleRow(
                            label = "Auto-Speak AI Responses",
                            subtitle = "Automatically speak aloud each new AI answer",
                            checked = autoSpeakResponses,
                            onCheckedChange = { onToggleAutoSpeak() },
                            testTag = "toggle_auto_speak_chat"
                        )
                    }
                }

                // Section 3: ACCOUNT
                item {
                    SettingsSectionHeader(title = "Account & Cloud Sync")
                    SettingsCard {
                        val isSignedIn = currentUser != null && !isGuest
                        val accountLabel = if (isSignedIn) {
                            userProfile?.displayName ?: currentUser?.displayName ?: "Signed in with Google"
                        } else {
                            "Guest Mode (Local Storage Only)"
                        }
                        val actionLabel = if (isSignedIn) "Sign Out" else "Sign in with Google"
                        val actionIcon = if (isSignedIn) Icons.Default.Logout else Icons.Default.Login

                        SettingsActionRow(
                            label = actionLabel,
                            value = if (isSignedIn) "Connected" else "Guest",
                            subtitle = accountLabel,
                            icon = actionIcon,
                            onClick = {
                                if (isSignedIn) onSignOut() else onSignInWithGoogle()
                            },
                            testTag = "chat_setting_auth_action"
                        )
                    }
                }
            }
        }
    }

    ClearAllMessagesConfirmDialog(
        visible = showClearConfirm,
        onCancel = { showClearConfirm = false },
        onConfirmClearAll = {
            showClearConfirm = false
            onClearCurrentMessages()
        }
    )
}
