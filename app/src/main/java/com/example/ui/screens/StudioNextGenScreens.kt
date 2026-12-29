package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ConversationExporter
import com.example.data.OfficeFileGenerator
import com.example.model.AgentStepStatus
import com.example.model.AssistantTask
import com.example.model.CanvasMode
import com.example.model.GeneratedFileFormat
import com.example.model.StudioTool
import com.example.model.StudioUiState
import com.example.model.TaskPriority
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FormattedMarkdownText
import com.example.ui.components.ThinkingPulseIndicator
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
internal fun AgentModeWorkspace(
    input: String,
    uiState: StudioUiState,
    onBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onCreatePlan: () -> Unit,
    onApproveAndRun: () -> Unit,
    onCancelPlan: () -> Unit,
    onContinueInChat: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val isLoading = uiState is StudioUiState.Loading
    val planState = (uiState as? StudioUiState.AgentPlanState)?.plan

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("agent_workspace")
    ) {
        WorkspaceTopBar(
            title = StudioTool.AGENT.title,
            subtitle = StudioTool.AGENT.subtitle,
            backTag = "agent_back_button",
            onBack = onBack
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    label = { Text(StudioTool.AGENT.inputLabel) },
                    placeholder = { Text(StudioTool.AGENT.inputPlaceholder) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("agent_goal_input")
                )

                Button(
                    onClick = onCreatePlan,
                    enabled = !isLoading && (planState?.isRunning != true) && input.isNotBlank(),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("agent_plan_button")
                ) {
                    Icon(Icons.Rounded.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.agent_create_plan))
                }

                when (uiState) {
                    StudioUiState.Loading -> {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(22.dp)) {
                                ThinkingPulseIndicator(label = stringResource(R.string.agent_planning_status))
                            }
                        }
                    }

                    is StudioUiState.AgentPlanState -> {
                        val plan = uiState.plan
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.agent_plan_summary_label).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = plan.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                if (plan.awaitingApproval && !plan.isRunning) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.agent_approval_prompt),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = onCancelPlan,
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("agent_cancel_plan_button")
                                                ) {
                                                    Text(stringResource(R.string.agent_cancel_plan))
                                                }
                                                Button(
                                                    onClick = onApproveAndRun,
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier
                                                        .weight(1.3f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("agent_approve_run_button")
                                                ) {
                                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(stringResource(R.string.agent_approve_run))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        plan.steps.forEach { step ->
                            val statusColor = when (step.status) {
                                AgentStepStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                                AgentStepStatus.RUNNING -> MaterialTheme.colorScheme.primary
                                AgentStepStatus.DONE -> MaterialTheme.colorScheme.tertiary
                                AgentStepStatus.FAILED -> MaterialTheme.colorScheme.error
                            }
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (step.status == AgentStepStatus.RUNNING) 1.5.dp else 1.dp,
                                        color = if (step.status == AgentStepStatus.RUNNING) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .semantics {
                                        stateDescription = "${step.title}: ${step.status.name.lowercase()}"
                                    }
                                    .testTag("agent_step_${step.stepNumber}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(statusColor.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            when (step.status) {
                                                AgentStepStatus.RUNNING -> CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = statusColor
                                                )
                                                AgentStepStatus.DONE -> Icon(
                                                    Icons.Rounded.CheckCircle,
                                                    contentDescription = "Done",
                                                    tint = statusColor,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                AgentStepStatus.FAILED -> Icon(
                                                    Icons.Rounded.ErrorOutline,
                                                    contentDescription = "Failed",
                                                    tint = statusColor,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                AgentStepStatus.PENDING -> Text(
                                                    text = "${step.stepNumber}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = statusColor
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = step.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = step.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = statusColor.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = step.status.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (step.output.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Box(modifier = Modifier.padding(12.dp)) {
                                                FormattedMarkdownText(content = step.output)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (plan.finalDeliverable.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                                    .semantics { liveRegion = LiveRegionMode.Polite }
                                    .testTag("agent_final_deliverable")
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.agent_final_deliverable_label).uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    FormattedMarkdownText(content = plan.finalDeliverable)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { copyToClipboard(context, plan.finalDeliverable) },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.chat_copy))
                                        }
                                        Button(
                                            onClick = { onContinueInChat("AI Agent Goal: ${plan.goal}", plan.finalDeliverable) },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.studio_continue_chat))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is StudioUiState.Error -> {
                        ErrorBanner(
                            message = uiState.message,
                            onRetry = onCreatePlan
                        )
                    }

                    else -> Unit
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun CanvasWorkspace(
    input: String,
    uiState: StudioUiState,
    onBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onGenerateDraft: () -> Unit,
    onUpdateContent: (String, Boolean) -> Unit,
    onChangeMode: (CanvasMode) -> Unit,
    onTransform: (String) -> Unit,
    onUndo: () -> Unit,
    onNewDraft: () -> Unit,
    onContinueInChat: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val canvasState = uiState as? StudioUiState.CanvasState
    val isLoading = uiState is StudioUiState.Loading
    var customInstruction by remember { mutableStateOf("") }
    var selectedModeLocal by remember { mutableStateOf(CanvasMode.DOCUMENT) }
    val activeMode = canvasState?.mode ?: selectedModeLocal

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("canvas_workspace")
    ) {
        WorkspaceTopBar(
            title = StudioTool.CANVAS.title,
            subtitle = StudioTool.CANVAS.subtitle,
            backTag = "canvas_back_button",
            onBack = onBack,
            trailingContent = {
                if (canvasState != null) {
                    IconButton(
                        onClick = onUndo,
                        enabled = canvasState.history.isNotEmpty() && !isLoading,
                        modifier = Modifier.testTag("canvas_undo_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = stringResource(R.string.canvas_undo),
                            tint = if (canvasState.history.isNotEmpty()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            }
                        )
                    }
                }
            }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CanvasMode.entries.forEach { mode ->
                        FilterChip(
                            selected = activeMode == mode,
                            onClick = {
                                selectedModeLocal = mode
                                onChangeMode(mode)
                            },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("canvas_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                if (canvasState == null) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = onInputChange,
                        label = { Text(StudioTool.CANVAS.inputLabel) },
                        placeholder = { Text(StudioTool.CANVAS.inputPlaceholder) },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("canvas_prompt_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onUpdateContent("", false)
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("canvas_blank_button")
                        ) {
                            Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.canvas_blank_doc))
                        }
                        Button(
                            onClick = onGenerateDraft,
                            enabled = !isLoading && input.isNotBlank(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 50.dp)
                                .testTag("canvas_generate_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.canvas_generate_draft))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = canvasState.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onNewDraft,
                            modifier = Modifier.testTag("canvas_new_draft_button")
                        ) {
                            Text(stringResource(R.string.canvas_new_draft))
                        }
                    }

                    OutlinedTextField(
                        value = canvasState.content,
                        onValueChange = { updated -> onUpdateContent(updated, false) },
                        label = { Text("${canvasState.mode.label} Editor") },
                        minLines = 10,
                        maxLines = 22,
                        textStyle = if (canvasState.mode == CanvasMode.CODE) {
                            MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                        } else {
                            MaterialTheme.typography.bodyMedium
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("canvas_editor_field")
                    )

                    val quickTransforms = if (canvasState.mode == CanvasMode.CODE) {
                        listOf("Fix Bugs", "Add Comments", "Refactor", "Optimize")
                    } else {
                        listOf("Polish", "Shorten", "Expand", "Add Action Items")
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickTransforms.forEach { label ->
                            FilterChip(
                                selected = false,
                                enabled = !isLoading && canvasState.content.isNotBlank(),
                                onClick = { onTransform(label) },
                                label = { Text(label) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                modifier = Modifier.testTag("canvas_transform_${label.lowercase().replace(' ', '_')}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customInstruction,
                            onValueChange = { customInstruction = it },
                            placeholder = { Text(stringResource(R.string.canvas_custom_edit_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("canvas_custom_edit_input")
                        )
                        Button(
                            onClick = {
                                val cmd = customInstruction.trim()
                                if (cmd.isNotEmpty()) {
                                    customInstruction = ""
                                    onTransform(cmd)
                                }
                            },
                            enabled = !isLoading && customInstruction.isNotBlank() && canvasState.content.isNotBlank(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("canvas_apply_edit_button")
                        ) {
                            Text(stringResource(R.string.canvas_apply))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { copyToClipboard(context, canvasState.content) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.chat_copy))
                        }
                        OutlinedButton(
                            onClick = {
                                ConversationExporter.writeRawAndShare(
                                    context = context,
                                    fileBaseName = canvasState.title,
                                    content = canvasState.content,
                                    extension = if (canvasState.mode == CanvasMode.CODE) "txt" else "md",
                                    mimeType = "text/plain",
                                    chooserTitle = "Export Canvas"
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("canvas_export_button")
                        ) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.canvas_export))
                        }
                    }

                    Button(
                        onClick = {
                            onContinueInChat("Canvas (${canvasState.mode.label}): ${canvasState.title}", canvasState.content)
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.studio_continue_chat))
                    }
                }

                when (uiState) {
                    StudioUiState.Loading -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(20.dp)) {
                                ThinkingPulseIndicator(label = stringResource(R.string.studio_generating))
                            }
                        }
                    }
                    is StudioUiState.Error -> {
                        ErrorBanner(
                            message = uiState.message,
                            onRetry = {
                                if (canvasState == null) onGenerateDraft() else onNewDraft()
                            }
                        )
                    }
                    else -> Unit
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun FileCreatorWorkspace(
    input: String,
    selectedFormatId: String,
    uiState: StudioUiState,
    onBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onSelectFormat: (GeneratedFileFormat) -> Unit,
    onGenerateFile: () -> Unit,
    onResetResult: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val isLoading = uiState is StudioUiState.Loading
    val selectedFormat = GeneratedFileFormat.entries.firstOrNull {
        it.extension.equals(selectedFormatId, ignoreCase = true)
    } ?: GeneratedFileFormat.PDF

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("file_creator_workspace")
    ) {
        WorkspaceTopBar(
            title = StudioTool.FILE_CREATOR.title,
            subtitle = StudioTool.FILE_CREATOR.subtitle,
            backTag = "file_creator_back_button",
            onBack = onBack
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.file_creator_format_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GeneratedFileFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = fmt == selectedFormat,
                            onClick = { onSelectFormat(fmt) },
                            label = { Text(fmt.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("file_format_${fmt.extension}")
                        )
                    }
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    label = { Text(StudioTool.FILE_CREATOR.inputLabel) },
                    placeholder = { Text(StudioTool.FILE_CREATOR.inputPlaceholder) },
                    minLines = 3,
                    maxLines = 7,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("file_creator_input")
                )

                Button(
                    onClick = onGenerateFile,
                    enabled = !isLoading && input.isNotBlank(),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("file_creator_generate_button")
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (isLoading) stringResource(R.string.studio_generating)
                        else "Create ${selectedFormat.extension.uppercase()} File"
                    )
                }

                when (uiState) {
                    StudioUiState.Loading -> {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(22.dp)) {
                                ThinkingPulseIndicator(label = "Generating ${selectedFormat.extension.uppercase()} file…")
                            }
                        }
                    }

                    is StudioUiState.FileCreatorSuccess -> {
                        val artifact = uiState.artifact
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                                .semantics { liveRegion = LiveRegionMode.Polite }
                                .testTag("generated_file_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = artifact.format.extension.uppercase(),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = artifact.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${artifact.format.label} · ${formatStudioBytes(artifact.sizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (artifact.summary.isNotBlank()) {
                                    Text(
                                        text = artifact.summary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onResetResult,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text(stringResource(R.string.file_creator_another))
                                    }
                                    Button(
                                        onClick = {
                                            val ok = OfficeFileGenerator.shareGeneratedFile(context, artifact)
                                            if (!ok) {
                                                Toast.makeText(context, "Unable to open share sheet for this file.", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .heightIn(min = 48.dp)
                                            .testTag("file_creator_share_button")
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.file_creator_open_share))
                                    }
                                }
                            }
                        }
                    }

                    is StudioUiState.Error -> {
                        ErrorBanner(message = uiState.message, onRetry = onGenerateFile)
                    }

                    else -> Unit
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun PersonalAssistantWorkspace(
    input: String,
    tasks: List<AssistantTask>,
    uiState: StudioUiState,
    onBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onPlanWithAi: () -> Unit,
    onAddTask: (String, String, String, TaskPriority) -> Unit,
    onToggleTask: (String, Boolean) -> Unit,
    onDeleteTask: (String) -> Unit,
    onClearCompleted: () -> Unit,
    modifier: Modifier = Modifier,
    onAddTaskWithNotification: ((String, String, String, TaskPriority, Boolean) -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val isLoading = uiState is StudioUiState.Loading
    var showCompletedTab by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var draftTitle by remember { mutableStateOf("") }
    var draftNotes by remember { mutableStateOf("") }
    var draftDue by remember { mutableStateOf("In 1 hour") }
    var draftPriority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var scheduleNotify by remember { mutableStateOf(true) }

    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val notifyDeniedHint = stringResource(R.string.assistant_notify_denied_hint)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (!granted) {
            Toast.makeText(
                context,
                notifyDeniedHint,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun saveDraftTask() {
        if (draftTitle.isBlank()) return
        if (scheduleNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (onAddTaskWithNotification != null) {
            onAddTaskWithNotification(draftTitle, draftNotes, draftDue, draftPriority, scheduleNotify)
        } else {
            onAddTask(draftTitle, draftNotes, draftDue, draftPriority)
        }
        draftTitle = ""
        draftNotes = ""
        draftDue = "In 1 hour"
        draftPriority = TaskPriority.MEDIUM
        scheduleNotify = true
        showAddDialog = false
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.assistant_add_task_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        label = { Text(stringResource(R.string.assistant_task_title_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assistant_dialog_title_input")
                    )
                    OutlinedTextField(
                        value = draftDue,
                        onValueChange = { draftDue = it },
                        label = { Text(stringResource(R.string.assistant_task_due_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("In 15 min", "In 1 hour", "Tomorrow 9 AM").forEach { preset ->
                            FilterChip(
                                selected = draftDue.equals(preset, ignoreCase = true),
                                onClick = { draftDue = preset },
                                label = { Text(preset) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draftNotes,
                        onValueChange = { draftNotes = it },
                        label = { Text(stringResource(R.string.assistant_task_notes_label)) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TaskPriority.entries.forEach { priority ->
                            FilterChip(
                                selected = draftPriority == priority,
                                onClick = { draftPriority = priority },
                                label = { Text(priority.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.assistant_notify_toggle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Switch(
                            checked = scheduleNotify,
                            onCheckedChange = { checked ->
                                scheduleNotify = checked
                                if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier.testTag("assistant_notify_switch")
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { saveDraftTask() },
                    modifier = Modifier.testTag("assistant_dialog_save_button")
                ) {
                    Text(stringResource(R.string.chat_rename_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(stringResource(R.string.history_cancel))
                }
            }
        )
    }

    val visibleTasks = remember(tasks, showCompletedTab) {
        tasks.filter { it.completed == showCompletedTab }
    }
    val completedCount = remember(tasks) { tasks.count { it.completed } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("personal_assistant_workspace")
    ) {
        WorkspaceTopBar(
            title = StudioTool.ASSISTANT.title,
            subtitle = StudioTool.ASSISTANT.subtitle,
            backTag = "assistant_back_button",
            onBack = onBack,
            trailingContent = {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("assistant_add_task_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddTask,
                        contentDescription = stringResource(R.string.assistant_add_task_title),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = onInputChange,
                            label = { Text(StudioTool.ASSISTANT.inputLabel) },
                            placeholder = { Text(StudioTool.ASSISTANT.inputPlaceholder) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("assistant_ai_plan_input")
                        )
                        Button(
                            onClick = onPlanWithAi,
                            enabled = !isLoading && input.isNotBlank(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("assistant_ai_plan_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isLoading) stringResource(R.string.studio_generating) else StudioTool.ASSISTANT.actionLabel)
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.assistant_notify_permission_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = stringResource(R.string.assistant_notify_permission_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            TextButton(
                                onClick = {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier.testTag("assistant_allow_notifications_button")
                            ) {
                                Text(stringResource(R.string.assistant_notify_allow))
                            }
                        }
                    }
                }

                if (uiState is StudioUiState.Error) {
                    ErrorBanner(message = uiState.message, onRetry = onPlanWithAi)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showCompletedTab,
                            onClick = { showCompletedTab = false },
                            label = { Text("Active (${tasks.size - completedCount})") },
                            modifier = Modifier.testTag("assistant_tab_active")
                        )
                        FilterChip(
                            selected = showCompletedTab,
                            onClick = { showCompletedTab = true },
                            label = { Text("Completed ($completedCount)") },
                            modifier = Modifier.testTag("assistant_tab_completed")
                        )
                    }
                    if (completedCount > 0 && showCompletedTab) {
                        TextButton(onClick = onClearCompleted) {
                            Text(stringResource(R.string.assistant_clear_done), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                if (visibleTasks.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (showCompletedTab) {
                                stringResource(R.string.assistant_empty_completed)
                            } else {
                                stringResource(R.string.assistant_empty_active)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                } else {
                    visibleTasks.forEach { task ->
                        val priorityTint = when (task.priority) {
                            TaskPriority.HIGH -> MaterialTheme.colorScheme.error
                            TaskPriority.MEDIUM -> MaterialTheme.colorScheme.primary
                            TaskPriority.LOW -> MaterialTheme.colorScheme.tertiary
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                                .testTag("assistant_task_${task.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Checkbox(
                                    checked = task.completed,
                                    onCheckedChange = { checked -> onToggleTask(task.id, checked) },
                                    modifier = Modifier
                                        .semantics {
                                            stateDescription = if (task.completed) "Completed" else "Pending"
                                        }
                                        .testTag("assistant_checkbox_${task.id}")
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(top = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = if (task.completed) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (task.notes.isNotBlank()) {
                                        Text(
                                            text = task.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = priorityTint.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = task.priority.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = priorityTint,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (task.dueLabel.isNotBlank()) {
                                            Text(
                                                text = task.dueLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val calendarIntent = Intent(Intent.ACTION_INSERT).apply {
                                            data = CalendarContract.Events.CONTENT_URI
                                            putExtra(CalendarContract.Events.TITLE, task.title)
                                            if (task.notes.isNotBlank()) {
                                                putExtra(CalendarContract.Events.DESCRIPTION, task.notes)
                                            }
                                        }
                                        runCatching {
                                            context.startActivity(calendarIntent)
                                        }.onFailure {
                                            Toast.makeText(
                                                context,
                                                "No calendar app found on this device.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    modifier = Modifier.testTag("assistant_calendar_${task.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Event,
                                        contentDescription = stringResource(R.string.assistant_add_calendar),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteTask(task.id) },
                                    modifier = Modifier.testTag("assistant_delete_${task.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.history_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun WorkspaceTopBar(
    title: String,
    subtitle: String,
    backTag: String,
    onBack: () -> Unit,
    trailingContent: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag(backTag)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.studio_back),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailingContent()
    }
}
