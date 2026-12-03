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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.ThemeColorPreference
import com.example.ui.components.AppearanceCustomizationSection
import com.example.ui.components.SettingsHeaderBar
import com.example.ui.theme.NeonTheme

@Composable
fun AppearanceSettingsScreen(
    appThemeMode: AppThemeMode,
    themeColorPreference: ThemeColorPreference,
    themeSaveNotice: String? = null,
    onBack: () -> Unit,
    onSelectAppTheme: (AppThemeMode) -> Unit,
    onSelectButtonColor: (ButtonColorTarget, ButtonColorChoice) -> Unit,
    onApplyColorToAll: (ButtonColorChoice) -> Unit,
    onResetColors: () -> Unit,
    onDismissThemeNotice: () -> Unit = {},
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
                subtitle = "Themes, 15 vibrant colors & live previews",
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
                item {
                    AppearanceCustomizationSection(
                        appThemeMode = appThemeMode,
                        themeColorPreference = themeColorPreference,
                        themeSaveNotice = themeSaveNotice,
                        onSelectAppTheme = onSelectAppTheme,
                        onSelectButtonColor = onSelectButtonColor,
                        onApplyColorToAll = onApplyColorToAll,
                        onResetColors = onResetColors,
                        onDismissThemeNotice = onDismissThemeNotice
                    )
                }
            }
        }
    }
}
