package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessageType
import com.example.data.JobRole
import com.example.data.TeamChatMessage
import com.example.data.formatTimestamp
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.StatusDangerRed
import com.example.ui.theme.StatusSafeGreen
import com.example.util.PhotoProofCodec
import com.example.util.PhotoProofViewerDialog
import com.example.viewmodel.UiState

private enum class ChatFilter(val label: String) {
    ALL("All"),
    COMPLAINTS("Complaints"),
    UPDATES("Updates"),
    GENERAL("Chat"),
}

@Composable
fun TeamChatScreen(
    currentUserId: String,
    isSupervisor: Boolean,
    isSubmitting: Boolean,
    chatState: UiState<List<TeamChatMessage>>,
    onBack: () -> Unit,
    onSendMessage: (ChatMessageType, String, String, () -> Unit) -> Unit,
    onResolveComplaint: (String, Boolean, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val listState = rememberLazyListState()

    var filter by rememberSaveable { mutableStateOf(ChatFilter.ALL) }
    var composerText by rememberSaveable { mutableStateOf("") }
    var selectedType by rememberSaveable { mutableStateOf(ChatMessageType.GENERAL) }
    var attachedPhoto by remember { mutableStateOf("") }
    var viewerPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var replyTarget by remember { mutableStateOf<TeamChatMessage?>(null) }
    var replyDraft by remember { mutableStateOf("") }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            PhotoProofCodec.encodeBitmap(bitmap)?.let { attachedPhoto = it }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            PhotoProofCodec.encodeUri(context, uri)?.let { attachedPhoto = it }
        }
    }

    val allMessages = (chatState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(allMessages, filter) {
        when (filter) {
            ChatFilter.ALL -> allMessages
            ChatFilter.COMPLAINTS -> allMessages.filter { it.messageType == ChatMessageType.COMPLAINT.code }
            ChatFilter.UPDATES -> allMessages.filter { it.messageType == ChatMessageType.UPDATE.code }
            ChatFilter.GENERAL -> allMessages.filter { it.messageType == ChatMessageType.GENERAL.code }
        }
    }
    val openComplaints = allMessages.count {
        it.messageType == ChatMessageType.COMPLAINT.code && !it.resolved
    }

    LaunchedEffect(filtered.size) {
        if (filtered.isNotEmpty()) {
            listState.animateScrollToItem(filtered.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("team_chat_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Team Chat & Complaints",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (openComplaints > 0) {
                                "$openComplaints open complaint(s) · Live team group"
                            } else {
                                "General discussion, updates & manpower complaints"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (openComplaints > 0) StatusDangerRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusBadge(label = "${allMessages.size}", tone = BadgeTone.INFO)
                }

                // Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChatFilter.entries.forEach { f ->
                        val count = when (f) {
                            ChatFilter.ALL -> allMessages.size
                            ChatFilter.COMPLAINTS -> allMessages.count { it.messageType == ChatMessageType.COMPLAINT.code }
                            ChatFilter.UPDATES -> allMessages.count { it.messageType == ChatMessageType.UPDATE.code }
                            ChatFilter.GENERAL -> allMessages.count { it.messageType == ChatMessageType.GENERAL.code }
                        }
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text("${f.label} ($count)") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("chat_filter_${f.name.lowercase()}")
                        )
                    }
                }
                HorizontalDivider()
            }
        }

        // Messages Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (chatState) {
                is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                is UiState.Error -> ErrorBannerCard(
                    message = chatState.message,
                    modifier = Modifier.padding(16.dp).widthIn(max = 840.dp)
                )
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateCard(
                                icon = Icons.Filled.Forum,
                                title = "No messages yet",
                                body = "Start a team discussion, share a quick work update, or raise a complaint directly below.",
                                ctaLabel = "Post a Complaint",
                                onCtaClick = { selectedType = ChatMessageType.COMPLAINT },
                                ctaTestTag = "chat_empty_cta"
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 840.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(
                                filtered,
                                key = { it.id.ifBlank { "${it.userId}_${it.createdAt?.seconds}_${it.messageText.hashCode()}" } }
                            ) { msg ->
                                val isMine = msg.userId == currentUserId
                                ChatBubbleItem(
                                    msg = msg,
                                    isMine = isMine,
                                    isSupervisor = isSupervisor,
                                    onViewPhoto = { b64, caption -> viewerPhoto = b64 to caption },
                                    onReplyResolve = {
                                        replyTarget = msg
                                        replyDraft = msg.adminReply
                                    },
                                    onDelete = { onDeleteMessage(msg.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Composer Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Message Type Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChatMessageType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.label) },
                            leadingIcon = if (t == ChatMessageType.COMPLAINT) {
                                { Icon(Icons.Filled.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("chat_type_${t.code.lowercase()}")
                        )
                    }
                }

                // Attached Photo Preview
                if (attachedPhoto.isNotBlank()) {
                    val bmp = remember(attachedPhoto) { PhotoProofCodec.decodeBase64(attachedPhoto) }
                    if (bmp != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "Selected photo attachment",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Text(
                                text = "Photo ready to send",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { attachedPhoto = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove attached photo")
                            }
                        }
                    }
                }

                // Text Input + Photo + Send
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { cameraLauncher.launch(null) },
                        modifier = Modifier.testTag("chat_camera_button")
                    ) {
                        Icon(
                            Icons.Filled.CameraAlt,
                            contentDescription = "Capture photo",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("chat_gallery_button")
                    ) {
                        Icon(
                            Icons.Filled.PhotoLibrary,
                            contentDescription = "Attach photo from gallery",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = composerText,
                        onValueChange = { if (it.length <= 1500) composerText = it },
                        placeholder = {
                            Text(
                                when (selectedType) {
                                    ChatMessageType.COMPLAINT -> "Write complaint or issue..."
                                    ChatMessageType.UPDATE -> "Share work update..."
                                    ChatMessageType.GENERAL -> "Type a message..."
                                }
                            )
                        },
                        maxLines = 4,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    val canSend = (composerText.isNotBlank() || attachedPhoto.isNotBlank()) && !isSubmitting
                    Surface(
                        onClick = {
                            if (canSend) {
                                onSendMessage(selectedType, composerText, attachedPhoto) {
                                    composerText = ""
                                    attachedPhoto = ""
                                    selectedType = ChatMessageType.GENERAL
                                }
                            }
                        },
                        enabled = canSend,
                        color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    viewerPhoto?.let { (b64, caption) ->
        PhotoProofViewerDialog(
            photoBase64 = b64,
            caption = caption,
            onDismiss = { viewerPhoto = null }
        )
    }

    replyTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { replyTarget = null },
            title = { Text(if (target.resolved) "Update Admin Reply" else "Reply & Resolve Complaint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${target.senderName}: ${target.messageText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { if (it.length <= 500) replyDraft = it },
                        label = { Text("Administrator Reply") },
                        placeholder = { Text("Action taken or update...") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResolveComplaint(target.id, true, replyDraft)
                        replyTarget = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Mark Resolved")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { replyTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ChatBubbleItem(
    msg: TeamChatMessage,
    isMine: Boolean,
    isSupervisor: Boolean,
    onViewPhoto: (String, String) -> Unit,
    onReplyResolve: () -> Unit,
    onDelete: () -> Unit,
) {
    val msgType = ChatMessageType.fromRaw(msg.messageType)
    val isComplaint = msgType == ChatMessageType.COMPLAINT
    val bubbleColor = when {
        isComplaint && !msg.resolved -> MaterialTheme.colorScheme.errorContainer
        isMine -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val bubbleBorder = when {
        isComplaint && !msg.resolved -> BorderStroke(1.dp, StatusDangerRed.copy(alpha = 0.5f))
        isMine -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    val bubbleShape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = if (isMine) 16.dp else 4.dp,
        bottomEnd = if (isMine) 4.dp else 16.dp
    )
    val photoBmp = remember(msg.photoBase64) { PhotoProofCodec.decodeBase64(msg.photoBase64) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = bubbleColor,
            shape = bubbleShape,
            border = bubbleBorder,
            modifier = Modifier.widthIn(max = 316.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Sender Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isMine) "You" else msg.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = JobRole.fromRaw(msg.senderJobRole).label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Category Badge
                if (msgType != ChatMessageType.GENERAL || msg.resolved) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (msgType == ChatMessageType.COMPLAINT) {
                            StatusBadge(
                                label = if (msg.resolved) "Complaint · Resolved" else "Complaint",
                                tone = if (msg.resolved) BadgeTone.SAFE else BadgeTone.DANGER
                            )
                        } else if (msgType == ChatMessageType.UPDATE) {
                            StatusBadge(label = "Update", tone = BadgeTone.INFO)
                        }
                    }
                }

                if (photoBmp != null) {
                    Image(
                        bitmap = photoBmp,
                        contentDescription = "Chat photo from ${msg.senderName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onViewPhoto(msg.photoBase64, "${msg.senderName}: ${msg.messageText}") }
                    )
                }

                if (msg.messageText.isNotBlank()) {
                    Text(
                        text = msg.messageText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Admin Reply Block
                if (msg.adminReply.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StatusSafeGreen.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = StatusSafeGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Admin Reply",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusSafeGreen
                                )
                            }
                            Text(
                                text = msg.adminReply,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Footer: Timestamp + Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTimestamp(msg.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isSupervisor && isComplaint && msg.id.isNotBlank()) {
                            OutlinedButton(
                                onClick = onReplyResolve,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("chat_resolve_${msg.id}")
                            ) {
                                Text(if (msg.resolved) "Edit Reply" else "Resolve", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        if ((isMine || isSupervisor) && msg.id.isNotBlank()) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.testTag("chat_delete_${msg.id}")
                            ) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete message",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
