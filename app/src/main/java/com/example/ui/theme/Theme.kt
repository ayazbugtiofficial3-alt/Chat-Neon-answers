package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.model.AppThemeMode

@Immutable
data class NeonChatPalette(
    val mode: AppThemeMode,
    val isDark: Boolean,
    val screenBackground: Color,
    val useAtmosphericWash: Boolean,
    val washTopRight: Color,
    val washBottomLeft: Color,
    val washBottomRight: Color,
    val washBottomCenter: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceVariant: Color,
    val tintedAccentSurface: Color,
    val tintedBlueSurface: Color,
    val successSurface: Color,
    val errorSurface: Color,
    val errorBorder: Color,
    val errorContent: Color,
    val warningSurface: Color,
    val warningBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val border: Color,
    val aiBubbleBg: Color,
    val aiBubbleBorder: Color,
    val userBubbleBg: Color,
    val userBubbleText: Color,
    val chipUnselectedBg: Color,
    val micIdleBg: Color,
    val sparkleIdleStart: Color,
    val sparkleIdleEnd: Color,
    val hamburgerTint: Color,
    val avatarFallbackTint: Color,
    val selectedCardBg: Color,
    val popupMenuBg: Color,
    val popupMenuBorder: Color
)

val LightNeonPalette = NeonChatPalette(
    mode = AppThemeMode.LIGHT,
    isDark = false,
    screenBackground = BackgroundLight,
    useAtmosphericWash = true,
    washTopRight = Color(0x33C7D2FE),
    washBottomLeft = Color(0x4D93C5FD),
    washBottomRight = Color(0x45F9A8D4),
    washBottomCenter = Color(0x2EA78BFA),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFAFFFFFF),
    surfaceVariant = SurfaceVariantLight,
    tintedAccentSurface = Color(0xFFF5F3FF),
    tintedBlueSurface = Color(0xFFEFF6FF),
    successSurface = Color(0xFFECFDF5),
    errorSurface = Color(0xFFFEF2F2),
    errorBorder = Color(0xFFFECACA),
    errorContent = Color(0xFFB91C1C),
    warningSurface = Color(0xFFFFF7ED),
    warningBorder = Color(0xFFFED7AA),
    textPrimary = TextPrimary,
    textSecondary = TextSecondary,
    textTertiary = TextTertiary,
    border = BorderLight,
    aiBubbleBg = AiBubbleBg,
    aiBubbleBorder = BorderLight,
    userBubbleBg = UserBubbleBg,
    userBubbleText = UserBubbleText,
    chipUnselectedBg = Color(0xFFF1F5F9),
    micIdleBg = Color(0xFFF3F4F6),
    sparkleIdleStart = Color(0xFFEEF2FF),
    sparkleIdleEnd = Color(0xFFE0E7FF),
    hamburgerTint = Color(0xFF1E3A8A),
    avatarFallbackTint = Color(0xFF475569),
    selectedCardBg = Color(0xFFEEF2FF),
    popupMenuBg = Color.White,
    popupMenuBorder = Color(0xFFE2E8F0)
)

val WhiteNeonPalette = NeonChatPalette(
    mode = AppThemeMode.WHITE,
    isDark = false,
    screenBackground = BackgroundWhite,
    useAtmosphericWash = false,
    washTopRight = Color.Transparent,
    washBottomLeft = Color.Transparent,
    washBottomRight = Color.Transparent,
    washBottomCenter = Color.Transparent,
    surface = Color.White,
    surfaceElevated = Color.White,
    surfaceVariant = SurfaceVariantWhite,
    tintedAccentSurface = Color(0xFFFAF5FF),
    tintedBlueSurface = Color(0xFFF0F7FF),
    successSurface = Color(0xFFF0FDF4),
    errorSurface = Color(0xFFFEF2F2),
    errorBorder = Color(0xFFFECACA),
    errorContent = Color(0xFFB91C1C),
    warningSurface = Color(0xFFFFF7ED),
    warningBorder = Color(0xFFFED7AA),
    textPrimary = TextPrimaryWhite,
    textSecondary = TextSecondaryWhite,
    textTertiary = Color(0xFF71717A),
    border = BorderWhite,
    aiBubbleBg = AiBubbleWhiteBg,
    aiBubbleBorder = BorderWhite,
    userBubbleBg = Color(0xFF2563EB),
    userBubbleText = Color.White,
    chipUnselectedBg = Color(0xFFF4F4F5),
    micIdleBg = Color(0xFFF4F4F5),
    sparkleIdleStart = Color(0xFFF4F4F5),
    sparkleIdleEnd = Color(0xFFE4E4E7),
    hamburgerTint = Color(0xFF18181B),
    avatarFallbackTint = Color(0xFF3F3F46),
    selectedCardBg = Color(0xFFEFF6FF),
    popupMenuBg = Color.White,
    popupMenuBorder = BorderWhite
)

val BlackNeonPalette = NeonChatPalette(
    mode = AppThemeMode.BLACK,
    isDark = true,
    screenBackground = BackgroundBlack,
    useAtmosphericWash = true,
    washTopRight = Color(0x223B82F6),
    washBottomLeft = Color(0x1F6366F1),
    washBottomRight = Color(0x1CEC4899),
    washBottomCenter = Color(0x188B5CF6),
    surface = SurfaceBlack,
    surfaceElevated = SurfaceElevatedBlack,
    surfaceVariant = SurfaceVariantBlack,
    tintedAccentSurface = Color(0xFF1E1B38),
    tintedBlueSurface = Color(0xFF16223B),
    successSurface = Color(0xFF0F291E),
    errorSurface = Color(0xFF2D161A),
    errorBorder = Color(0xFF7F1D1D),
    errorContent = Color(0xFFFCA5A5),
    warningSurface = Color(0xFF2B1D12),
    warningBorder = Color(0xFF7C2D12),
    textPrimary = TextPrimaryBlack,
    textSecondary = TextSecondaryBlack,
    textTertiary = TextTertiaryBlack,
    border = BorderBlack,
    aiBubbleBg = AiBubbleBlackBg,
    aiBubbleBorder = BorderBlack,
    userBubbleBg = UserBubbleBlackBg,
    userBubbleText = Color.White,
    chipUnselectedBg = SurfaceVariantBlack,
    micIdleBg = SurfaceVariantBlack,
    sparkleIdleStart = Color(0xFF1E293B),
    sparkleIdleEnd = Color(0xFF273046),
    hamburgerTint = Color(0xFF93C5FD),
    avatarFallbackTint = Color(0xFFCBD5E1),
    selectedCardBg = Color(0xFF1B2542),
    popupMenuBg = Color(0xFF171C28),
    popupMenuBorder = Color(0xFF2D364D)
)

fun paletteForMode(mode: AppThemeMode): NeonChatPalette = when (mode) {
    AppThemeMode.LIGHT -> LightNeonPalette
    AppThemeMode.WHITE -> WhiteNeonPalette
    AppThemeMode.BLACK -> BlackNeonPalette
}

val LocalNeonPalette = staticCompositionLocalOf { LightNeonPalette }

object NeonTheme {
    val palette: NeonChatPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalNeonPalette.current
}

private val LightColorScheme = lightColorScheme(
    primary = NeonPink,
    onPrimary = Color.White,
    primaryContainer = NeonPinkLight,
    onPrimaryContainer = NeonPink,
    secondary = NeonCyan,
    onSecondary = Color.White,
    secondaryContainer = NeonCyanLight,
    onSecondaryContainer = NeonCyan,
    tertiary = NeonPurple,
    onTertiary = Color.White,
    tertiaryContainer = NeonPurpleLight,
    onTertiaryContainer = NeonPurple,
    background = BackgroundLight,
    onBackground = TextPrimary,
    surface = SurfaceLight,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondary,
    outline = BorderLight,
    outlineVariant = BorderLight.copy(alpha = 0.5f),
    error = ErrorRed,
    onError = Color.White
)

private val WhiteColorScheme = lightColorScheme(
    primary = NeonBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEFF6FF),
    onPrimaryContainer = NeonBlue,
    secondary = NeonCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0F9FF),
    onSecondaryContainer = NeonCyan,
    tertiary = NeonPurple,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFAF5FF),
    onTertiaryContainer = NeonPurple,
    background = BackgroundWhite,
    onBackground = TextPrimaryWhite,
    surface = Color.White,
    onSurface = TextPrimaryWhite,
    surfaceVariant = SurfaceVariantWhite,
    onSurfaceVariant = TextSecondaryWhite,
    outline = BorderWhite,
    outlineVariant = BorderWhite.copy(alpha = 0.6f),
    error = ErrorRed,
    onError = Color.White
)

private val BlackColorScheme = darkColorScheme(
    primary = NeonPink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3B152A),
    onPrimaryContainer = Color(0xFFFBCFE8),
    secondary = NeonCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF172554),
    onSecondaryContainer = Color(0xFFBFDBFE),
    tertiary = NeonPurple,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF2E1065),
    onTertiaryContainer = Color(0xFFDDD6FE),
    background = BackgroundBlack,
    onBackground = TextPrimaryBlack,
    surface = SurfaceBlack,
    onSurface = TextPrimaryBlack,
    surfaceVariant = SurfaceVariantBlack,
    onSurfaceVariant = TextSecondaryBlack,
    outline = BorderBlack,
    outlineVariant = BorderBlack.copy(alpha = 0.6f),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

@Composable
fun NeonChatTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val palette = paletteForMode(themeMode)
    val colorScheme = when (themeMode) {
        AppThemeMode.LIGHT -> LightColorScheme
        AppThemeMode.WHITE -> WhiteColorScheme
        AppThemeMode.BLACK -> BlackColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !palette.isDark
                controller.isAppearanceLightNavigationBars = !palette.isDark
            }
        }
    }

    CompositionLocalProvider(LocalNeonPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
