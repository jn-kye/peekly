package com.peekly.app.ui.voice

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peekly.app.domain.model.Category
import com.peekly.app.ui.designsystem.PeeklyTheme
import com.peekly.app.ui.designsystem.PeeklyType
import com.peekly.app.ui.designsystem.categoryBlockPalette
import com.peekly.app.ui.designsystem.tabular
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceScheduleSheet(
    onCommitted: (Int) -> Unit,
    onDismiss: () -> Unit,
    viewModel: VoiceScheduleViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PeeklyTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE d") }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                viewModel.organize(spoken)
            }
        }
    }

    fun launchSpeechInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "What do you want to plan?")
        }
        runCatching { speechLauncher.launch(intent) }.onFailure {
            viewModel.showError("Speech input isn’t available on this device — type below instead.")
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            viewModel.reset()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Voice & quick add",
                    style = PeeklyType.title3,
                    color = colors.labelPrimary
                )
                val badgeLabel = uiState.sourceLabel
                    ?: if (uiState.hasGeminiKey) "Gemini" else "Offline"
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceSecondary)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeLabel,
                        style = PeeklyType.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.labelSecondary
                    )
                }
            }

            // Input row with built-in speech trigger button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.inputText,
                    onValueChange = viewModel::updateInput,
                    placeholder = {
                        Text(
                            text = "e.g., Study calculus tomorrow at 2pm",
                            style = PeeklyType.subheadline,
                            color = colors.labelSecondary
                        )
                    },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accentBlue,
                        unfocusedBorderColor = colors.separator,
                        focusedTextColor = colors.labelPrimary,
                        unfocusedTextColor = colors.labelPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.accentBlueContainer)
                        .clickable { launchSpeechInput() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Speak task",
                        tint = colors.accentBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            uiState.errorMessage?.let { msg ->
                Text(
                    text = msg,
                    style = PeeklyType.footnote,
                    color = colors.semanticRedText
                )
            }

            Button(
                onClick = { viewModel.organize() },
                enabled = uiState.inputText.isNotBlank() && !uiState.isProcessing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.surfaceSecondary,
                    contentColor = colors.accentBlueOnContainer
                )
            ) {
                if (uiState.isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.accentBlue
                    )
                } else {
                    Text("Organize", style = PeeklyType.footnote.copy(fontWeight = FontWeight.Bold))
                }
            }

            // Editable confirmation cards
            if (uiState.suggestions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    uiState.suggestions.forEach { item ->
                        EditableVoiceCard(
                            item = item,
                            categories = uiState.categories,
                            today = today,
                            dateFormatter = dateFormatter,
                            timeFormatter = timeFormatter,
                            onChange = { transform -> viewModel.updateItem(item.localId, transform) },
                            onRemove = { viewModel.removeItem(item.localId) }
                        )
                    }
                }

                Button(
                    onClick = { viewModel.commitAll(onCommitted) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentBlue,
                        contentColor = if (colors.isDark) Color(0xFF00244D) else Color.White
                    )
                ) {
                    val count = uiState.suggestions.size
                    Text(
                        text = if (count == 1) "Add to Peekly" else "Add $count to Peekly",
                        style = PeeklyType.headline
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun EditableVoiceCard(
    item: EditableVoiceItem,
    categories: List<Category>,
    today: LocalDate,
    dateFormatter: DateTimeFormatter,
    timeFormatter: DateTimeFormatter,
    onChange: ((EditableVoiceItem) -> EditableVoiceItem) -> Unit,
    onRemove: () -> Unit
) {
    val colors = PeeklyTheme.colors
    val currentCat = categories.firstOrNull { it.id == item.categoryId } ?: categories.firstOrNull()
    val palette = categoryBlockPalette(currentCat?.colorArgb ?: 0xFF8E8E93L, colors.isDark)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.canvas)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(palette.dot)
                    .clickable {
                        if (categories.isNotEmpty()) {
                            val idx = categories.indexOfFirst { it.id == item.categoryId }
                            val next = categories[(idx + 1) % categories.size]
                            onChange { it.copy(categoryId = next.id) }
                        }
                    }
            )
            OutlinedTextField(
                value = item.title,
                onValueChange = { text -> onChange { it.copy(title = text) } },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surface,
                    unfocusedContainerColor = colors.surface,
                    focusedBorderColor = colors.accentBlue,
                    unfocusedBorderColor = colors.separator
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove",
                    tint = colors.labelSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VoiceDateChip("Backlog", item.date == null) {
                onChange { it.copy(date = null, startTime = null, durationMinutes = null) }
            }
            VoiceDateChip("Today", item.date == today) {
                onChange { it.copy(date = today) }
            }
            VoiceDateChip("Tomorrow", item.date == today.plusDays(1)) {
                onChange { it.copy(date = today.plusDays(1)) }
            }
            if (item.date != null && item.date != today && item.date != today.plusDays(1)) {
                VoiceDateChip(item.date.format(dateFormatter), true) {}
            }
            if (item.startTime != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.container)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    val dur = item.durationMinutes ?: 60
                    Text(
                        text = "${item.startTime.format(timeFormatter)} · ${dur}m",
                        style = PeeklyType.caption.tabular().copy(fontWeight = FontWeight.SemiBold),
                        color = palette.title
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceDateChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = PeeklyTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) colors.accentBlueContainer else colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = PeeklyType.caption.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) colors.accentBlueOnContainer else colors.labelSecondary
        )
    }
}
