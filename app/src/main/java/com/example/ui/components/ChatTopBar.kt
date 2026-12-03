package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.Conversation
import com.example.model.UserProfile
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.VipGold
import com.google.firebase.auth.FirebaseUser

@Composable
fun ChatTopBar(
    activeConversation: Conversation?,
    isOnline: Boolean,
    currentUser: FirebaseUser?,
    userProfile: UserProfile? = null,
    isGuest: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSettingsHub: () -> Unit,
    onVipClick: () -> Unit,
    onAccountClick: () -> Unit,
    onSignOutAndSignIn: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = NeonTheme.palette
    val context = LocalContext.current
    val resolvedName = userProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: if (!isGuest) currentUser?.displayName?.takeIf { it.isNotBlank() } else null
    val resolvedAvatarUrl = userProfile?.photoUrl?.takeIf { it.isNotBlank() }
        ?: if (!isGuest) currentUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() } else null
    val avatarVersion = userProfile?.updatedAt?.seconds ?: 0L

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Circular Hamburger Menu + Neon Chat Title & Subtitle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.surfaceElevated,
                    shadowElevation = 4.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
                    modifier = Modifier.size(42.dp)
                ) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("drawer_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Open Chat History",
                            tint = palette.hamburgerTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    modifier = Modifier
                        .clickable { onOpenDrawer() }
                        .padding(vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Neon Chat",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (isOnline) SuccessGreen else Color(0xFF94A3B8))
                        )
                    }
                    val subtitleText = activeConversation?.title
                        ?.takeIf { it.isNotBlank() && it != "New Conversation" }
                        ?: resolvedName?.let { "Hi, $it" }
                        ?: "Ask • Create • Explore"
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right: VIP Gradient Pill + Profile Avatar Pill above the chat
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .shadow(elevation = 6.dp, shape = RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(NeonPurple, NeonIndigo, NeonBlue)
                            )
                        )
                        .clickable(onClick = onVipClick)
                        .padding(horizontal = 13.dp)
                        .testTag("vip_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.WorkspacePremium,
                            contentDescription = "Neon Chat Features",
                            tint = VipGold,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "VIP",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                letterSpacing = 0.5.sp
                            ),
                            color = Color.White
                        )
                    }
                }

                // Visible Circular Profile Avatar (Tap = open Settings, Drag/Swipe = Sign Out & Google Sign In)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.surfaceElevated,
                    shadowElevation = 4.dp,
                    border = androidx.compose.foundation.BorderStroke(
                        width = 1.5.dp,
                        color = if (!resolvedAvatarUrl.isNullOrBlank() || (currentUser != null && !isGuest)) {
                            NeonPurple.copy(alpha = 0.65f)
                        } else {
                            NeonBlue.copy(alpha = 0.45f)
                        }
                    ),
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenSettingsHub)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { },
                                onDragEnd = { onSignOutAndSignIn() },
                                onDragCancel = { },
                                onDrag = { change, _ -> change.consume() }
                            )
                        }
                        .testTag("account_profile_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(
                            start = 4.dp,
                            end = if (resolvedName != null) 10.dp else 4.dp,
                            top = 4.dp,
                            bottom = 4.dp
                        )
                    ) {
                        var imageLoadFailed by remember(resolvedAvatarUrl, avatarVersion) {
                            mutableStateOf(false)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(NeonBlue, NeonPurple)
                                    )
                                )
                        ) {
                            val initial = resolvedName?.firstOrNull()?.uppercaseChar()?.toString()
                            if (initial != null) {
                                Text(
                                    text = initial,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    ),
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "User Profile",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            if (!resolvedAvatarUrl.isNullOrBlank() && !imageLoadFailed) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(resolvedAvatarUrl)
                                        .crossfade(true)
                                        .memoryCacheKey("${resolvedAvatarUrl}_$avatarVersion")
                                        .build(),
                                    contentDescription = "User Profile Photo",
                                    contentScale = ContentScale.Crop,
                                    onError = { imageLoadFailed = true },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            }
                        }

                        if (resolvedName != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = resolvedName.substringBefore(" "),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                ),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 72.dp)
                            )
                        }
                    }
                }
            }
        }

        // Offline connectivity banner
        AnimatedVisibility(visible = !isOnline) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.errorSurface)
                    .border(1.dp, palette.errorBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.WifiOff,
                    contentDescription = "Offline",
                    tint = palette.errorContent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Offline mode — messages will send once connected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.errorContent
                )
            }
        }
    }
}
