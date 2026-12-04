package com.example

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AppLanguage
import com.example.data.ChatRepository
import com.example.data.ColorPreferencesStore
import com.example.model.AiVoiceOption
import com.example.model.AppThemeMode
import com.example.model.ChatMessage
import com.example.model.ThemeColorPreference
import com.example.ui.components.ChatMessageItem
import com.example.ui.components.ClearAllMessagesConfirmDialog
import com.example.ui.components.DeleteMessageConfirmDialog
import com.example.ui.components.MessageLongPressOverlay
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.theme.BlackNeonPalette
import com.example.ui.theme.LightNeonPalette
import com.example.ui.theme.NeonChatTheme
import com.example.ui.theme.NeonTheme
import com.example.ui.theme.WhiteNeonPalette
import com.example.ui.theme.paletteForMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeToggleAndMessageMenuTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("neon_app_theme_fast", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("neon_chat_guest_history", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `all three theme palettes have expected visual tokens and contrast`() {
        val light = paletteForMode(AppThemeMode.LIGHT)
        val white = paletteForMode(AppThemeMode.WHITE)
        val black = paletteForMode(AppThemeMode.BLACK)

        assertEquals(LightNeonPalette, light)
        assertFalse(light.isDark)
        assertTrue(light.useAtmosphericWash)
        assertNotEquals(light.screenBackground, light.textPrimary)

        assertEquals(WhiteNeonPalette, white)
        assertFalse(white.isDark)
        assertFalse(white.useAtmosphericWash)
        assertEquals(Color.White, white.screenBackground)
        assertEquals(Color.White, white.surface)
        assertNotEquals(white.screenBackground, white.textPrimary)

        assertEquals(BlackNeonPalette, black)
        assertTrue(black.isDark)
        assertTrue(black.screenBackground.red < 0.1f)
        assertTrue(black.textPrimary.red > 0.9f)
        assertNotEquals(black.screenBackground, black.textPrimary)
    }

    @Test
    fun `global theme mode persists across restarts and survives user login preferences`() = runBlocking {
        val store1 = ColorPreferencesStore(context)
        assertEquals(AppThemeMode.LIGHT, store1.getAppThemeModeSync())

        store1.saveAppThemeMode(AppThemeMode.BLACK)
        assertEquals(AppThemeMode.BLACK, store1.getAppThemeModeSync())

        // Simulate user login / switching preferences
        store1.saveThemePreference("google_uid_123", ThemeColorPreference.DEFAULT)
        store1.savePreferredLanguage("google_uid_123", AppLanguage.URDU)

        // Simulate fresh app restart
        val store2 = ColorPreferencesStore(context)
        assertEquals(AppThemeMode.BLACK, store2.getAppThemeModeSync())
        assertEquals(AppThemeMode.BLACK, store2.getAppThemeMode())

        store2.saveAppThemeMode(AppThemeMode.WHITE)
        val store3 = ColorPreferencesStore(context)
        assertEquals(AppThemeMode.WHITE, store3.getAppThemeModeSync())
        assertEquals(AppThemeMode.WHITE, store3.getAppThemeMode())
    }

    @Test
    fun `deleteMessage and clearConversationMessages persist across repository restarts and preserve other conversations`() = runBlocking {
        val repo1 = ChatRepository(context)
        val conv1 = repo1.createConversation(null, "First Chat").getOrThrow()
        val conv2 = repo1.createConversation(null, "Second Chat").getOrThrow()

        val msg1 = repo1.saveMessage(
            null,
            conv1.id,
            ChatMessage(id = "m1", sender = ChatMessage.SENDER_USER, text = "Keep or delete me")
        ).getOrThrow()
        val msg2 = repo1.saveMessage(
            null,
            conv1.id,
            ChatMessage(id = "m2", sender = ChatMessage.SENDER_MODEL, text = "Second reply")
        ).getOrThrow()
        val msg3 = repo1.saveMessage(
            null,
            conv1.id,
            ChatMessage(id = "m3", sender = ChatMessage.SENDER_USER, text = "Third prompt")
        ).getOrThrow()

        val otherConvMsg = repo1.saveMessage(
            null,
            conv2.id,
            ChatMessage(id = "other_m1", sender = ChatMessage.SENDER_USER, text = "Untouched chat message")
        ).getOrThrow()

        // Delete ONLY msg2 from conv1
        repo1.deleteMessage(null, conv1.id, msg2.id).getOrThrow()

        // Simulate app restart with fresh repository
        val repoAfterSingleDelete = ChatRepository(context)
        val conv1MsgsAfterDelete = repoAfterSingleDelete.observeMessages(null, conv1.id).first()
        assertEquals(listOf(msg1.id, msg3.id), conv1MsgsAfterDelete.map { it.id })

        val conv2MsgsCheck = repoAfterSingleDelete.observeMessages(null, conv2.id).first()
        assertEquals(listOf(otherConvMsg.id), conv2MsgsCheck.map { it.id })

        // Clear all messages from conv1 ONLY
        repoAfterSingleDelete.clearConversationMessages(null, conv1.id).getOrThrow()

        // Simulate second app restart
        val repoAfterClearAll = ChatRepository(context)
        val conv1MsgsAfterClear = repoAfterClearAll.observeMessages(null, conv1.id).first()
        assertTrue(conv1MsgsAfterClear.isEmpty())

        // Other conversation and its messages MUST still exist
        val allConvs = repoAfterClearAll.observeConversations(null).first()
        assertEquals(2, allConvs.size)
        val conv2MsgsAfterClear = repoAfterClearAll.observeMessages(null, conv2.id).first()
        assertEquals(listOf(otherConvMsg.id), conv2MsgsAfterClear.map { it.id })
    }

    @Test
    fun `theme toggle buttons switch Light White and Black themes immediately`() {
        var currentTheme by mutableStateOf(AppThemeMode.LIGHT)
        var observedPaletteMode by mutableStateOf(AppThemeMode.LIGHT)

        composeRule.setContent {
            NeonChatTheme(themeMode = currentTheme) {
                observedPaletteMode = NeonTheme.palette.mode
                ProfileSettingsScreen(
                    currentUser = null,
                    userProfile = null,
                    isGuest = true,
                    isAuthBusy = false,
                    searchGroundingEnabled = false,
                    selectedVoice = AiVoiceOption.DEFAULT_VOICE,
                    autoSpeakResponses = false,
                    selectedLanguage = AppLanguage.AUTO,
                    appThemeMode = currentTheme,
                    themeColorPreference = ThemeColorPreference.DEFAULT,
                    themeSaveNotice = null,
                    onBack = {},
                    onOpenEditProfile = {},
                    onSignInWithGoogle = {},
                    onSignOut = {},
                    onToggleGrounding = {},
                    onOpenVoiceSettings = {},
                    onSelectLanguage = {},
                    onSelectAppTheme = { mode -> currentTheme = mode },
                    onNewChat = {},
                    onSelectButtonColor = { _, _ -> },
                    onApplyColorToAll = {},
                    onResetColors = {},
                    onDismissThemeNotice = {}
                )
            }
        }

        assertEquals(AppThemeMode.LIGHT, observedPaletteMode)

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("theme_toggle_white"))
        composeRule.onNodeWithTag("theme_toggle_white").performClick()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.WHITE, currentTheme)
        assertEquals(AppThemeMode.WHITE, observedPaletteMode)

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("theme_toggle_black"))
        composeRule.onNodeWithTag("theme_toggle_black").performClick()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.BLACK, currentTheme)
        assertEquals(AppThemeMode.BLACK, observedPaletteMode)

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("theme_toggle_light"))
        composeRule.onNodeWithTag("theme_toggle_light").performClick()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.LIGHT, currentTheme)
        assertEquals(AppThemeMode.LIGHT, observedPaletteMode)
    }

    @Test
    fun `fast long press opens text popup with Copy Delete Clear All Messages and hides Copy for photos`() {
        composeRule.mainClock.autoAdvance = false

        var messages by mutableStateOf(
            listOf(
                ChatMessage(id = "u1", sender = ChatMessage.SENDER_USER, text = "Hello Neon Chat"),
                ChatMessage(id = "u2", sender = ChatMessage.SENDER_USER, text = "Keep this message"),
                ChatMessage(
                    id = "img1",
                    sender = ChatMessage.SENDER_MODEL,
                    text = "यहाँ आपकी तस्वीर तैयार है",
                    messageType = ChatMessage.TYPE_IMAGE_GEN,
                    imageUrl = "file:///fake/generated_photo.png"
                )
            )
        )
        var selectedForMenu by mutableStateOf<ChatMessage?>(null)
        var pendingDelete by mutableStateOf<ChatMessage?>(null)
        var showClearAllConfirm by mutableStateOf(false)

        composeRule.setContent {
            NeonChatTheme(themeMode = AppThemeMode.WHITE) {
                androidx.compose.foundation.layout.Column {
                    messages.forEach { msg ->
                        ChatMessageItem(
                            message = msg,
                            onRegenerate = {},
                            onFeedback = { _, _ -> },
                            onPreviewImage = {},
                            onSaveImage = {},
                            onLongPressMessage = { selectedForMenu = it }
                        )
                    }
                }
                MessageLongPressOverlay(
                    selectedMessage = selectedForMenu,
                    onDismiss = { selectedForMenu = null },
                    onCopyText = { msg ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Neon Chat", msg.text))
                    },
                    onRequestDeleteMessage = { pendingDelete = it },
                    onRequestClearAllMessages = { showClearAllConfirm = true }
                )
                DeleteMessageConfirmDialog(
                    message = pendingDelete,
                    onCancel = { pendingDelete = null },
                    onConfirmDelete = { target ->
                        messages = messages.filterNot { it.id == target.id }
                        pendingDelete = null
                    }
                )
                ClearAllMessagesConfirmDialog(
                    visible = showClearAllConfirm,
                    onCancel = { showClearAllConfirm = false },
                    onConfirmClearAll = {
                        messages = emptyList()
                        showClearAllConfirm = false
                    }
                )
            }
        }

        // 1. Brief tap (200ms) MUST NOT trigger popup menu
        composeRule.onNodeWithTag("user_message_bubble_u1").performTouchInput {
            down(center)
        }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.onNodeWithTag("user_message_bubble_u1").performTouchInput {
            up()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("message_long_press_popup").assertDoesNotExist()

        // 2. Fast <= 1s hold (~550ms) opens popup with Copy, Delete, Clear All Messages on text messages
        composeRule.onNodeWithTag("user_message_bubble_u1").performTouchInput {
            down(center)
        }
        composeRule.mainClock.advanceTimeBy(550L)
        composeRule.onNodeWithTag("user_message_bubble_u1").performTouchInput {
            up()
        }
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithTag("message_long_press_popup").assertIsDisplayed()
        composeRule.onNodeWithText("Copy").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed()
        composeRule.onNodeWithText("Clear All Messages").assertIsDisplayed()

        // 3. Tapping outside (scrim) closes popup
        composeRule.onNodeWithTag("message_menu_scrim").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("message_long_press_popup").assertDoesNotExist()

        // 4. Long pressing image/photo message hides Copy and shows ONLY Delete and Clear All Messages
        composeRule.onNodeWithTag("ai_message_bubble_img1").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(550L)
        composeRule.onNodeWithTag("ai_message_bubble_img1").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("message_long_press_popup").assertIsDisplayed()
        composeRule.onNodeWithTag("message_menu_copy").assertDoesNotExist()
        composeRule.onNodeWithText("Copy").assertDoesNotExist()
        composeRule.onNodeWithText("Delete").assertIsDisplayed()
        composeRule.onNodeWithText("Clear All Messages").assertIsDisplayed()

        composeRule.onNodeWithTag("message_menu_scrim").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        // 5. Open text message and test Copy copies ONLY selected message
        composeRule.onNodeWithTag("user_message_bubble_u1").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(550L)
        composeRule.onNodeWithTag("user_message_bubble_u1").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("message_menu_copy").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals("Hello Neon Chat", clipboard.primaryClip?.getItemAt(0)?.text?.toString())

        // 6. Select Delete -> Cancel preserves messages, then confirm Delete removes ONLY u1
        composeRule.onNodeWithTag("user_message_bubble_u1").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(550L)
        composeRule.onNodeWithTag("user_message_bubble_u1").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("message_menu_delete").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("delete_message_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_delete_message_cancel").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals(3, messages.size)

        composeRule.onNodeWithTag("user_message_bubble_u1").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(550L)
        composeRule.onNodeWithTag("user_message_bubble_u1").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("message_menu_delete").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_delete_message_confirm").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals(listOf("u2", "img1"), messages.map { it.id })

        // 7. Long-press u2 -> Clear All Messages -> Cancel keeps u2 -> Confirm clears all
        composeRule.onNodeWithTag("user_message_bubble_u2").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(550L)
        composeRule.onNodeWithTag("user_message_bubble_u2").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("message_menu_clear_all").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clear_all_messages_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_clear_messages_cancel").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals(2, messages.size)

        composeRule.onNodeWithTag("user_message_bubble_u2").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(550L)
        composeRule.onNodeWithTag("user_message_bubble_u2").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("message_menu_clear_all").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_clear_messages_confirm").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertTrue(messages.isEmpty())
    }
}
