package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AppLanguage
import com.example.data.ColorPreferencesStore
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.ThemeColorPreference
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeColorAndProfileTest {

    @Test
    fun `exactly fifteen button color choices and seven customizable element targets exist`() {
        val choices = ButtonColorChoice.entries
        assertEquals(15, choices.size)
        assertEquals(
            listOf(
                "Blue", "Cyan", "Teal", "Green", "Lime",
                "Yellow", "Orange", "Red", "Crimson", "Pink",
                "Magenta", "Purple", "Indigo", "White", "Black"
            ),
            choices.map { it.displayName }
        )
        assertEquals(15, choices.map { it.id }.toSet().size)

        // White and Yellow use dark text for contrast; all other vibrant colors use white text
        assertEquals(Color(0xFF0F172A), ButtonColorChoice.WHITE.contentColor)
        assertEquals(Color(0xFF0F172A), ButtonColorChoice.YELLOW.contentColor)
        choices.filter { it != ButtonColorChoice.WHITE && it != ButtonColorChoice.YELLOW }.forEach { choice ->
            assertEquals(Color.White, choice.contentColor)
        }

        val targets = ButtonColorTarget.entries
        assertEquals(7, targets.size)
        assertEquals(
            listOf(
                "Send Button",
                "Plus Button",
                "Chat Bubbles",
                "Sign-In Button",
                "Sign-Out Button",
                "Play Audio Button",
                "Action Buttons"
            ),
            targets.map { it.displayName }
        )

        // Chat Bubbles, Sign-In, and Sign-Out default to Blue
        assertEquals(ButtonColorChoice.BLUE, ButtonColorTarget.CHAT_BUBBLES.defaultChoice)
        assertEquals(ButtonColorChoice.BLUE, ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON.defaultChoice)
        assertEquals(ButtonColorChoice.BLUE, ButtonColorTarget.SIGN_OUT_BUTTON.defaultChoice)
    }

    @Test
    fun `theme preference updates targets cleanly and sanitizes invalid strings`() {
        val updated = ThemeColorPreference.DEFAULT
            .withTargetColor(ButtonColorTarget.SEND_BUTTON, ButtonColorChoice.CYAN)
            .withTargetColor(ButtonColorTarget.PLUS_BUTTON, ButtonColorChoice.CRIMSON)
            .withTargetColor(ButtonColorTarget.CHAT_BUBBLES, ButtonColorChoice.ORANGE)
            .withTargetColor(ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON, ButtonColorChoice.WHITE)
            .withTargetColor(ButtonColorTarget.SIGN_OUT_BUTTON, ButtonColorChoice.PINK)
            .withTargetColor(ButtonColorTarget.PLAY_AUDIO_BUTTON, ButtonColorChoice.TEAL)
            .withTargetColor(ButtonColorTarget.MAIN_ACTION_BUTTONS, ButtonColorChoice.INDIGO)

        assertEquals(ButtonColorChoice.CYAN, updated.colorFor(ButtonColorTarget.SEND_BUTTON))
        assertEquals(ButtonColorChoice.CRIMSON, updated.colorFor(ButtonColorTarget.PLUS_BUTTON))
        assertEquals(ButtonColorChoice.ORANGE, updated.colorFor(ButtonColorTarget.CHAT_BUBBLES))
        assertEquals(ButtonColorChoice.WHITE, updated.colorFor(ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON))
        assertEquals(ButtonColorChoice.PINK, updated.colorFor(ButtonColorTarget.SIGN_OUT_BUTTON))
        assertEquals(ButtonColorChoice.TEAL, updated.colorFor(ButtonColorTarget.PLAY_AUDIO_BUTTON))
        assertEquals(ButtonColorChoice.INDIGO, updated.colorFor(ButtonColorTarget.MAIN_ACTION_BUTTONS))

        val corrupt = ThemeColorPreference(
            userId = "u1",
            sendButtonColor = "invalid_neon_color",
            plusButtonColor = "",
            chatBubbleColor = "not_a_color",
            googleSignInButtonColor = "invalid"
        )
        val sanitized = corrupt.sanitized("u1")
        assertEquals(ButtonColorTarget.SEND_BUTTON.defaultChoice.id, sanitized.sendButtonColor)
        assertEquals(ButtonColorTarget.PLUS_BUTTON.defaultChoice.id, sanitized.plusButtonColor)
        assertEquals(ButtonColorTarget.CHAT_BUBBLES.defaultChoice.id, sanitized.chatBubbleColor)
        assertEquals(ButtonColorChoice.BLUE.id, sanitized.googleSignInButtonColor)
    }

    @Test
    fun `color and language preferences persist across restarts and isolate per user`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store1 = ColorPreferencesStore(context)

        val aliceColors = ThemeColorPreference(
            userId = "alice_uid",
            sendButtonColor = ButtonColorChoice.GREEN.id,
            plusButtonColor = ButtonColorChoice.PINK.id,
            chatBubbleColor = ButtonColorChoice.ORANGE.id,
            googleSignInButtonColor = ButtonColorChoice.BLUE.id,
            signOutButtonColor = ButtonColorChoice.BLACK.id,
            playAudioButtonColor = ButtonColorChoice.PURPLE.id,
            mainActionButtonsColor = ButtonColorChoice.WHITE.id
        )
        val bobColors = ThemeColorPreference(
            userId = "bob_uid",
            sendButtonColor = ButtonColorChoice.PURPLE.id,
            plusButtonColor = ButtonColorChoice.BLUE.id,
            chatBubbleColor = ButtonColorChoice.TEAL.id,
            googleSignInButtonColor = ButtonColorChoice.GREEN.id,
            signOutButtonColor = ButtonColorChoice.PINK.id,
            playAudioButtonColor = ButtonColorChoice.BLACK.id,
            mainActionButtonsColor = ButtonColorChoice.GREEN.id
        )
        val guestColors = ThemeColorPreference(
            userId = "guest",
            sendButtonColor = ButtonColorChoice.BLACK.id,
            plusButtonColor = ButtonColorChoice.WHITE.id,
            chatBubbleColor = ButtonColorChoice.MAGENTA.id,
            googleSignInButtonColor = ButtonColorChoice.CRIMSON.id,
            signOutButtonColor = ButtonColorChoice.BLUE.id,
            playAudioButtonColor = ButtonColorChoice.PINK.id,
            mainActionButtonsColor = ButtonColorChoice.PURPLE.id
        )

        store1.saveThemePreference("alice_uid", aliceColors)
        store1.saveThemePreference("bob_uid", bobColors)
        store1.saveThemePreference(null, guestColors)

        store1.savePreferredLanguage("alice_uid", AppLanguage.URDU)
        store1.savePreferredLanguage("bob_uid", AppLanguage.ARABIC)
        store1.savePreferredLanguage(null, AppLanguage.HINDI)

        // Simulate app restart with fresh ColorPreferencesStore instance (sync + DataStore)
        val store2 = ColorPreferencesStore(context)

        val restoredAliceSync = store2.getThemePreferenceSync("alice_uid")
        val restoredAlice = store2.getThemePreference("alice_uid")
        val restoredBob = store2.getThemePreference("bob_uid")
        val restoredGuest = store2.getThemePreference(null)

        assertEquals(ButtonColorChoice.ORANGE, restoredAliceSync.colorFor(ButtonColorTarget.CHAT_BUBBLES))
        assertEquals(ButtonColorChoice.GREEN, restoredAlice.colorFor(ButtonColorTarget.SEND_BUTTON))
        assertEquals(ButtonColorChoice.PINK, restoredAlice.colorFor(ButtonColorTarget.PLUS_BUTTON))
        assertEquals(ButtonColorChoice.ORANGE, restoredAlice.colorFor(ButtonColorTarget.CHAT_BUBBLES))
        assertEquals(ButtonColorChoice.WHITE, restoredAlice.colorFor(ButtonColorTarget.MAIN_ACTION_BUTTONS))

        assertEquals(ButtonColorChoice.PURPLE, restoredBob.colorFor(ButtonColorTarget.SEND_BUTTON))
        assertEquals(ButtonColorChoice.TEAL, restoredBob.colorFor(ButtonColorTarget.CHAT_BUBBLES))
        assertEquals(ButtonColorChoice.PINK, restoredBob.colorFor(ButtonColorTarget.SIGN_OUT_BUTTON))
        assertNotEquals(restoredAlice.sendButtonColor, restoredBob.sendButtonColor)

        assertEquals(ButtonColorChoice.BLACK, restoredGuest.colorFor(ButtonColorTarget.SEND_BUTTON))
        assertEquals(ButtonColorChoice.WHITE, restoredGuest.colorFor(ButtonColorTarget.PLUS_BUTTON))
        assertEquals(ButtonColorChoice.MAGENTA, restoredGuest.colorFor(ButtonColorTarget.CHAT_BUBBLES))
        assertEquals(ButtonColorChoice.CRIMSON, restoredGuest.colorFor(ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON))

        assertEquals(AppLanguage.URDU, store2.getPreferredLanguage("alice_uid"))
        assertEquals(AppLanguage.ARABIC, store2.getPreferredLanguage("bob_uid"))
        assertEquals(AppLanguage.HINDI, store2.getPreferredLanguage(null))
    }
}
