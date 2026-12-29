package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.SUPPORTED_GEMINI_MODELS
import com.example.data.ExportFormat
import com.example.model.AiModelMode
import com.example.ui.components.LuminaSparkBadge
import com.example.ui.theme.LuminaViolet

@Composable
fun SettingsScreen(
    isDarkTheme: Boolean,
    userName: String,
    userBio: String,
    userEmail: String = "",
    isGuestMode: Boolean = false,
    selectedModelMode: AiModelMode,
    webSearchEnabled: Boolean,
    autoSpeakReplies: Boolean,
    replyVoiceToSpoken: Boolean,
    saveHistoryEnabled: Boolean = true,
    cloudSyncEnabled: Boolean = true,
    mediaCacheBytes: Long = 0L,
    savedChatsCount: Int,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onSelectModelMode: (AiModelMode) -> Unit,
    onToggleWebSearch: () -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleReplyVoiceToSpoken: (Boolean) -> Unit,
    onToggleSaveHistory: (Boolean) -> Unit = {},
    onToggleCloudSync: (Boolean) -> Unit = {},
    onExportAll: (ExportFormat) -> Unit = {},
    onClearMediaCache: () -> Unit = {},
    onOpenMemoryManager: () -> Unit = {},
    onOpenExportCenter: () -> Unit = {},
    onClearAllHistory: () -> Unit,
    onDeleteCloudData: () -> Unit = {},
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showDeleteCloudDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    if (showEditProfileDialog) {
        var nameDraft by remember(userName) { mutableStateOf(userName) }
        var bioDraft by remember(userBio) { mutableStateOf(userBio) }
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it.take(40) },
                        label = { Text("Display name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )
                    OutlinedTextField(
                        value = bioDraft,
                        onValueChange = { bioDraft = it.take(80) },
                        label = { Text("Status / bio") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_bio_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(nameDraft.trim().ifBlank { "Lumina Explorer" }, bioDraft.trim())
                        showEditProfileDialog = false
                    },
                    modifier = Modifier.testTag("save_profile_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text(stringResource(R.string.history_cancel))
                }
            }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Export All Conversations") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Choose a format for exporting $savedChatsCount conversation(s).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExportFormat.entries.forEach { format ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onExportAll(format)
                                    showExportDialog = false
                                }
                                .testTag("settings_export_${format.extension}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FileDownload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = format.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text(stringResource(R.string.history_cancel))
                }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.history_clear_confirm_title)) },
            text = {
                Text("This removes all locally stored conversations, attached media files, and synced cloud chats.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllHistory()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.history_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.history_cancel))
                }
            }
        )
    }

    if (showDeleteCloudDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteCloudDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete Cloud Account Data?") },
            text = {
                Text("This permanently erases your synced profile and all cloud-backed conversations for this Google account.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCloudData()
                        showDeleteCloudDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Erase Cloud Data")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteCloudDialog = false }) {
                    Text(stringResource(R.string.history_cancel))
                }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(if (isGuestMode) "Exit Guest Mode?" else "Sign Out?") },
            text = {
                Text(
                    if (isGuestMode) {
                        "Sign in with Google to enable cloud sync and backup across devices."
                    } else {
                        "You can sign back in anytime with your Google account."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    }
                ) {
                    Text(if (isGuestMode) "Sign In" else "Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.history_cancel))
                }
            }
        )
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val cacheLabel = remember(mediaCacheBytes) { formatBytes(mediaCacheBytes) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column {
                Text(
                    text = "Settings & Profile",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Personalize Lumina AI, account, voice & privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // User Profile Banner Card
            val initials = remember(userName) {
                userName.trim().split(Regex("\\s+"))
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercase() }
                    .ifBlank { "LA" }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.16f),
                                secondary.copy(alpha = 0.14f),
                                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            colors = listOf(primary.copy(alpha = 0.4f), secondary.copy(alpha = 0.25f))
                        ),
                        RoundedCornerShape(24.dp)
                    )
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(primary, secondary, LuminaViolet))
                            )
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = primary
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userName.ifBlank { "Lumina Explorer" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = userBio.ifBlank { userEmail.ifBlank { "Personal AI Workspace" } },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        ) {
                            Text(
                                text = "$savedChatsCount saved chats · ${selectedModelMode.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { showEditProfileDialog = true },
                        modifier = Modifier.testTag("edit_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit profile",
                            tint = primary
                        )
                    }
                }
            }

            // Account Card
            SettingsSectionCard(title = "Account") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGuestMode) stringResource(R.string.auth_guest_badge) else "Google Account",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isGuestMode) {
                                stringResource(R.string.auth_guest_upgrade_hint)
                            } else {
                                userEmail.ifBlank { "Signed in securely" }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showSignOutDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_sign_out_button")
                    ) {
                        Icon(
                            imageVector = if (isGuestMode) Icons.AutoMirrored.Rounded.Login else Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isGuestMode) "Sign In" else "Sign Out")
                    }
                }
            }

            // Appearance
            SettingsSectionCard(title = "Appearance") {
                SettingsToggleRow(
                    icon = if (isDarkTheme) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                    title = "Dark Mode",
                    subtitle = if (isDarkTheme) "Obsidian aurora dark theme" else "Editorial light glass theme",
                    checked = isDarkTheme,
                    onCheckedChange = { onToggleTheme() },
                    testTag = "settings_dark_mode_switch"
                )
            }

            // AI Intelligence Defaults
            SettingsSectionCard(title = "Intelligence & Search") {
                AiModelMode.entries.forEachIndexed { idx, mode ->
                    val isSelected = mode == selectedModelMode
                    val icon = when (mode) {
                        AiModelMode.FAST -> Icons.Rounded.Speed
                        AiModelMode.BALANCED -> Icons.Rounded.AutoAwesome
                        AiModelMode.DEEP -> Icons.Rounded.Psychology
                        AiModelMode.AGENT -> Icons.Rounded.SmartToy
                        AiModelMode.RESEARCH -> Icons.Rounded.TravelExplore
                        AiModelMode.LEARNING -> Icons.Rounded.School
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectModelMode(mode) }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("settings_mode_${mode.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = mode.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = primary
                            )
                        }
                    }
                    if (idx < AiModelMode.entries.lastIndex) SettingsDivider()
                }
                SettingsDivider()
                SettingsToggleRow(
                    icon = Icons.Rounded.Language,
                    title = "Live Google Search",
                    subtitle = "Ground chat answers with up-to-date web sources",
                    checked = webSearchEnabled,
                    onCheckedChange = { onToggleWebSearch() },
                    testTag = "settings_web_search_switch"
                )
            }

            // Voice Settings
            SettingsSectionCard(title = "Voice & Audio") {
                SettingsToggleRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = "Voice-to-Voice Replies",
                    subtitle = "Speak replies aloud when you ask with your mic",
                    checked = replyVoiceToSpoken,
                    onCheckedChange = onToggleReplyVoiceToSpoken,
                    testTag = "settings_spoken_reply_switch"
                )
                SettingsDivider()
                SettingsToggleRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = "Auto-Speak Every Reply",
                    subtitle = "Automatically read all AI responses aloud",
                    checked = autoSpeakReplies,
                    onCheckedChange = onToggleAutoSpeak,
                    testTag = "settings_auto_speak_switch"
                )
            }

            // Personal AI Workspace Shortcuts
            SettingsSectionCard(title = "Memory & Export Center") {
                SettingsActionRow(
                    icon = Icons.Rounded.Memory,
                    title = "AI Memory Manager",
                    subtitle = "View, add, edit, or delete saved personal preferences",
                    tint = primary,
                    onClick = onOpenMemoryManager,
                    testTag = "settings_open_memory_manager"
                )
                SettingsDivider()
                SettingsActionRow(
                    icon = Icons.Rounded.FolderCopy,
                    title = "AI Export Center",
                    subtitle = "Export conversations, websites, app code & Studio outputs",
                    tint = secondary,
                    onClick = onOpenExportCenter,
                    testTag = "settings_open_export_center"
                )
            }

            // Privacy & Data Controls
            SettingsSectionCard(title = "Privacy & Data") {
                SettingsToggleRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = "Save Chat History",
                    subtitle = if (saveHistoryEnabled) {
                        "Conversations are saved for future reference"
                    } else {
                        "Private mode active — new chats are not saved"
                    },
                    checked = saveHistoryEnabled,
                    onCheckedChange = onToggleSaveHistory,
                    testTag = "settings_save_history_switch"
                )
                SettingsDivider()
                SettingsToggleRow(
                    icon = if (!isGuestMode && cloudSyncEnabled && saveHistoryEnabled) Icons.Outlined.CloudSync else Icons.Outlined.CloudOff,
                    title = "Cloud Sync",
                    subtitle = if (isGuestMode) {
                        "Sign in with Google to enable cloud sync"
                    } else if (!saveHistoryEnabled) {
                        "Paused while Save Chat History is off"
                    } else if (cloudSyncEnabled) {
                        "Backing up chats privately to your Google account"
                    } else {
                        "Keeping new chats strictly on this device"
                    },
                    checked = !isGuestMode && cloudSyncEnabled && saveHistoryEnabled,
                    enabled = !isGuestMode && saveHistoryEnabled,
                    onCheckedChange = onToggleCloudSync,
                    testTag = "settings_cloud_sync_switch"
                )
                SettingsDivider()
                SettingsActionRow(
                    icon = Icons.Outlined.FileDownload,
                    title = "Export All Conversations",
                    subtitle = "Download or share $savedChatsCount chat(s) as Markdown, JSON, or TXT",
                    tint = primary,
                    enabled = savedChatsCount > 0,
                    onClick = { showExportDialog = true },
                    testTag = "settings_export_all_button"
                )
                SettingsDivider()
                SettingsActionRow(
                    icon = Icons.Outlined.CleaningServices,
                    title = "Clear Cached Media",
                    subtitle = "$cacheLabel used by generated images, voice cache & exports",
                    tint = primary,
                    onClick = onClearMediaCache,
                    testTag = "settings_clear_cache_button"
                )
                SettingsDivider()
                SettingsActionRow(
                    icon = Icons.Outlined.DeleteOutline,
                    title = "Clear All Chat History",
                    subtitle = "$savedChatsCount conversation(s) stored locally & synced",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = { showClearDialog = true },
                    testTag = "settings_clear_history_button"
                )
                SettingsDivider()
                SettingsActionRow(
                    icon = Icons.Outlined.DeleteForever,
                    title = "Delete Cloud Account Data",
                    subtitle = if (isGuestMode) {
                        "Available when signed in with Google"
                    } else {
                        "Permanently erase your cloud profile and synced chats"
                    },
                    tint = MaterialTheme.colorScheme.error,
                    enabled = !isGuestMode,
                    onClick = { showDeleteCloudDialog = true },
                    testTag = "settings_delete_cloud_data_button"
                )
            }

            // Transparent Supported Gemini Models
            SettingsSectionCard(title = "Supported Gemini Models") {
                SUPPORTED_GEMINI_MODELS.forEachIndexed { idx, model ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "${model.displayName} · ${model.id}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = model.capability,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (idx < SUPPORTED_GEMINI_MODELS.lastIndex) SettingsDivider()
                }
            }

            // About Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        RoundedCornerShape(22.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    LuminaSparkBadge(size = 44.dp)
                    Column {
                        Text(
                            text = "Lumina AI · Production",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Protected by Google Sign-In, App Check, isolated cloud rules, and local-only backups disabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 6.dp)
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    RoundedCornerShape(22.dp)
                )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "0 KB"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(java.util.Locale.US, "%.1f MB", bytes.toDouble() / (1024.0 * 1024.0))
}
