package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ai.AppLanguage
import com.example.model.AppGeneralSettings
import com.example.ui.components.ImagePreviewDialog
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsCard
import com.example.ui.components.SettingsDivider
import com.example.ui.components.SettingsHeaderBar
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.SettingsToggleRow
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme

@Composable
fun GeneralSettingsScreen(
    settings: AppGeneralSettings,
    onBack: () -> Unit,
    onUpdateSettings: (AppGeneralSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = NeonTheme.palette

    var showLanguagePickerDialog by remember { mutableStateOf(false) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker for Reference Photos
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val uriStr = uri.toString()
            if (!settings.referencePhotoUris.contains(uriStr)) {
                val updatedList = settings.referencePhotoUris + uriStr
                onUpdateSettings(settings.copy(referencePhotoUris = updatedList))
                Toast.makeText(context, "Reference photo added for AI image personalization!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screenBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("general_settings_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            SettingsHeaderBar(
                title = "General",
                subtitle = "Language, reference photos, web search, and intelligence",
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
                // Section 1: LANGUAGE & PERSONALIZATION
                item {
                    SettingsSectionHeader(title = "Language & Personalization")
                    SettingsCard {
                        val langDisplay = when (settings.appLanguage) {
                            AppLanguage.AUTO -> "Auto-detect"
                            else -> "${settings.appLanguage.displayLabel} (${settings.appLanguage.nativeLabel})"
                        }
                        SettingsActionRow(
                            label = "App Language",
                            value = langDisplay,
                            subtitle = "Interface & response language for Neon Chat",
                            showChevron = true,
                            onClick = { showLanguagePickerDialog = true },
                            testTag = "general_setting_app_language"
                        )

                        SettingsDivider()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Reference Photos",
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 15.5.sp
                                        ),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Saved photos used to personalize AI image creations",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                        color = palette.textSecondary
                                    )
                                }

                                Button(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NeonPurple,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .testTag("add_reference_photo_button")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Photo", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            if (settings.referencePhotoUris.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    settings.referencePhotoUris.forEach { uriStr ->
                                        Box(
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { previewImageUrl = uriStr }
                                                .testTag("ref_photo_thumb")
                                        ) {
                                            AsyncImage(
                                                model = uriStr,
                                                contentDescription = "Reference Photo",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(2.dp)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black.copy(alpha = 0.65f))
                                                    .clickable {
                                                        val updated = settings.referencePhotoUris.filterNot { it == uriStr }
                                                        onUpdateSettings(settings.copy(referencePhotoUris = updated))
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Delete photo",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Section 2: INTELLIGENCE & CAPABILITIES
                item {
                    SettingsSectionHeader(title = "Intelligence & Search")
                    SettingsCard {
                        SettingsToggleRow(
                            label = "Visual Answers",
                            subtitle = "Include rich visual diagrams, step illustrations, and photos in AI replies",
                            checked = settings.visualAnswersEnabled,
                            onCheckedChange = { onUpdateSettings(settings.copy(visualAnswersEnabled = it)) },
                            testTag = "toggle_visual_answers"
                        )

                        SettingsDivider()

                        SettingsToggleRow(
                            label = "Web Search",
                            subtitle = "Retrieve real-time Google search sources for current events and factual answers",
                            checked = settings.webSearchEnabled,
                            onCheckedChange = { onUpdateSettings(settings.copy(webSearchEnabled = it)) },
                            testTag = "toggle_web_search"
                        )

                        SettingsDivider()

                        SettingsToggleRow(
                            label = "Higher Intelligence",
                            subtitle = "Enable advanced reasoning model for math, coding, and multi-step logic",
                            checked = settings.higherIntelligenceEnabled,
                            onCheckedChange = { onUpdateSettings(settings.copy(higherIntelligenceEnabled = it)) },
                            testTag = "toggle_higher_intelligence"
                        )
                    }
                }

                // Section 3: INTERFACE & LOCAL LIBRARY
                item {
                    SettingsSectionHeader(title = "Interface & Library")
                    SettingsCard {
                        SettingsToggleRow(
                            label = "Homepage Suggestions",
                            subtitle = "Show creative topic prompts and suggestions on the empty chat screen",
                            checked = settings.homepageSuggestionsEnabled,
                            onCheckedChange = { onUpdateSettings(settings.copy(homepageSuggestionsEnabled = it)) },
                            testTag = "toggle_homepage_suggestions"
                        )

                        SettingsDivider()

                        SettingsToggleRow(
                            label = "Library Search",
                            subtitle = "Search attached media files and generated music tracks in your chats",
                            checked = settings.librarySearchEnabled,
                            onCheckedChange = { onUpdateSettings(settings.copy(librarySearchEnabled = it)) },
                            testTag = "toggle_library_search"
                        )
                    }
                }
            }
        }
    }

    // Language Picker Dialog
    if (showLanguagePickerDialog) {
        AlertDialog(
            onDismissRequest = { showLanguagePickerDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = "Select App Language",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        val isSelected = lang == settings.appLanguage
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) palette.selectedCardBg else palette.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) NeonPurple else palette.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onUpdateSettings(settings.copy(appLanguageTag = lang.name))
                                    showLanguagePickerDialog = false
                                }
                                .testTag("app_language_choice_${lang.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (lang == AppLanguage.AUTO) "Auto-detect" else lang.displayLabel,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = lang.nativeLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = NeonPurple,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguagePickerDialog = false }) {
                    Text("Done")
                }
            }
        )
    }

    // Photo Preview Modal
    if (previewImageUrl != null) {
        ImagePreviewDialog(
            imageUrl = previewImageUrl,
            onDismiss = { previewImageUrl = null }
        )
    }
}
