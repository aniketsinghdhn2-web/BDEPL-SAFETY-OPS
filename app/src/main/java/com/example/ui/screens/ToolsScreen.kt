package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ToolAsset
import com.example.data.ToolCategory
import com.example.data.ToolTagStatus
import com.example.data.ZoneOption
import com.example.data.formatShortDate
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.FormSheetHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusCautionAmber
import com.example.ui.theme.StatusDangerRed
import com.example.ui.theme.StatusSafeGreen
import com.example.util.PhotoProofPickerSection
import com.example.util.PhotoProofThumbnail
import com.example.util.PhotoProofViewerDialog
import com.example.viewmodel.UiState

@Composable
fun ToolsScreen(
    currentUserId: String,
    isSupervisor: Boolean,
    isSubmitting: Boolean,
    state: UiState<List<ToolAsset>>,
    onAddTool: (String, String, ToolCategory, ToolTagStatus, String, String, String, String, String, String) -> Unit,
    onCycleTag: (String, ToolTagStatus, String) -> Unit,
    onDeleteTool: (String) -> Unit,
) {
    var tagFilter by remember { mutableStateOf<ToolTagStatus?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var viewerPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (state) {
            is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            is UiState.Error -> ErrorBannerCard(
                message = state.message,
                modifier = Modifier.padding(16.dp).widthIn(max = 840.dp)
            )
            is UiState.Success -> {
                val tools = state.data
                val filtered = if (tagFilter == null) tools else tools.filter { it.tagStatus == tagFilter!!.code }
                val greenCount = tools.count { it.tagStatus == ToolTagStatus.TAG_OK_GREEN.code }
                val amberCount = tools.count { it.tagStatus == ToolTagStatus.INSPECTION_DUE_AMBER.code }
                val redCount = tools.count { it.tagStatus == ToolTagStatus.LOCKED_OUT_RED.code }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TagSummaryPill("Green · Fit", greenCount, StatusSafeGreen, Modifier.weight(1f))
                            TagSummaryPill("Amber · Due", amberCount, StatusCautionAmber, Modifier.weight(1f))
                            TagSummaryPill("Red · LOTO", redCount, StatusDangerRed, Modifier.weight(1f))
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = tagFilter == null,
                                onClick = { tagFilter = null },
                                label = { Text("All (${tools.size})") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            ToolTagStatus.entries.forEach { tag ->
                                FilterChip(
                                    selected = tagFilter == tag,
                                    onClick = { tagFilter = tag },
                                    label = { Text(tag.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Build,
                                title = stringResource(R.string.empty_tools_title),
                                body = stringResource(R.string.empty_tools_body),
                                ctaLabel = "Tag Tool",
                                onCtaClick = { showAddSheet = true },
                                ctaTestTag = "empty_add_tool_button"
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { tool ->
                            ToolAssetCard(
                                tool = tool,
                                canModify = tool.userId == currentUserId || isSupervisor,
                                isSubmitting = isSubmitting,
                                onViewPhoto = { viewerPhoto = tool.photoBase64 to tool.photoCaption },
                                onCycleTag = {
                                    val next = ToolTagStatus.fromRaw(tool.tagStatus).nextTag()
                                    onCycleTag(tool.id, next, tool.conditionNote)
                                },
                                onDelete = { onDeleteTool(tool.id) }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_tool_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Tag new tool")
        }
    }

    if (showAddSheet) {
        AddToolSheet(
            isSubmitting = isSubmitting,
            onDismiss = { showAddSheet = false },
            onSubmit = { code, name, cat, tag, site, to, note, due, photo, caption ->
                onAddTool(code, name, cat, tag, site, to, note, due, photo, caption)
                showAddSheet = false
            }
        )
    }

    viewerPhoto?.let { (b64, caption) ->
        PhotoProofViewerDialog(
            photoBase64 = b64,
            caption = caption,
            onDismiss = { viewerPhoto = null }
        )
    }
}

@Composable
private fun TagSummaryPill(
    label: String,
    count: Int,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "$count",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToolAssetCard(
    tool: ToolAsset,
    canModify: Boolean,
    isSubmitting: Boolean,
    onViewPhoto: () -> Unit,
    onCycleTag: () -> Unit,
    onDelete: () -> Unit
) {
    val category = ToolCategory.fromRaw(tool.category)
    val tag = ToolTagStatus.fromRaw(tool.tagStatus)
    val tagColor = when (tag) {
        ToolTagStatus.TAG_OK_GREEN -> StatusSafeGreen
        ToolTagStatus.INSPECTION_DUE_AMBER -> StatusCautionAmber
        ToolTagStatus.LOCKED_OUT_RED -> StatusDangerRed
    }
    val tone = when (tag) {
        ToolTagStatus.TAG_OK_GREEN -> BadgeTone.SAFE
        ToolTagStatus.INSPECTION_DUE_AMBER -> BadgeTone.CAUTION
        ToolTagStatus.LOCKED_OUT_RED -> BadgeTone.DANGER
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.width(5.dp).height(if (tool.photoBase64.isNotBlank()) 190.dp else 126.dp).background(tagColor))
            Column(
                modifier = Modifier.weight(1f).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tool.assetCode,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    StatusBadge(label = tag.label, tone = tone)
                }
                Text(text = tool.toolName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = "${category.label} · ${tool.assignedSite}${if (tool.assignedTo.isNotBlank()) " · ${tool.assignedTo}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tool.photoBase64.isNotBlank()) {
                    PhotoProofThumbnail(
                        photoBase64 = tool.photoBase64,
                        caption = tool.photoCaption,
                        onClick = onViewPhoto
                    )
                }
                if (tool.conditionNote.isNotBlank()) {
                    Text(
                        text = tool.conditionNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Checked ${formatShortDate(tool.updatedAt)}${if (tool.nextDueDate.isNotBlank()) " · Due ${tool.nextDueDate}" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (canModify) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = onCycleTag,
                                enabled = !isSubmitting,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("cycle_tag_${tool.id}")
                            ) {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Tag Badlein")
                            }
                            IconButton(onClick = onDelete, enabled = !isSubmitting) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove tool", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToolSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, ToolCategory, ToolTagStatus, String, String, String, String, String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var assetCode by remember { mutableStateOf("BD-TL-") }
    var toolName by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ToolCategory.CHARGING_HOSE) }
    var tagStatus by remember { mutableStateOf(ToolTagStatus.TAG_OK_GREEN) }
    var site by remember { mutableStateOf(ZoneOption.PLANT_10KM.label) }
    var assignedTo by remember { mutableStateOf("") }
    var conditionNote by remember { mutableStateOf("") }
    var nextDue by remember { mutableStateOf("") }
    var photoBase64 by remember { mutableStateOf("") }
    var photoCaption by remember { mutableStateOf("") }

    val canSave = assetCode.trim().length >= 2 && toolName.trim().length >= 2 && site.trim().length >= 2

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FormSheetHeader(
                title = "Tool Inspection & Tagging",
                subtitle = "Record condition, photo proof & Green / Amber / Red LOTO tag"
            )
            HorizontalDivider()
            OutlinedTextField(
                value = assetCode,
                onValueChange = { if (it.length <= 40) assetCode = it.uppercase() },
                label = { Text("Asset / Tag Code*") },
                placeholder = { Text("BD-TL-014") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tool_code_input")
            )
            OutlinedTextField(
                value = toolName,
                onValueChange = { if (it.length <= 100) toolName = it },
                label = { Text("Tool Name*") },
                placeholder = { Text("e.g., Anti-static Charging Hose 30m") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tool_name_input")
            )
            Text("Category · Shreni", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Text("Inspection Tag", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolTagStatus.entries.forEach { t ->
                    FilterChip(
                        selected = tagStatus == t,
                        onClick = { tagStatus = t },
                        label = { Text(t.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Text("Location · Jagah", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZoneOption.entries.forEach { z ->
                    FilterChip(
                        selected = site == z.label,
                        onClick = { site = z.label },
                        label = { Text(z.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = assignedTo,
                onValueChange = { if (it.length <= 80) assignedTo = it },
                label = { Text("Assigned Member / BMU (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = nextDue,
                onValueChange = { if (it.length <= 20) nextDue = it },
                label = { Text("Next Due Date · Agli jaanch (optional)") },
                placeholder = { Text("e.g., 15 Jan 2027") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = conditionNote,
                onValueChange = { if (it.length <= 500) conditionNote = it },
                label = { Text("Condition Note · Sthiti") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            PhotoProofPickerSection(
                photoBase64 = photoBase64,
                photoCaption = photoCaption,
                onPhotoChanged = { photoBase64 = it },
                onCaptionChanged = { photoCaption = it }
            )
            Button(
                onClick = { onSubmit(assetCode, toolName, category, tagStatus, site, assignedTo, conditionNote, nextDue, photoBase64, photoCaption) },
                enabled = canSave && !isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("submit_tool_button")
            ) {
                Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Tagged Tool")
            }
        }
    }
}
