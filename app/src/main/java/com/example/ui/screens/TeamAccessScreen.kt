package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AccessStatus
import com.example.data.IdProofType
import com.example.data.JobRole
import com.example.data.SUPERVISOR_EMAIL
import com.example.data.TeamAllowlistEntry
import com.example.data.UserProfile
import com.example.data.normalizeEmailId
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FormSheetHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.StatusDangerRed
import com.example.ui.theme.StatusSafeGreen
import com.example.util.PhotoProofCodec
import com.example.util.PhotoProofViewerDialog
import com.example.viewmodel.UiState

private enum class AccessFilterTab(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    BLOCKED("Blocked"),
}

private data class CombinedAccessMember(
    val emailKey: String,
    val email: String,
    val displayName: String,
    val jobRole: JobRole,
    val status: AccessStatus,
    val note: String,
    val profile: UserProfile?,
    val isAllowlistOnly: Boolean,
)

@Composable
fun TeamAccessScreen(
    rosterState: UiState<List<UserProfile>>,
    allowlistState: UiState<List<TeamAllowlistEntry>>,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSetAccessStatus: (
        targetEmail: String,
        displayName: String,
        jobRole: JobRole,
        status: AccessStatus,
        note: String,
        targetUserId: String,
    ) -> Unit,
    onRemoveAllowlistEntry: (targetEmail: String) -> Unit,
) {
    BackHandler(onBack = onBack)

    var selectedTab by rememberSaveable { mutableStateOf(AccessFilterTab.PENDING) }
    var showAddSheet by remember { mutableStateOf(false) }
    var viewerPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    val profiles = (rosterState as? UiState.Success)?.data.orEmpty()
    val allowlist = (allowlistState as? UiState.Success)?.data.orEmpty()

    val combined = remember(profiles, allowlist) {
        val allowByEmail = allowlist.associateBy { normalizeEmailId(it.email) }
        val profileByEmail = profiles.associateBy { normalizeEmailId(it.email) }
        val allEmails = (allowByEmail.keys + profileByEmail.keys)
            .filter { it.isNotBlank() && !it.equals(SUPERVISOR_EMAIL, ignoreCase = true) }
            .sorted()

        allEmails.map { key ->
            val p = profileByEmail[key]
            val a = allowByEmail[key]
            val status = when {
                a != null -> AccessStatus.fromRaw(a.status)
                p != null -> AccessStatus.fromRaw(p.accessStatus)
                else -> AccessStatus.PENDING
            }
            CombinedAccessMember(
                emailKey = key,
                email = p?.email?.ifBlank { a?.email.orEmpty() } ?: a?.email.orEmpty(),
                displayName = p?.displayName?.ifBlank { a?.displayName.orEmpty() } ?: a?.displayName.orEmpty(),
                jobRole = JobRole.fromRaw(p?.jobRole ?: a?.jobRole ?: JobRole.OPERATOR.code),
                status = status,
                note = a?.note?.ifBlank { p?.accessNote.orEmpty() } ?: p?.accessNote.orEmpty(),
                profile = p,
                isAllowlistOnly = p == null,
            )
        }
    }

    val pendingCount = combined.count { it.status == AccessStatus.PENDING }
    val approvedCount = combined.count { it.status == AccessStatus.APPROVED }
    val blockedCount = combined.count { it.status == AccessStatus.BLOCKED }

    val filtered = remember(combined, selectedTab) {
        combined.filter {
            when (selectedTab) {
                AccessFilterTab.PENDING -> it.status == AccessStatus.PENDING
                AccessFilterTab.APPROVED -> it.status == AccessStatus.APPROVED
                AccessFilterTab.BLOCKED -> it.status == AccessStatus.BLOCKED
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("team_access_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Team Access Control",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Approve, pre-authorize, or block user accounts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == AccessFilterTab.PENDING,
                        onClick = { selectedTab = AccessFilterTab.PENDING },
                        label = { Text("Pending ($pendingCount)") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("access_tab_pending")
                    )
                    FilterChip(
                        selected = selectedTab == AccessFilterTab.APPROVED,
                        onClick = { selectedTab = AccessFilterTab.APPROVED },
                        label = { Text("Approved ($approvedCount)") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("access_tab_approved")
                    )
                    FilterChip(
                        selected = selectedTab == AccessFilterTab.BLOCKED,
                        onClick = { selectedTab = AccessFilterTab.BLOCKED },
                        label = { Text("Blocked ($blockedCount)") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("access_tab_blocked")
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Security,
                        title = when (selectedTab) {
                            AccessFilterTab.PENDING -> "No pending requests"
                            AccessFilterTab.APPROVED -> "No approved team members yet"
                            AccessFilterTab.BLOCKED -> "No blocked accounts"
                        },
                        body = when (selectedTab) {
                            AccessFilterTab.PENDING -> "New users who sign in with Google and submit their profile will appear here for your verification."
                            AccessFilterTab.APPROVED -> "Pre-approve team emails using the button below so they can access the app immediately after signing in."
                            AccessFilterTab.BLOCKED -> "Accounts you block will be immediately denied access to all operational records."
                        },
                        ctaLabel = "Add / Pre-Approve Email",
                        onCtaClick = { showAddSheet = true },
                        ctaTestTag = "access_empty_add_button"
                    )
                }
            } else {
                items(filtered, key = { it.emailKey }) { member ->
                    AccessMemberCard(
                        member = member,
                        isSubmitting = isSubmitting,
                        onApprove = {
                            onSetAccessStatus(
                                member.email,
                                member.displayName,
                                member.jobRole,
                                AccessStatus.APPROVED,
                                "Approved by administrator",
                                member.profile?.userId.orEmpty()
                            )
                        },
                        onBlock = {
                            onSetAccessStatus(
                                member.email,
                                member.displayName,
                                member.jobRole,
                                AccessStatus.BLOCKED,
                                "Access restricted by administrator",
                                member.profile?.userId.orEmpty()
                            )
                        },
                        onRemove = { onRemoveAllowlistEntry(member.email) },
                        onViewPhoto = { base64, title -> viewerPhoto = base64 to title }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAddSheet = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Add Email") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("access_add_fab")
        )
    }

    if (showAddSheet) {
        AddAllowlistEmailSheet(
            isSubmitting = isSubmitting,
            onDismiss = { showAddSheet = false },
            onSubmit = { email, name, role, status, note ->
                onSetAccessStatus(email, name, role, status, note, "")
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
private fun AccessMemberCard(
    member: CombinedAccessMember,
    isSubmitting: Boolean,
    onApprove: () -> Unit,
    onBlock: () -> Unit,
    onRemove: () -> Unit,
    onViewPhoto: (String, String) -> Unit,
) {
    val profile = member.profile
    val avatarBmp = remember(profile?.profilePhotoBase64) {
        profile?.profilePhotoBase64?.let { PhotoProofCodec.decodeBase64(it) }
    }
    val idProofBmp = remember(profile?.idProofPhotoBase64) {
        profile?.idProofPhotoBase64?.let { PhotoProofCodec.decodeBase64(it) }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable(enabled = avatarBmp != null) {
                            profile?.profilePhotoBase64?.let { onViewPhoto(it, "${member.displayName} — Profile Photo") }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarBmp != null) {
                        Image(
                            bitmap = avatarBmp,
                            contentDescription = "Profile photo of ${member.displayName}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = member.displayName.ifBlank { member.email.substringBefore("@") },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = member.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(
                    label = member.status.label,
                    tone = when (member.status) {
                        AccessStatus.APPROVED -> BadgeTone.SAFE
                        AccessStatus.BLOCKED -> BadgeTone.DANGER
                        AccessStatus.PENDING -> BadgeTone.CAUTION
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(label = member.jobRole.label, tone = BadgeTone.INFO)
                if (member.isAllowlistOnly) {
                    StatusBadge(label = "Pre-listed", tone = BadgeTone.NEUTRAL)
                }
            }

            if (profile != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (profile.spNumber.isNotBlank()) {
                        Text(
                            text = "SP Number: ${profile.spNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (profile.workOrderNo.isNotBlank()) {
                        Text(
                            text = "Work Order No.: ${profile.workOrderNo}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (profile.idProofType.isNotBlank()) {
                        Text(
                            text = "ID Proof: ${IdProofType.fromRaw(profile.idProofType).label}${if (profile.idProofNumber.isNotBlank()) " (${profile.idProofNumber})" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (idProofBmp != null && profile != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onViewPhoto(
                                profile.idProofPhotoBase64,
                                "${member.displayName} — ${IdProofType.fromRaw(profile.idProofType).label}"
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            bitmap = idProofBmp,
                            contentDescription = "ID proof preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Column {
                            Text(
                                text = "ID Proof Photo Attached",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Tap to inspect full screen",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (member.note.isNotBlank()) {
                Text(
                    text = "Note: ${member.note}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (member.status != AccessStatus.APPROVED) {
                    Button(
                        onClick = onApprove,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSafeGreen),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("access_approve_${member.emailKey}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Approve")
                    }
                }
                if (member.status != AccessStatus.BLOCKED) {
                    OutlinedButton(
                        onClick = onBlock,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDangerRed),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("access_block_${member.emailKey}")
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Block")
                    }
                }
                if (member.isAllowlistOnly) {
                    IconButton(
                        onClick = onRemove,
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("access_remove_${member.emailKey}")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove email entry")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAllowlistEmailSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, JobRole, AccessStatus, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(JobRole.ENGINEER) }
    var selectedStatus by remember { mutableStateOf(AccessStatus.APPROVED) }
    var note by remember { mutableStateOf("") }

    val isValidEmail = email.trim().contains("@") && email.trim().contains(".")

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
                title = "Manage User Email",
                subtitle = "Pre-approve an authorized member or immediately block an email"
            )
            HorizontalDivider()
            OutlinedTextField(
                value = email,
                onValueChange = { if (it.length <= 160) email = it },
                label = { Text("Google Email Address *") },
                placeholder = { Text("member@gmail.com") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("allowlist_email_input")
            )
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 80) name = it },
                label = { Text("Member Name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Action", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedStatus == AccessStatus.APPROVED,
                    onClick = { selectedStatus = AccessStatus.APPROVED },
                    label = { Text("Allow / Approve") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = selectedStatus == AccessStatus.BLOCKED,
                    onClick = { selectedStatus = AccessStatus.BLOCKED },
                    label = { Text("Block Access") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            Text("Assigned Role", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                JobRole.entries.forEach { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { selectedRole = role },
                        label = { Text(role.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 300) note = it },
                label = { Text("Administrator Note (optional)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = { onSubmit(email.trim(), name.trim(), selectedRole, selectedStatus, note.trim()) },
                enabled = isValidEmail && !isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("allowlist_save_button")
            ) {
                Text(if (selectedStatus == AccessStatus.APPROVED) "Approve Email" else "Block Email")
            }
        }
    }
}
