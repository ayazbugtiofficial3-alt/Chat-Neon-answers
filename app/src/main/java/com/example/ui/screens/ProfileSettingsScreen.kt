package com.example.ui.screens

import androidx.activity.compose.BackHandler
import com.example.ui.components.AppThemeToggleCard
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ai.AppLanguage
import com.example.config.CreatorIdentityConfig
import com.example.model.AiVoiceOption
import com.example.model.AppThemeMode
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.ThemeColorPreference
import com.example.model.UserProfile
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.ui.theme.SuccessGreen
import com.google.firebase.auth.FirebaseUser

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsScreen(
    currentUser: FirebaseUser?,
    userProfile: UserProfile?,
    isGuest: Boolean,
    isAuthBusy: Boolean,
    authErrorMessage: String? = null,
    authSuccessNotice: String? = null,
    searchGroundingEnabled: Boolean,
    selectedVoice: AiVoiceOption,
    autoSpeakResponses: Boolean,
    selectedLanguage: AppLanguage,
    appThemeMode: AppThemeMode,
    themeColorPreference: ThemeColorPreference,
    themeSaveNotice: String?,
    onBack: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onDismissAuthNotice: () -> Unit = {},
    onToggleGrounding: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectAppTheme: (AppThemeMode) -> Unit,
    onNewChat: () -> Unit,
    onSelectButtonColor: (ButtonColorTarget, ButtonColorChoice) -> Unit,
    onApplyColorToAll: (ButtonColorChoice) -> Unit,
    onResetColors: () -> Unit,
    onDismissThemeNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val palette = NeonTheme.palette

    val isSignedIn = currentUser != null && !isGuest
    val resolvedPhotoUrl = userProfile?.photoUrl?.takeIf { it.isNotBlank() }
        ?: if (isSignedIn) currentUser?.photoUrl?.toString() else null
    val resolvedName = userProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: if (isSignedIn) currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Google User" else "Guest User"
    val resolvedEmail = if (isSignedIn) {
        userProfile?.email?.takeIf { it.isNotBlank() }
            ?: currentUser?.email?.takeIf { it.isNotBlank() }
            ?: "Signed in with Google"
    } else {
        "Local profile • Tap Sign in to sync"
    }

    val signInColor = themeColorPreference.colorFor(ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON)
    val signOutColor = themeColorPreference.colorFor(ButtonColorTarget.SIGN_OUT_BUTTON)
    val mainActionColor = themeColorPreference.colorFor(ButtonColorTarget.MAIN_ACTION_BUTTONS)

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = palette.screenBackground)
                if (palette.useAtmosphericWash) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.washTopRight, Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height * 0.06f),
                            radius = size.width * 0.7f
                        ),
                        center = Offset(size.width * 0.9f, size.height * 0.06f),
                        radius = size.width * 0.7f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.washBottomRight, Color.Transparent),
                            center = Offset(size.width * 0.1f, size.height * 0.92f),
                            radius = size.width * 0.75f
                        ),
                        center = Offset(size.width * 0.1f, size.height * 0.92f),
                        radius = size.width * 0.75f
                    )
                }
            }
            .testTag("profile_settings_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Header Bar
            Surface(
                color = palette.surfaceElevated,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("profile_settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Chat",
                            tint = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Profile & Settings",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Neon Chat • Account & Personalization",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .weight(1f)
            ) {
                // 1. PROFILE HERO & AUTHENTICATION CARD
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = palette.surface,
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(NeonBlue.copy(alpha = 0.14f), NeonPurple.copy(alpha = 0.16f))
                                        )
                                    )
                                    .border(2.5.dp, if (isSignedIn) NeonPurple else palette.border, CircleShape)
                            ) {
                                if (!resolvedPhotoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = resolvedPhotoUrl,
                                        contentDescription = "Profile Photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "Default Profile Avatar",
                                        tint = NeonPurple,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = resolvedName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("profile_display_name")
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = resolvedEmail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("profile_email_text")
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isSignedIn) palette.successSurface else palette.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSignedIn) SuccessGreen.copy(alpha = 0.4f) else palette.border
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSignedIn) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                        contentDescription = null,
                                        tint = if (isSignedIn) SuccessGreen else palette.textSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isSignedIn) "Google Account & Cloud Sync Active" else "Guest Mode (Local Storage)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isSignedIn) {
                                            if (palette.isDark) Color(0xFF86EFAC) else Color(0xFF15803D)
                                        } else {
                                            palette.textSecondary
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            // Action Buttons: Edit Profile + Google Sign-In / Sign-Out
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = onOpenEditProfile,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = mainActionColor.containerColor,
                                        contentColor = mainActionColor.contentColor
                                    ),
                                    border = if (mainActionColor == ButtonColorChoice.WHITE) {
                                        BorderStroke(1.dp, mainActionColor.borderColor)
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("edit_profile_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Profile",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Edit Profile",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }

                                val authBtnColor = if (isSignedIn) signOutColor else signInColor
                                Button(
                                    onClick = {
                                        if (isSignedIn) onSignOut() else onSignInWithGoogle()
                                    },
                                    enabled = !isAuthBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = authBtnColor.containerColor,
                                        contentColor = authBtnColor.contentColor
                                    ),
                                    border = if (authBtnColor == ButtonColorChoice.WHITE) {
                                        BorderStroke(1.dp, authBtnColor.borderColor)
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .height(48.dp)
                                        .testTag(if (isSignedIn) "profile_signout_button" else "profile_signin_button")
                                ) {
                                    if (isAuthBusy) {
                                        CircularProgressIndicator(
                                            color = authBtnColor.contentColor,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isSignedIn) Icons.Default.Logout else Icons.Default.Login,
                                            contentDescription = if (isSignedIn) "Sign Out" else "Sign in with Google",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isSignedIn) "Sign Out" else "Sign in with Google",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = !authErrorMessage.isNullOrBlank() || !authSuccessNotice.isNullOrBlank(),
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                val isError = !authErrorMessage.isNullOrBlank()
                                val statusText = authErrorMessage ?: authSuccessNotice.orEmpty()
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isError) palette.errorSurface else palette.successSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isError) palette.errorBorder else SuccessGreen.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp)
                                        .clickable { onDismissAuthNotice() }
                                        .testTag("profile_auth_status_banner")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isError) Icons.Default.CloudOff else Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = if (isError) palette.errorContent else SuccessGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = statusText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isError) palette.errorContent else palette.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. ACCOUNT SETTINGS SECTION
                item {
                    SettingsSectionCard(title = "Account Settings") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onToggleGrounding() }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            SettingsIconBadge(
                                icon = Icons.Default.Language,
                                tint = NeonBlue,
                                bg = palette.tintedBlueSurface
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Web Search Grounding",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Use live Google Search sources when answering",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            Switch(
                                checked = searchGroundingEnabled,
                                onCheckedChange = { onToggleGrounding() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = mainActionColor.containerColor.let {
                                        if (mainActionColor == ButtonColorChoice.WHITE) NeonBlue else it
                                    }
                                ),
                                modifier = Modifier.testTag("search_grounding_toggle")
                            )
                        }

                        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onNewChat()
                                    onBack()
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .testTag("new_chat_button")
                        ) {
                            SettingsIconBadge(
                                icon = Icons.Default.AddComment,
                                tint = NeonPurple,
                                bg = palette.tintedAccentSurface
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Start New Conversation",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Open a fresh chat thread immediately",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = palette.textSecondary
                            )
                        }
                    }
                }

                // 3. AI VOICE SETTINGS SECTION
                item {
                    SettingsSectionCard(title = "AI Voice Settings") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenVoiceSettings)
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                                .testTag("open_voice_settings_button")
                        ) {
                            SettingsIconBadge(
                                icon = Icons.Default.RecordVoiceOver,
                                tint = NeonPurple,
                                bg = palette.tintedAccentSurface
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Voice Profile & Playback",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Active: ${selectedVoice.displayName} • Auto-speak: ${if (autoSpeakResponses) "On" else "Off"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonBlue
                                )
                            }
                            Button(
                                onClick = onOpenVoiceSettings,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = mainActionColor.containerColor,
                                    contentColor = mainActionColor.contentColor
                                ),
                                border = if (mainActionColor == ButtonColorChoice.WHITE) {
                                    BorderStroke(1.dp, mainActionColor.borderColor)
                                } else {
                                    null
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text(
                                    text = "Configure",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }

                // 4. LANGUAGE SETTINGS SECTION
                item {
                    SettingsSectionCard(title = "Language Settings") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(
                                icon = Icons.Default.Translate,
                                tint = NeonCyan,
                                bg = palette.tintedBlueSurface
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Voice & AI Response Language",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Strictly Hindi & Urdu (No English)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf(AppLanguage.HINDI, AppLanguage.URDU, AppLanguage.AUTO).forEach { lang ->
                                val isSelected = selectedLanguage == lang
                                val chipBg = if (isSelected) {
                                    mainActionColor.containerColor
                                } else {
                                    palette.surfaceVariant
                                }
                                val chipText = if (isSelected) {
                                    mainActionColor.contentColor
                                } else {
                                    palette.textPrimary
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = chipBg,
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (isSelected) mainActionColor.borderColor else palette.border
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { onSelectLanguage(lang) }
                                        .testTag("settings_lang_${lang.name.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = chipText,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                        }
                                        Text(
                                            text = if (lang == AppLanguage.AUTO) "Auto (Hindi / Urdu)" else "${lang.displayLabel} (${lang.nativeLabel})",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = chipText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4b. DEDICATED THEME SETTINGS SECTION (Light Theme, White Theme, Black Theme toggle)
                item {
                    SettingsSectionCard(title = "Theme Settings") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(
                                icon = Icons.Default.Contrast,
                                tint = NeonBlue,
                                bg = palette.tintedBlueSurface
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Appearance Mode",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Active: ${appThemeMode.displayName} • Applies across the entire app",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                AppThemeToggleCard(
                                    mode = mode,
                                    isSelected = appThemeMode == mode,
                                    onClick = { onSelectAppTheme(mode) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_toggle_${mode.id}")
                                )
                            }
                        }
                    }
                }

                // Footer attribution
                item {
                    Text(
                        text = "Neon Chat • Developed by ${CreatorIdentityConfig.CREATOR_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}


@Composable
private fun SettingsSectionCard(
    title: String,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = NeonTheme.palette
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.surface,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = palette.textPrimary
                )
                trailingAction?.invoke()
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsIconBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}
