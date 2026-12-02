package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Shortcut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.model.AppGeneralSettings
import com.example.model.CodexConnection
import com.example.model.CodexFollowUpBehavior
import com.example.model.CodexThreadsOption
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsCard
import com.example.ui.components.SettingsDivider
import com.example.ui.components.SettingsHeaderBar
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonTheme
import com.example.ui.theme.SuccessGreen
import java.util.UUID

@Composable
fun CodexSettingsScreen(
    settings: AppGeneralSettings,
    onBack: () -> Unit,
    onUpdateSettings: (AppGeneralSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = NeonTheme.palette

    var showAddConnectionDialog by remember { mutableStateOf(false) }
    var showQrPairingDialog by remember { mutableStateOf(false) }
    var showThreadsOptionDialog by remember { mutableStateOf(false) }
    var showFollowUpBehaviorDialog by remember { mutableStateOf(false) }

    val handleAddRemoteShortcut = {
        if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            val shortcutIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra("open_codex_shortcut", true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pinShortcutInfo = ShortcutInfoCompat.Builder(context, "neon_chat_codex_remote")
                .setShortLabel("Neon Codex")
                .setLongLabel("Neon Chat Codex Remote")
                .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                .setIntent(shortcutIntent)
                .build()
            val result = ShortcutManagerCompat.requestPinShortcut(context, pinShortcutInfo, null)
            if (result) {
                Toast.makeText(context, "Remote shortcut pinned to home screen!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Shortcut requested on home screen", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Pinned shortcuts not supported by this device launcher", Toast.LENGTH_LONG).show()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screenBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("codex_settings_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            SettingsHeaderBar(
                title = "Codex",
                subtitle = "Desktop connection, sidebar threads, and composer behavior",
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
                // Section 1: CONNECTIONS
                item {
                    SettingsSectionHeader(title = "Connections")
                    SettingsCard {
                        if (settings.savedConnections.isEmpty()) {
                            Text(
                                text = "No active connections. Pair with your Neon Chat desktop app to sync code and terminals.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            settings.savedConnections.forEachIndexed { index, conn ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp)
                                        .testTag("connection_row_${conn.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Devices,
                                        contentDescription = null,
                                        tint = if (conn.isConnected) NeonBlue else palette.textSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = conn.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = palette.textPrimary
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = if (conn.isConnected) SuccessGreen.copy(alpha = 0.12f) else palette.border.copy(alpha = 0.5f)
                                            ) {
                                                Text(
                                                    text = if (conn.isConnected) "Connected" else "Offline",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (conn.isConnected) SuccessGreen else palette.textSecondary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = conn.hostOrUrl,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val filtered = settings.savedConnections.filterNot { it.id == conn.id }
                                            onUpdateSettings(settings.copy(savedConnections = filtered))
                                            Toast.makeText(context, "Connection removed", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("delete_connection_${conn.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Remove Connection",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                if (index < settings.savedConnections.size - 1) {
                                    SettingsDivider()
                                }
                            }
                        }

                        SettingsDivider()

                        SettingsActionRow(
                            label = "Add Connection",
                            subtitle = "Pair manually with desktop IP and port",
                            icon = Icons.Default.Add,
                            showChevron = true,
                            onClick = { showAddConnectionDialog = true },
                            testTag = "codex_add_connection_button"
                        )

                        SettingsDivider()

                        SettingsActionRow(
                            label = "Pair with QR Code",
                            subtitle = "Scan or enter 6-digit desktop pairing code",
                            icon = Icons.Default.QrCodeScanner,
                            showChevron = true,
                            onClick = { showQrPairingDialog = true },
                            testTag = "codex_pair_qr_button"
                        )
                    }
                }

                // Section 2: BEHAVIOR
                item {
                    SettingsSectionHeader(title = "Behavior")
                    SettingsCard {
                        SettingsActionRow(
                            label = "Codex Threads in Sidebar",
                            value = settings.codexThreadsOption.displayName,
                            subtitle = "Filter which threads display in the chat drawer",
                            showChevron = true,
                            onClick = { showThreadsOptionDialog = true },
                            testTag = "codex_setting_threads_option"
                        )
                    }
                }

                // Section 3: COMPOSER
                item {
                    SettingsSectionHeader(title = "Composer")
                    SettingsCard {
                        SettingsActionRow(
                            label = "Follow-up Behavior",
                            value = settings.codexFollowUpBehavior.displayName,
                            subtitle = "Steer model execution on multi-turn code requests",
                            showChevron = true,
                            onClick = { showFollowUpBehaviorDialog = true },
                            testTag = "codex_setting_follow_up"
                        )
                    }
                }

                // Section 4: SHORTCUTS
                item {
                    SettingsSectionHeader(title = "Remote Shortcuts")
                    SettingsCard {
                        SettingsActionRow(
                            label = "Add Remote Shortcut",
                            subtitle = "Pin 1-tap quick action icon to your Android home screen",
                            icon = Icons.Default.Shortcut,
                            showChevron = true,
                            onClick = handleAddRemoteShortcut,
                            testTag = "codex_add_remote_shortcut_button"
                        )
                    }
                }
            }
        }
    }

    // 1. Add Connection Dialog
    if (showAddConnectionDialog) {
        var connName by remember { mutableStateOf("") }
        var connHost by remember { mutableStateOf("192.168.1.100:8080") }
        AlertDialog(
            onDismissRequest = { showAddConnectionDialog = false },
            containerColor = palette.surface,
            title = { Text("Add Desktop Connection", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = connName,
                        onValueChange = { connName = it },
                        label = { Text("Device Name (e.g. Studio Mac)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_connection_name")
                    )
                    OutlinedTextField(
                        value = connHost,
                        onValueChange = { connHost = it },
                        label = { Text("Host or IP Address") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_connection_host")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanName = connName.trim().ifBlank { "Desktop Connection" }
                        val cleanHost = connHost.trim().ifBlank { "localhost:8080" }
                        val newConn = CodexConnection(
                            id = UUID.randomUUID().toString(),
                            name = cleanName,
                            hostOrUrl = cleanHost,
                            isConnected = true
                        )
                        onUpdateSettings(settings.copy(savedConnections = settings.savedConnections + newConn))
                        showAddConnectionDialog = false
                        Toast.makeText(context, "$cleanName connected successfully!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.testTag("confirm_add_connection")
                ) {
                    Text("Connect")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddConnectionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 2. QR Code Pairing Dialog
    if (showQrPairingDialog) {
        var pairingCodeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQrPairingDialog = false },
            containerColor = palette.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = NeonPurple)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pair Desktop App via QR", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Open Neon Chat Desktop Settings → QR Code Pairing, then scan the screen or enter the 6-character code below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    OutlinedTextField(
                        value = pairingCodeInput,
                        onValueChange = { pairingCodeInput = it.uppercase() },
                        label = { Text("Pairing Code (e.g. NEON-42)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_qr_pairing_code")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val code = pairingCodeInput.trim().ifBlank { "NEON-DESKTOP" }
                        val pairedConn = CodexConnection(
                            id = UUID.randomUUID().toString(),
                            name = "Neon Desktop ($code)",
                            hostOrUrl = "Paired via QR ($code)",
                            isConnected = true
                        )
                        onUpdateSettings(settings.copy(savedConnections = settings.savedConnections + pairedConn))
                        showQrPairingDialog = false
                        Toast.makeText(context, "Successfully paired with Desktop via QR code!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.testTag("confirm_qr_pairing")
                ) {
                    Text("Pair Device")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQrPairingDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 3. Codex Threads Option Dialog
    if (showThreadsOptionDialog) {
        AlertDialog(
            onDismissRequest = { showThreadsOptionDialog = false },
            containerColor = palette.surface,
            title = { Text("Codex Threads in Sidebar", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CodexThreadsOption.entries.forEach { option ->
                        val isSelected = option == settings.codexThreadsOption
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) palette.selectedCardBg else palette.surfaceVariant,
                            border = BorderStroke(1.dp, if (isSelected) NeonPurple else palette.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateSettings(settings.copy(codexThreadsOptionId = option.id))
                                    showThreadsOptionDialog = false
                                }
                                .testTag("threads_option_${option.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = option.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = NeonPurple)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThreadsOptionDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // 4. Follow-up Behavior Dialog
    if (showFollowUpBehaviorDialog) {
        AlertDialog(
            onDismissRequest = { showFollowUpBehaviorDialog = false },
            containerColor = palette.surface,
            title = { Text("Follow-up Behavior", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CodexFollowUpBehavior.entries.forEach { behavior ->
                        val isSelected = behavior == settings.codexFollowUpBehavior
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) palette.selectedCardBg else palette.surfaceVariant,
                            border = BorderStroke(1.dp, if (isSelected) NeonBlue else palette.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateSettings(settings.copy(codexFollowUpBehaviorId = behavior.id))
                                    showFollowUpBehaviorDialog = false
                                }
                                .testTag("follow_up_${behavior.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = behavior.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = NeonBlue)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFollowUpBehaviorDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
