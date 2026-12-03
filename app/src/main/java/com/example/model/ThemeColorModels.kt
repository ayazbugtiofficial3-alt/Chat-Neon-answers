package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

enum class AppThemeMode(
    val id: String,
    val displayName: String,
    val description: String
) {
    LIGHT(
        id = "light",
        displayName = "Light Theme",
        description = "Comfortable soft-tinted light canvas"
    ),
    WHITE(
        id = "white",
        displayName = "White Theme",
        description = "Clean pure-white background with dark text"
    ),
    BLACK(
        id = "black",
        displayName = "Black Theme",
        description = "Premium dark background with light text"
    );

    companion object {
        fun fromId(id: String?, fallback: AppThemeMode = LIGHT): AppThemeMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: fallback
        }
    }
}

enum class ButtonColorChoice(
    val id: String,
    val displayName: String,
    val containerColor: Color,
    val gradientSecondaryColor: Color,
    val contentColor: Color,
    val borderColor: Color
) {
    BLUE(
        id = "blue",
        displayName = "Blue",
        containerColor = Color(0xFF2563EB),
        gradientSecondaryColor = Color(0xFF4F46E5),
        contentColor = Color.White,
        borderColor = Color(0xFF1D4ED8)
    ),
    CYAN(
        id = "cyan",
        displayName = "Cyan",
        containerColor = Color(0xFF06B6D4),
        gradientSecondaryColor = Color(0xFF0891B2),
        contentColor = Color.White,
        borderColor = Color(0xFF0E7490)
    ),
    TEAL(
        id = "teal",
        displayName = "Teal",
        containerColor = Color(0xFF0D9488),
        gradientSecondaryColor = Color(0xFF0F766E),
        contentColor = Color.White,
        borderColor = Color(0xFF115E59)
    ),
    GREEN(
        id = "green",
        displayName = "Green",
        containerColor = Color(0xFF16A34A),
        gradientSecondaryColor = Color(0xFF15803D),
        contentColor = Color.White,
        borderColor = Color(0xFF166534)
    ),
    LIME(
        id = "lime",
        displayName = "Lime",
        containerColor = Color(0xFF65A30D),
        gradientSecondaryColor = Color(0xFF4D7C0F),
        contentColor = Color.White,
        borderColor = Color(0xFF3F6212)
    ),
    YELLOW(
        id = "yellow",
        displayName = "Yellow",
        containerColor = Color(0xFFEAB308),
        gradientSecondaryColor = Color(0xFFCA8A04),
        contentColor = Color(0xFF0F172A),
        borderColor = Color(0xFFA16207)
    ),
    ORANGE(
        id = "orange",
        displayName = "Orange",
        containerColor = Color(0xFFF97316),
        gradientSecondaryColor = Color(0xFFEA580C),
        contentColor = Color.White,
        borderColor = Color(0xFFC2410C)
    ),
    RED(
        id = "red",
        displayName = "Red",
        containerColor = Color(0xFFDC2626),
        gradientSecondaryColor = Color(0xFFB91C1C),
        contentColor = Color.White,
        borderColor = Color(0xFF991B1B)
    ),
    CRIMSON(
        id = "crimson",
        displayName = "Crimson",
        containerColor = Color(0xFFE11D48),
        gradientSecondaryColor = Color(0xFFBE123C),
        contentColor = Color.White,
        borderColor = Color(0xFF9F1239)
    ),
    PINK(
        id = "pink",
        displayName = "Pink",
        containerColor = Color(0xFFEC4899),
        gradientSecondaryColor = Color(0xFFDB2777),
        contentColor = Color.White,
        borderColor = Color(0xFFBE185D)
    ),
    MAGENTA(
        id = "magenta",
        displayName = "Magenta",
        containerColor = Color(0xFFC026D3),
        gradientSecondaryColor = Color(0xFFA21CAF),
        contentColor = Color.White,
        borderColor = Color(0xFF86198F)
    ),
    PURPLE(
        id = "purple",
        displayName = "Purple",
        containerColor = Color(0xFF7C3AED),
        gradientSecondaryColor = Color(0xFF6D28D9),
        contentColor = Color.White,
        borderColor = Color(0xFF5B21B6)
    ),
    INDIGO(
        id = "indigo",
        displayName = "Indigo",
        containerColor = Color(0xFF4F46E5),
        gradientSecondaryColor = Color(0xFF4338CA),
        contentColor = Color.White,
        borderColor = Color(0xFF3730A3)
    ),
    WHITE(
        id = "white",
        displayName = "White",
        containerColor = Color(0xFFFFFFFF),
        gradientSecondaryColor = Color(0xFFF1F5F9),
        contentColor = Color(0xFF0F172A),
        borderColor = Color(0xFFCBD5E1)
    ),
    BLACK(
        id = "black",
        displayName = "Black",
        containerColor = Color(0xFF111827),
        gradientSecondaryColor = Color(0xFF1F2937),
        contentColor = Color.White,
        borderColor = Color(0xFF374151)
    );

    companion object {
        fun fromId(id: String?, fallback: ButtonColorChoice = BLUE): ButtonColorChoice {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: fallback
        }
    }
}

enum class ButtonColorTarget(
    val displayName: String,
    val description: String,
    val fieldName: String,
    val defaultChoice: ButtonColorChoice
) {
    SEND_BUTTON(
        displayName = "Send Button",
        description = "Message send action in the bottom chat composer",
        fieldName = "sendButtonColor",
        defaultChoice = ButtonColorChoice.BLUE
    ),
    PLUS_BUTTON(
        displayName = "Plus Button",
        description = "Floating + media & music action button",
        fieldName = "plusButtonColor",
        defaultChoice = ButtonColorChoice.PURPLE
    ),
    CHAT_BUBBLES(
        displayName = "Chat Bubbles",
        description = "Your sent chat message bubbles in conversations",
        fieldName = "chatBubbleColor",
        defaultChoice = ButtonColorChoice.BLUE
    ),
    GOOGLE_SIGN_IN_BUTTON(
        displayName = "Sign-In Button",
        description = "Sign in with Google button on Home, Drawer & Profile",
        fieldName = "googleSignInButtonColor",
        defaultChoice = ButtonColorChoice.BLUE
    ),
    SIGN_OUT_BUTTON(
        displayName = "Sign-Out Button",
        description = "Sign Out button in Drawer & Profile",
        fieldName = "signOutButtonColor",
        defaultChoice = ButtonColorChoice.BLUE
    ),
    PLAY_AUDIO_BUTTON(
        displayName = "Play Audio Button",
        description = "Play / Pause / Replay voice buttons on AI replies",
        fieldName = "playAudioButtonColor",
        defaultChoice = ButtonColorChoice.PURPLE
    ),
    MAIN_ACTION_BUTTONS(
        displayName = "Action Buttons",
        description = "Primary action buttons across Settings, Voice, Profile & Music",
        fieldName = "mainActionButtonsColor",
        defaultChoice = ButtonColorChoice.BLUE
    )
}

@Keep
@IgnoreExtraProperties
data class ThemeColorPreference(
    val userId: String = "",
    val sendButtonColor: String = ButtonColorTarget.SEND_BUTTON.defaultChoice.id,
    val plusButtonColor: String = ButtonColorTarget.PLUS_BUTTON.defaultChoice.id,
    val chatBubbleColor: String = ButtonColorTarget.CHAT_BUBBLES.defaultChoice.id,
    val googleSignInButtonColor: String = ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON.defaultChoice.id,
    val signOutButtonColor: String = ButtonColorTarget.SIGN_OUT_BUTTON.defaultChoice.id,
    val playAudioButtonColor: String = ButtonColorTarget.PLAY_AUDIO_BUTTON.defaultChoice.id,
    val mainActionButtonsColor: String = ButtonColorTarget.MAIN_ACTION_BUTTONS.defaultChoice.id,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun colorFor(target: ButtonColorTarget): ButtonColorChoice {
        return when (target) {
            ButtonColorTarget.SEND_BUTTON -> ButtonColorChoice.fromId(sendButtonColor, target.defaultChoice)
            ButtonColorTarget.PLUS_BUTTON -> ButtonColorChoice.fromId(plusButtonColor, target.defaultChoice)
            ButtonColorTarget.CHAT_BUBBLES -> ButtonColorChoice.fromId(chatBubbleColor, target.defaultChoice)
            ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON -> ButtonColorChoice.fromId(googleSignInButtonColor, target.defaultChoice)
            ButtonColorTarget.SIGN_OUT_BUTTON -> ButtonColorChoice.fromId(signOutButtonColor, target.defaultChoice)
            ButtonColorTarget.PLAY_AUDIO_BUTTON -> ButtonColorChoice.fromId(playAudioButtonColor, target.defaultChoice)
            ButtonColorTarget.MAIN_ACTION_BUTTONS -> ButtonColorChoice.fromId(mainActionButtonsColor, target.defaultChoice)
        }
    }

    fun withTargetColor(target: ButtonColorTarget, choice: ButtonColorChoice): ThemeColorPreference {
        return when (target) {
            ButtonColorTarget.SEND_BUTTON -> copy(sendButtonColor = choice.id)
            ButtonColorTarget.PLUS_BUTTON -> copy(plusButtonColor = choice.id)
            ButtonColorTarget.CHAT_BUBBLES -> copy(chatBubbleColor = choice.id)
            ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON -> copy(googleSignInButtonColor = choice.id)
            ButtonColorTarget.SIGN_OUT_BUTTON -> copy(signOutButtonColor = choice.id)
            ButtonColorTarget.PLAY_AUDIO_BUTTON -> copy(playAudioButtonColor = choice.id)
            ButtonColorTarget.MAIN_ACTION_BUTTONS -> copy(mainActionButtonsColor = choice.id)
        }
    }

    fun sanitized(uid: String = userId): ThemeColorPreference {
        return ThemeColorPreference(
            userId = uid,
            sendButtonColor = colorFor(ButtonColorTarget.SEND_BUTTON).id,
            plusButtonColor = colorFor(ButtonColorTarget.PLUS_BUTTON).id,
            chatBubbleColor = colorFor(ButtonColorTarget.CHAT_BUBBLES).id,
            googleSignInButtonColor = colorFor(ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON).id,
            signOutButtonColor = colorFor(ButtonColorTarget.SIGN_OUT_BUTTON).id,
            playAudioButtonColor = colorFor(ButtonColorTarget.PLAY_AUDIO_BUTTON).id,
            mainActionButtonsColor = colorFor(ButtonColorTarget.MAIN_ACTION_BUTTONS).id,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    companion object {
        val DEFAULT = ThemeColorPreference()
    }
}
