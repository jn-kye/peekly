package com.peekly.app.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peekly.app.data.preferences.ThemePreference
import com.peekly.app.ui.designsystem.PeeklyHairlineDivider
import com.peekly.app.ui.designsystem.PeeklyInsetCard
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.designsystem.PeeklyType
import com.peekly.app.ui.designsystem.categoryBlockPalette
import java.time.LocalDate

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PeeklyTheme.colors

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.refreshCalendars(enableIfEmptySelection = true)
        } else {
            viewModel.setCalendarOverlayEnabled(false)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) viewModel.exportBackup(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importBackup(uri) }

    var showApiKeySheet by remember { mutableStateOf(false) }
    var showNameSheet by remember { mutableStateOf(false) }
    var showDeleteAllSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshCalendars()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = PeeklyType.largeTitle,
                color = colors.labelPrimary,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }

        // Appearance
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Appearance",
                    style = PeeklyType.footnote,
                    color = colors.labelSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                PeeklyInsetCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.canvas)
                            .padding(3.dp)
                    ) {
                        ThemePreference.entries.forEach { option ->
                            val selected = uiState.preferences.themePreference == option
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) colors.surface else Color.Transparent)
                                    .clickable { viewModel.setThemePreference(option) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = option.name.lowercase().replaceFirstChar { it.uppercase() },
                                    style = PeeklyType.footnote,
                                    color = if (selected) colors.labelPrimary else colors.labelSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // External Calendars (read-only CalendarProvider overlay)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "External calendars",
                    style = PeeklyType.footnote,
                    color = colors.labelSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                PeeklyInsetCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Show read-only overlay",
                            style = PeeklyType.subheadline,
                            color = colors.labelPrimary
                        )
                        Switch(
                            checked = uiState.preferences.calendarOverlayEnabled && uiState.hasCalendarPermission,
                            onCheckedChange = { enable ->
                                if (enable && !uiState.hasCalendarPermission) {
                                    permissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                                } else {
                                    viewModel.setCalendarOverlayEnabled(enable)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.accentBlue
                            )
                        )
                    }

                    AnimatedVisibility(
                        visible = uiState.preferences.calendarOverlayEnabled && uiState.hasCalendarPermission
                    ) {
                        Column {
                            PeeklyHairlineDivider()
                            if (uiState.availableCalendars.isEmpty()) {
                                Text(
                                    text = "No device calendars found",
                                    style = PeeklyType.subheadline,
                                    color = colors.labelSecondary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                                )
                            } else {
                                uiState.availableCalendars.forEachIndexed { index, cal ->
                                    val isSelected = cal.id in uiState.preferences.selectedCalendarIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.toggleCalendarId(cal.id) }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(cal.colorArgb))
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cal.displayName,
                                                style = PeeklyType.subheadline,
                                                color = colors.labelPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (cal.accountName.isNotBlank()) {
                                                Text(
                                                    text = cal.accountName,
                                                    style = PeeklyType.caption,
                                                    color = colors.labelSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = colors.accentBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (index < uiState.availableCalendars.lastIndex) {
                                        PeeklyHairlineDivider(modifier = Modifier.padding(start = 38.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Reminders & Briefings
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Reminders & briefings",
                    style = PeeklyType.footnote,
                    color = colors.labelSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                PeeklyInsetCard {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Default lead time",
                            style = PeeklyType.subheadline,
                            color = colors.labelPrimary
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0 to "Off", 5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m").forEach { (mins, label) ->
                                val selected = uiState.preferences.defaultReminderOffsetMinutes == mins
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (selected) colors.accentBlueContainer else colors.surfaceSecondary)
                                        .clickable {
                                            if (mins > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                            viewModel.setDefaultReminderOffset(mins)
                                        }
                                        .padding(horizontal = 13.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = PeeklyType.footnote,
                                        color = if (selected) colors.accentBlueOnContainer else colors.labelPrimary
                                    )
                                }
                            }
                        }
                    }
                    PeeklyHairlineDivider(modifier = Modifier.padding(start = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Morning briefing", style = PeeklyType.subheadline, color = colors.labelPrimary)
                            Text("08:00 \u00B7 Default", style = PeeklyType.caption, color = colors.labelSecondary)
                        }
                        Switch(
                            checked = uiState.preferences.morningBriefingEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.setMorningBriefingEnabled(enable)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.accentBlue
                            )
                        )
                    }
                    PeeklyHairlineDivider(modifier = Modifier.padding(start = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Live active block", style = PeeklyType.subheadline, color = colors.labelPrimary)
                            Text("Lock-screen block progress", style = PeeklyType.caption, color = colors.labelSecondary)
                        }
                        Switch(
                            checked = uiState.preferences.liveFocusNotificationEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.setLiveFocusNotificationEnabled(enable)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.accentBlue
                            )
                        )
                    }
                    PeeklyHairlineDivider(modifier = Modifier.padding(start = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Open-gap nudges", style = PeeklyType.subheadline, color = colors.labelPrimary)
                            Text("Midday backlog suggestions", style = PeeklyType.caption, color = colors.labelSecondary)
                        }
                        Switch(
                            checked = uiState.preferences.openGapSuggestionsEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.setOpenGapSuggestionsEnabled(enable)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.accentBlue
                            )
                        )
                    }
                    PeeklyHairlineDivider(modifier = Modifier.padding(start = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Evening check-in", style = PeeklyType.subheadline, color = colors.labelPrimary)
                            Text("20:30 \u00B7 Daily wind-down", style = PeeklyType.caption, color = colors.labelSecondary)
                        }
                        Switch(
                            checked = uiState.preferences.eveningReviewEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.setEveningReviewEnabled(enable)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.accentBlue
                            )
                        )
                    }
                    PeeklyHairlineDivider(modifier = Modifier.padding(start = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                viewModel.previewMorningBriefing()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Preview morning briefing",
                            style = PeeklyType.subheadline,
                            color = colors.accentBlue
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Life Areas
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Life areas",
                    style = PeeklyType.footnote,
                    color = colors.labelSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                PeeklyInsetCard {
                    uiState.categories.forEachIndexed { index, cat ->
                        val palette = categoryBlockPalette(cat.colorArgb, colors.isDark)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(palette.dot)
                            )
                            Text(
                                text = cat.name,
                                style = PeeklyType.subheadline,
                                color = colors.labelPrimary
                            )
                        }
                        if (index < uiState.categories.lastIndex) {
                            PeeklyHairlineDivider(modifier = Modifier.padding(start = 38.dp))
                        }
                    }
                }
            }
        }

        // Profile & Guide
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Guide",
                    style = PeeklyType.footnote,
                    color = colors.labelSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                PeeklyInsetCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showNameSheet = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Your name",
                                style = PeeklyType.subheadline,
                                color = colors.labelPrimary
                            )
                            Text(
                                text = uiState.preferences.userName.ifBlank { "Not set" },
                                style = PeeklyType.caption,
                                color = colors.labelSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    PeeklyHairlineDivider(modifier = Modifier.padding(start = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.replayOnboarding() }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Replay welcome tour",
                            style = PeeklyType.subheadline,
                            color = colors.labelPrimary
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Voice Scheduling & Data Backup
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Voice scheduling",
                    style = PeeklyType.footnote,
                    color = colors.labelSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                PeeklyInsetCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showApiKeySheet = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Gemini 2.5 Flash", style = PeeklyType.subheadline, color = colors.labelPrimary)
                            Text(
                                text = if (uiState.preferences.hasGeminiApiKey) "Key saved · encrypted" else "Offline parser active",
                                style = PeeklyType.caption,
                                color = colors.labelSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Data backup",
                    style = PeeklyType.footnote,
                    color = colors.labelSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                PeeklyInsetCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { exportLauncher.launch("peekly-backup-${LocalDate.now()}.json") }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Export JSON backup", style = PeeklyType.subheadline, color = colors.labelPrimary)
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    PeeklyHairlineDivider(modifier = Modifier.padding(start = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { importLauncher.launch(arrayOf("application/json", "*/*")) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Import JSON backup", style = PeeklyType.subheadline, color = colors.labelPrimary)
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                uiState.statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = PeeklyType.footnote,
                        color = colors.accentBlue,
                        modifier = Modifier
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .clickable { viewModel.clearStatusMessage() }
                    )
                }
            }
        }

        // Standalone destructive action card separated from Export/Import
        item {
            PeeklyInsetCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDeleteAllSheet = true }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Delete all data",
                        style = PeeklyType.subheadline.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.semanticRed
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (showApiKeySheet) {
        GeminiApiKeySheet(
            hasKey = uiState.preferences.hasGeminiApiKey,
            onSave = { key ->
                viewModel.saveGeminiApiKey(key)
                showApiKeySheet = false
            },
            onClear = {
                viewModel.clearGeminiApiKey()
                showApiKeySheet = false
            },
            onDismiss = { showApiKeySheet = false }
        )
    }

    if (showNameSheet) {
        UserNameSheet(
            currentName = uiState.preferences.userName,
            onSave = { name ->
                viewModel.setUserName(name)
                showNameSheet = false
            },
            onDismiss = { showNameSheet = false }
        )
    }

    if (showDeleteAllSheet) {
        DeleteAllDataSheet(
            isDeleting = uiState.isDeletingAllData,
            onConfirmDelete = {
                viewModel.deleteAllData {
                    showDeleteAllSheet = false
                }
            },
            onDismiss = {
                if (!uiState.isDeletingAllData) {
                    showDeleteAllSheet = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeleteAllDataSheet(
    isDeleting: Boolean,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PeeklyTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Delete all data?",
                style = PeeklyType.title3,
                color = colors.labelPrimary
            )
            Text(
                text = "This permanently deletes all tasks, events, goals, your name, saved API key, and settings. This can\u2019t be undone.",
                style = PeeklyType.subheadline,
                color = colors.labelSecondary
            )
            Button(
                onClick = onConfirmDelete,
                enabled = !isDeleting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.semanticRed,
                    contentColor = Color.White,
                    disabledContainerColor = colors.semanticRed.copy(alpha = 0.5f),
                    disabledContentColor = Color.White.copy(alpha = 0.8f)
                )
            ) {
                Text(
                    text = if (isDeleting) "Deleting\u2026" else "Delete everything",
                    style = PeeklyType.headline
                )
            }
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "Cancel",
                    style = PeeklyType.footnote,
                    color = colors.labelSecondary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserNameSheet(
    currentName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PeeklyTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nameDraft by remember(currentName) { mutableStateOf(currentName) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Your name", style = PeeklyType.title3, color = colors.labelPrimary)
            Text(
                text = "Used for your morning, afternoon, and evening greeting.",
                style = PeeklyType.subheadline,
                color = colors.labelSecondary
            )
            OutlinedTextField(
                value = nameDraft,
                onValueChange = { nameDraft = it },
                placeholder = { Text("First name", style = PeeklyType.subheadline, color = colors.labelSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accentBlue,
                    unfocusedBorderColor = colors.separator
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSave(nameDraft) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentBlue,
                    contentColor = if (colors.isDark) Color(0xFF00244D) else Color.White
                )
            ) {
                Text("Save", style = PeeklyType.headline)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GeminiApiKeySheet(
    hasKey: Boolean,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PeeklyTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var keyDraft by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Gemini API key", style = PeeklyType.title3, color = colors.labelPrimary)
            Text(
                text = "Stored encrypted on your device. Leave empty to use offline parsing.",
                style = PeeklyType.subheadline,
                color = colors.labelSecondary
            )
            OutlinedTextField(
                value = keyDraft,
                onValueChange = { keyDraft = it },
                placeholder = { Text("Paste Google AI Studio key", style = PeeklyType.subheadline, color = colors.labelSecondary) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accentBlue,
                    unfocusedBorderColor = colors.separator
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSave(keyDraft) },
                enabled = keyDraft.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentBlue,
                    contentColor = if (colors.isDark) Color(0xFF00244D) else Color.White
                )
            ) {
                Text("Save key", style = PeeklyType.headline)
            }
            if (hasKey) {
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Remove saved key", style = PeeklyType.footnote, color = colors.semanticRed)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
