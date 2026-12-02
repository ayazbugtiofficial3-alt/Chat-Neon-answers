package com.example

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.example.ai.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.ChatMessage
import com.example.model.ComposerMode
import com.example.model.Conversation
import com.example.ui.components.ChatInputBar
import com.example.ui.components.ChatTopBar
import com.example.ui.components.PlusActionOverlay
import com.example.ui.components.SwipeUpNewChatDock
import com.example.ui.theme.NeonChatTheme
import com.example.voice.VoiceCaptureState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwipeUpNewChatTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `swipe up indicator triggers only on upward swipe and ignores tap or swipe down`() {
        var triggerCount = 0

        composeRule.setContent {
            NeonChatTheme(themeMode = AppThemeMode.LIGHT) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SwipeUpNewChatDock(
                        onSwipeUpTriggered = { triggerCount++ }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Swipe Up to Start New Chat").assertIsDisplayed()

        // Tap does NOT trigger
        composeRule.onNodeWithTag("swipe_up_new_chat_bar").performClick()
        composeRule.waitForIdle()
        assertEquals(0, triggerCount)

        // Swipe down does NOT trigger
        composeRule.onNodeWithTag("swipe_up_new_chat_bar").performTouchInput {
            swipeDown()
        }
        composeRule.waitForIdle()
        assertEquals(0, triggerCount)

        // Swipe up from bottom toward top triggers New Chat
        composeRule.onNodeWithTag("swipe_up_new_chat_bar").performTouchInput {
            swipeUp(
                startY = bottom,
                endY = top - 160f,
                durationMillis = 250L
            )
        }
        composeRule.waitForIdle()
        assertEquals(1, triggerCount)
    }

    @Test
    fun `swipe up transitions to fresh New Chat screen with title, Ask anything, mic, send, image mode, and photo upload`() {
        var nonce by mutableIntStateOf(0)
        var messages by mutableStateOf(
            listOf(
                ChatMessage(id = "old_1", sender = ChatMessage.SENDER_USER, text = "Old question")
            )
        )
        var composerMode by mutableStateOf(ComposerMode.CHAT)
        var plusExpanded by mutableStateOf(false)
        var photoPickerTriggered by mutableStateOf(false)
        var sentPrompt by mutableStateOf<String?>(null)

        composeRule.setContent {
            NeonChatTheme(themeMode = AppThemeMode.WHITE) {
                Scaffold(
                    topBar = {
                        ChatTopBar(
                            activeConversation = Conversation(
                                id = "conv_$nonce",
                                title = if (messages.isEmpty()) "New Conversation" else "Old Chat"
                            ),
                            isOnline = true,
                            currentUser = null,
                            isGuest = true,
                            onOpenDrawer = {},
                            onOpenSettingsHub = {},
                            onVipClick = {},
                            onAccountClick = {}
                        )
                    },
                    bottomBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ChatInputBar(
                                isGenerating = false,
                                composerMode = composerMode,
                                pendingAttachment = null,
                                voiceCaptureState = VoiceCaptureState.Idle,
                                selectedSpeechLanguage = AppLanguage.AUTO,
                                onSelectSpeechLanguage = {},
                                onStartVoiceListening = {},
                                onStopVoiceListening = {},
                                onCancelVoiceListening = {},
                                onClearVoiceError = {},
                                onSendMessage = { text, _ -> sentPrompt = text },
                                onStopGeneration = {},
                                onModeChange = { composerMode = it },
                                onRemoveAttachment = {},
                                resetTrigger = nonce,
                                applyNavBarsPadding = false
                            )
                            SwipeUpNewChatDock(
                                onSwipeUpTriggered = {
                                    messages = emptyList()
                                    composerMode = ComposerMode.CHAT
                                    nonce++
                                }
                            )
                        }
                    }
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        AnimatedContent(
                            targetState = nonce,
                            transitionSpec = {
                                (slideInVertically { it / 4 } + fadeIn()).togetherWith(
                                    slideOutVertically { -it / 6 } + fadeOut()
                                )
                            },
                            label = "testTransition"
                        ) { _ ->
                            if (messages.isEmpty()) {
                                Text("Clean New Chat Area")
                            } else {
                                Text(messages.first().text)
                            }
                        }

                        PlusActionOverlay(
                            expanded = plusExpanded,
                            onToggle = { plusExpanded = !plusExpanded },
                            onDismiss = { plusExpanded = false },
                            onAddVideo = {},
                            onAddSound = {},
                            onMakeMusic = {},
                            onAddPhoto = { photoPickerTriggered = true }
                        )
                    }
                }
            }
        }

        // Old chat initially visible + draft typed
        composeRule.onNodeWithText("Old question").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_input_text_field").performTextInput("Draft to clear")

        // Swipe up at bottom to start fresh New Chat
        composeRule.onNodeWithTag("swipe_up_new_chat_bar").performTouchInput {
            swipeUp(
                startY = bottom,
                endY = top - 160f,
                durationMillis = 250L
            )
        }
        composeRule.waitForIdle()

        // Fresh New Chat screen verifies Neon Chat title, clean conversation area, Ask anything..., Mic, Send
        composeRule.onNodeWithText("Neon Chat").assertIsDisplayed()
        composeRule.onNodeWithText("Clean New Chat Area").assertIsDisplayed()
        composeRule.onNodeWithText("Ask anything...").assertIsDisplayed()
        composeRule.onNodeWithTag("action_voice_input").assertIsDisplayed()
        composeRule.onNodeWithTag("action_send_message").assertIsDisplayed()

        // Ask question and send works cleanly in New Chat
        composeRule.onNodeWithTag("chat_input_text_field").performTextInput("Explain black holes")
        composeRule.onNodeWithTag("action_send_message").performClick()
        composeRule.waitForIdle()
        assertEquals("Explain black holes", sentPrompt)

        // Toggle AI image generation mode works in New Chat
        composeRule.onNodeWithTag("toggle_image_mode_button").performClick()
        composeRule.waitForIdle()
        assertEquals(ComposerMode.IMAGE_GEN, composerMode)
        composeRule.onNodeWithText("Describe an image to create...").assertIsDisplayed()

        // Photo upload option accessible via floating Plus button in New Chat
        composeRule.onNodeWithTag("floating_plus_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plus_option_add_photo").performClick()
        composeRule.waitForIdle()
        assertTrue(photoPickerTriggered)
    }
}
