package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.ThemeColorPreference
import com.example.ui.components.AppThemeToggleCard
import com.example.ui.components.SettingsCard
import com.example.ui.components.SettingsHeaderBar
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.theme.NeonTheme

@Composable
fun AppearanceSettingsScreen(
    appThemeMode: AppThemeMode,
    themeColorPreference: ThemeColorPreference,
    onBack: () -> Unit,
    onSelectAppTheme: (AppThemeMode) -> Unit,
    onSelectButtonColor: (ButtonColorTarget, ButtonColorChoice) -> Unit,
    onApplyColorToAll: (ButtonColorChoice) -> Unit,
    onResetColors: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val palette = NeonTheme.palette

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screenBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("appearance_settings_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            SettingsHeaderBar(
                title = "Appearance",
                subtitle = "Themes, color palettes, and button styling",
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
                // Section 1: THREE THEMES (Light, White, Black)
                item {
                    SettingsSectionHeader(title = "Theme Mode")
                    SettingsCard {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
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
                                            .testTag("appearance_theme_${mode.id}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 2: BUTTON ACCENT COLORS
                item {
                    SettingsSectionHeader(title = "Button Accent Colors")
                    SettingsCard {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            ButtonColorTarget.entries.forEach { target ->
                                val currentChoice = themeColorPreference.colorFor(target)
                                SettingsSectionHeader(title = target.displayName)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                ) {
                                    ButtonColorChoice.entries.forEach { choice ->
                                        val isSelected = currentChoice == choice
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .background(choice.containerColor, CircleShape)
                                                .then(
                                                    if (isSelected) {
                                                        Modifier.border(
                                                            2.5.dp,
                                                            palette.textPrimary,
                                                            CircleShape
                                                        )
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .clickable { onSelectButtonColor(target, choice) }
                                                .testTag("color_${target.name.lowercase()}_${choice.id}")
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                androidx.compose.material3.OutlinedButton(
                                    onClick = onResetColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("appearance_reset_colors")
                                ) {
                                    androidx.compose.material3.Text("Reset to Defaults")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
