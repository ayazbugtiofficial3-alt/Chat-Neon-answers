package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.ButtonColorChoice
import com.example.model.ButtonColorTarget
import com.example.model.ThemeColorPreference
import com.example.model.UserProfile
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.google.firebase.auth.FirebaseUser

@Composable
fun EditProfileScreen(
    currentUser: FirebaseUser?,
    userProfile: UserProfile?,
    isGuest: Boolean,
    isAuthBusy: Boolean = false,
    isSaving: Boolean,
    errorMessage: String?,
    themeColorPreference: ThemeColorPreference,
    onSignInWithGoogle: () -> Unit,
    onSaveChanges: (displayName: String, pickedPhotoUri: Uri?) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = !isSaving, onBack = onCancel)

    val isSignedIn = currentUser != null && !isGuest
    val initialName = userProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser?.displayName
        ?: ""
    val initialPhotoUrl = userProfile?.photoUrl?.takeIf { it.isNotBlank() }
        ?: currentUser?.photoUrl?.toString()

    var displayNameInput by remember(currentUser?.uid, initialName) {
        mutableStateOf(initialName)
    }
    var pickedPhotoUri by remember(currentUser?.uid) {
        mutableStateOf<Uri?>(null)
    }

    // Zero-permission Android Photo Picker for Profile Avatar
    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
        }
    }

    val palette = NeonTheme.palette
    val mainActionColor = themeColorPreference.colorFor(ButtonColorTarget.MAIN_ACTION_BUTTONS)
    val signInColor = themeColorPreference.colorFor(ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON)

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = palette.screenBackground)
                if (palette.useAtmosphericWash) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.washTopRight, Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height * 0.08f),
                            radius = size.width * 0.7f
                        ),
                        center = Offset(size.width * 0.9f, size.height * 0.08f),
                        radius = size.width * 0.7f
                    )
                }
            }
            .testTag("edit_profile_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top Bar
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
                        onClick = { if (!isSaving) onCancel() },
                        enabled = !isSaving,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("edit_profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Edit Profile",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Update your profile photo and display name",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                if (!isSignedIn) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.tintedBlueSurface,
                        border = BorderStroke(1.dp, NeonBlue.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = NeonBlue,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Local Profile Active — Sign in to Sync",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "You can update your avatar and display name right away on this device, or sign in with Google to sync across devices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onSignInWithGoogle,
                                enabled = !isAuthBusy,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = signInColor.containerColor,
                                    contentColor = signInColor.contentColor
                                ),
                                border = if (signInColor == ButtonColorChoice.WHITE) {
                                    BorderStroke(1.dp, signInColor.borderColor)
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("edit_profile_signin_button")
                            ) {
                                if (isAuthBusy) {
                                    CircularProgressIndicator(
                                        color = signInColor.contentColor,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Opening Google Sign-In...",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                } else {
                                    Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Sign in with Google",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }
                }

                // Avatar Picker Preview Card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = palette.surface,
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(120.dp)
                                    .clip(CircleShape)
                                    .background(palette.surfaceVariant)
                                    .border(3.dp, NeonPurple, CircleShape)
                                    .clickable(enabled = !isSaving) {
                                        galleryPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("edit_profile_avatar_preview")
                            ) {
                                val previewModel: Any? = pickedPhotoUri ?: initialPhotoUrl
                                if (previewModel != null) {
                                    AsyncImage(
                                        model = previewModel,
                                        contentDescription = "Profile Picture Preview",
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
                                        modifier = Modifier.size(56.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = mainActionColor.containerColor,
                                shadowElevation = 4.dp,
                                border = BorderStroke(1.5.dp, Color.White),
                                modifier = Modifier
                                    .size(38.dp)
                                    .clickable(enabled = !isSaving) {
                                        galleryPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "Pick Photo",
                                        tint = mainActionColor.contentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedButton(
                            onClick = {
                                galleryPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("pick_gallery_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = NeonBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (pickedPhotoUri != null) "Choose Another Photo" else "Select Photo from Gallery",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                        }

                        if (pickedPhotoUri != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "New photo selected — tap Save Changes to apply",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonPurple
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Profile Fields Card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = palette.surface,
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Profile Information",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = displayNameInput,
                            onValueChange = { if (it.length <= 80) displayNameInput = it },
                            enabled = !isSaving,
                            singleLine = true,
                            label = { Text("Display Name") },
                            placeholder = { Text("Enter your name") },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonBlue,
                                unfocusedBorderColor = palette.border,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_name_input")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Email info (read-only from Google Account)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surfaceVariant,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = "Account Email",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Google Email",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                    Text(
                                        text = userProfile?.email ?: currentUser?.email ?: "Guest profile (local)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.errorSurface,
                        border = BorderStroke(1.dp, palette.errorBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_error_banner")
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.errorContent,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Bottom Save / Cancel Bar
            Surface(
                color = palette.surface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("edit_profile_cancel_button")
                    ) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                    }

                    Button(
                        onClick = { onSaveChanges(displayNameInput.ifBlank { "Neon User" }, pickedPhotoUri) },
                        enabled = !isSaving && (displayNameInput.isNotBlank() || pickedPhotoUri != null),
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
                            .weight(1.3f)
                            .height(50.dp)
                            .testTag("edit_profile_save_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = mainActionColor.contentColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Saving...",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        } else {
                            Text(
                                text = "Save Changes",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }
}
