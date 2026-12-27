package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SupabaseConnectionState
import com.example.data.SupabaseProjectInfo
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupabaseSyncSheet(
    projectInfo: SupabaseProjectInfo,
    state: SupabaseConnectionState,
    isOnline: Boolean = true,
    memberCount: Int,
    shiftCount: Int,
    safetyCount: Int,
    complianceCount: Int,
    toolsCount: Int,
    dispatchCount: Int,
    blastCount: Int = 0,
    manpowerCount: Int = 0,
    workTaskCount: Int = 0,
    chatCount: Int = 0,
    photoCount: Int = 0,
    onDismiss: () -> Unit,
    onTestConnection: () -> Unit,
    onSyncAll: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isBusy = state is SupabaseConnectionState.Checking || state is SupabaseConnectionState.Syncing
    val (badgeLabel, badgeTone) = when {
        !isOnline -> "Offline" to BadgeTone.DANGER
        state is SupabaseConnectionState.Idle -> "Ready" to BadgeTone.INFO
        state is SupabaseConnectionState.NotConfigured -> "Key Needed" to BadgeTone.CAUTION
        state is SupabaseConnectionState.Checking -> "Checking..." to BadgeTone.INFO
        state is SupabaseConnectionState.Syncing -> "Syncing..." to BadgeTone.CAUTION
        state is SupabaseConnectionState.Connected && state.storageReady -> "DB + Storage" to BadgeTone.SAFE
        state is SupabaseConnectionState.Connected -> "DB Ready" to BadgeTone.SAFE
        state is SupabaseConnectionState.Synced -> "Synced" to BadgeTone.SAFE
        state is SupabaseConnectionState.SchemaNeeded -> "Setup Needed" to BadgeTone.CAUTION
        state is SupabaseConnectionState.Error -> "Error" to BadgeTone.DANGER
        else -> "Ready" to BadgeTone.INFO
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FormSheetHeader(
                    title = stringResource(R.string.supabase_sheet_title),
                    subtitle = stringResource(R.string.supabase_sheet_subtitle),
                    modifier = Modifier.weight(1f)
                )
                StatusBadge(label = badgeLabel, tone = badgeTone)
            }
            HorizontalDivider()

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = projectInfo.projectName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusBadge(
                            label = if (isOnline) "Online" else "Offline",
                            tone = if (isOnline) BadgeTone.SAFE else BadgeTone.DANGER
                        )
                    }
                    Text(
                        text = "Host: ${projectInfo.hostName}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Project ID: ${projectInfo.projectId}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Storage Bucket: ${projectInfo.storageBucket}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = projectInfo.restUrl,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            StatusDetailCard(state = state, isOnline = isOnline)

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Ready to Sync · Cloud DB + Storage ($photoCount photos)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Members: $memberCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Shifts: $shiftCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Safety: $safetyCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Audits: $complianceCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Tools: $toolsCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Dispatch: $dispatchCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Blast: $blastCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Manpower: $manpowerCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Notices: $workTaskCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Team Chat: $chatCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Storage Photos: $photoCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Button(
                onClick = onSyncAll,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("supabase_sync_all_button")
            ) {
                if (state is SupabaseConnectionState.Syncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.supabase_sync_cta))
            }

            OutlinedButton(
                onClick = onTestConnection,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("supabase_test_button")
            ) {
                if (state is SupabaseConnectionState.Checking) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.supabase_test_cta))
            }
        }
    }
}

@Composable
private fun StatusDetailCard(state: SupabaseConnectionState, isOnline: Boolean) {
    val (icon, title, body, containerColor, contentColor) = when {
        !isOnline -> StatusCardStyle(
            icon = Icons.Filled.CloudOff,
            title = "Device Offline",
            body = "No active internet connection detected. Turn on Wi-Fi or mobile data and retry.",
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
        state is SupabaseConnectionState.NotConfigured -> StatusCardStyle(
            icon = Icons.Filled.CloudOff,
            title = "API Key Required",
            body = "Add SUPABASE_PUBLISHABLE_KEY in the AI Studio Secrets panel, then rebuild and tap Test Connection. Keys are never hardcoded in source code.",
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
        state is SupabaseConnectionState.Connected -> StatusCardStyle(
            icon = Icons.Filled.CloudDone,
            title = if (state.storageReady) "Database & Storage Connected" else "Database Connected · Storage Pending",
            body = buildString {
                append(state.message)
                if (state.storageNote.isNotBlank()) append("\nStorage: ${state.storageNote}")
                append("\nLast checked: ${formatTime(state.checkedAtMs)}")
            },
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
        state is SupabaseConnectionState.Synced -> StatusCardStyle(
            icon = Icons.Filled.CloudDone,
            title = "Sync Complete",
            body = buildString {
                append(state.summary)
                if (state.storageNote.isNotBlank()) append("\nStorage: ${state.storageNote}")
                append("\nSynced at: ${formatTime(state.syncedAtMs)}")
            },
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
        state is SupabaseConnectionState.SchemaNeeded -> StatusCardStyle(
            icon = Icons.Filled.Info,
            title = "Schema or Policy Setup Required",
            body = state.message,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
        state is SupabaseConnectionState.Error -> StatusCardStyle(
            icon = Icons.Filled.CloudOff,
            title = "Connection / Sync Error",
            body = state.message,
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
        state is SupabaseConnectionState.Checking -> StatusCardStyle(
            icon = Icons.Filled.CloudSync,
            title = "Checking Supabase Connection...",
            body = "Verifying host reachability, database tables, and Storage bucket.",
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
        state is SupabaseConnectionState.Syncing -> StatusCardStyle(
            icon = Icons.Filled.CloudSync,
            title = "Syncing Data & Photos...",
            body = "Uploading all tables (including Team Chat) and operational photos to Supabase Storage.",
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
        else -> StatusCardStyle(
            icon = Icons.Filled.Info,
            title = "Ready to Sync",
            body = "Tap Test Connection to verify host, database, and storage status, or tap Sync All Data & Photos to upload.",
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor
                )
            }
        }
    }
}

private data class StatusCardStyle(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val body: String,
    val containerColor: androidx.compose.ui.graphics.Color,
    val contentColor: androidx.compose.ui.graphics.Color,
)

private fun formatTime(epochMs: Long): String {
    val sdf = SimpleDateFormat("dd MMM · HH:mm:ss", Locale.US)
    return sdf.format(Date(epochMs))
}
