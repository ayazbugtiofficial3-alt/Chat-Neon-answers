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
    GREEN(
        id = "green",
        displayName = "Green",
        containerColor = Color(0xFF16A34A),
        gradientSecondaryColor = Color(0xFF15803D),
        contentColor = Color.White,
        borderColor = Color(0xFF166534)
    ),
    PURPLE(
        id = "purple",
        displayName = "Purple",
        containerColor = Color(0xFF7C3AED),
        gradientSecondaryColor = Color(0xFF6D28D9),
        contentColor = Color.White,
        borderColor = Color(0xFF5B21B6)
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
    ),
    PINK(
        id = "pink",
        displayName = "Pink",
        containerColor = Color(0xFFEC4899),
        gradientSecondaryColor = Color(0xFFDB2777),
        contentColor = Color.White,
        borderColor = Color(0xFFBE185D)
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
    GOOGLE_SIGN_IN_BUTTON(
        displayName = "Google Sign-In Button",
        description = "Sign in with Google button in Profile & Drawer",
        fieldName = "googleSignInButtonColor",
        defaultChoice = ButtonColorChoice.BLUE
    ),
    SIGN_OUT_BUTTON(
        displayName = "Sign-Out Button",
        description = "Sign Out button in Profile & Settings",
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
        displayName = "Main Action Buttons",
        description = "Primary buttons in Edit Profile, Voice, and Music sheets",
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
