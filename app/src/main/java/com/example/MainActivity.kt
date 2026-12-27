package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.OpsRepository
import com.example.data.ShiftOption
import com.example.data.UserProfile
import com.example.data.ZoneOption
import com.example.data.SupabaseConnectionState
import com.example.ui.components.BadgeTone
import com.example.ui.components.FormSheetHeader
import com.example.ui.components.ShiftSelectorRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.SupabaseSyncSheet
import com.example.ui.components.ZoneSelectorRow
import com.example.ui.screens.BlastGrnScreen
import com.example.ui.screens.ComplianceScreen
import com.example.ui.screens.DispatchScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ManpowerScreen
import com.example.ui.screens.MasterRegisterScreen
import com.example.ui.screens.RosterScreen
import com.example.ui.screens.SafetyScreen
import com.example.data.AccessStatus
import com.example.data.ChatMessageType
import com.example.data.JobRole
import com.example.data.SUPERVISOR_EMAIL
import com.example.data.TaskStatus
import com.example.data.TeamAllowlistEntry
import com.example.data.normalizeEmailId
import com.example.ui.screens.AccessStatusScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.TeamAccessScreen
import com.example.ui.screens.TeamChatScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.WorkTasksScreen
import com.example.ui.theme.BDSafetyOpsTheme
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SpaceGroteskFamily
import com.example.util.CsvExportHelper
import com.example.util.ExcelWorkbookHelper
import com.example.util.WorkNotificationHelper
import com.example.data.buildMasterRegisterRows
import com.example.viewmodel.OpsViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.material3.CircularProgressIndicator
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private data class NavTab(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val APP_TABS = listOf(
    NavTab(0, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavTab(1, "Safety", Icons.Filled.Shield, Icons.Outlined.Shield, "nav_safety"),
    NavTab(2, "Audit", Icons.Filled.FactCheck, Icons.Outlined.FactCheck, "nav_compliance"),
    NavTab(3, "Tools", Icons.Filled.Build, Icons.Outlined.Build, "nav_tools"),
    NavTab(4, "Dispatch", Icons.Filled.LocalShipping, Icons.Outlined.LocalShipping, "nav_dispatch"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BDSafetyOpsTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthGateShell(
                user = user,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthGateShell(
    user: FirebaseUser,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val db = remember(context) {
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    }
    val repository = remember(db) { OpsRepository(db) }

    val isAdmin = user.isEmailVerified &&
        user.email.orEmpty().equals(SUPERVISOR_EMAIL, ignoreCase = true)

    if (isAdmin) {
        AuthenticatedOpsShell(user = user, onSignedOut = onSignedOut)
        return
    }

    var profileLoaded by remember { mutableStateOf(false) }
    var allowlistLoaded by remember { mutableStateOf(false) }
    var myProfile by remember { mutableStateOf<UserProfile?>(null) }
    var myAllowlist by remember { mutableStateOf<TeamAllowlistEntry?>(null) }
    var gateError by remember { mutableStateOf<String?>(null) }
    var editingOnboarding by rememberSaveable { mutableStateOf(false) }
    var isSubmittingProfile by remember { mutableStateOf(false) }

    LaunchedEffect(user.uid) {
        launch {
            repository.observeMyProfile(user.uid)
                .catch { gateError = it.localizedMessage ?: "Failed to verify profile." }
                .collect {
                    myProfile = it
                    profileLoaded = true
                }
        }
        launch {
            repository.observeMyAllowlistEntry(user.uid, user.email.orEmpty())
                .catch { gateError = it.localizedMessage ?: "Failed to verify account access." }
                .collect {
                    myAllowlist = it
                    allowlistLoaded = true
                }
        }
    }

    fun handleSignOut() {
        signOut(credentialManager = credentialManager, scope = scope, onSignOutComplete = onSignedOut)
    }

    if (!profileLoaded || !allowlistLoaded) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = gateError ?: "Verifying your account access...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (gateError != null) {
                    OutlinedButton(onClick = ::handleSignOut, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Sign Out")
                    }
                }
            }
        }
        return
    }

    val allowStatus = myAllowlist?.status?.let { AccessStatus.fromRaw(it) }
    if (allowStatus == AccessStatus.BLOCKED) {
        AccessStatusScreen(
            status = AccessStatus.BLOCKED,
            profile = myProfile,
            email = user.email.orEmpty(),
            adminNote = myAllowlist?.note.orEmpty().ifBlank { myProfile?.accessNote.orEmpty() },
            onEditProfile = {},
            onSignOut = ::handleSignOut
        )
        return
    }

    val needsOnboarding = editingOnboarding || myProfile == null || myProfile?.onboardingCompleted != true
    if (needsOnboarding) {
        val fallbackName = user.displayName.orEmpty().ifBlank {
            user.email?.substringBefore("@").orEmpty()
        }
        OnboardingScreen(
            existingProfile = myProfile,
            fallbackName = fallbackName,
            email = user.email.orEmpty(),
            isSubmitting = isSubmittingProfile,
            onSubmitProfile = { fullName, jobRole, spNo, woNo, idType, idNum, profilePhoto, idPhoto, zone, shift ->
                scope.launch {
                    isSubmittingProfile = true
                    gateError = null
                    val res = repository.completeOnboardingProfile(
                        uid = user.uid,
                        displayName = fullName,
                        email = user.email.orEmpty(),
                        jobRole = jobRole,
                        spNumber = spNo,
                        workOrderNo = woNo,
                        idProofType = idType,
                        idProofNumber = idNum,
                        profilePhotoBase64 = profilePhoto,
                        idProofPhotoBase64 = idPhoto,
                        assignedZone = zone,
                        shiftPreference = shift,
                    )
                    isSubmittingProfile = false
                    res.onSuccess {
                        editingOnboarding = false
                    }.onFailure {
                        gateError = it.localizedMessage ?: "Failed to save profile."
                    }
                }
            },
            onSignOut = ::handleSignOut
        )
        return
    }

    if (allowStatus != AccessStatus.APPROVED) {
        AccessStatusScreen(
            status = AccessStatus.PENDING,
            profile = myProfile,
            email = user.email.orEmpty(),
            adminNote = myAllowlist?.note.orEmpty().ifBlank { myProfile?.accessNote.orEmpty() },
            onEditProfile = { editingOnboarding = true },
            onSignOut = ::handleSignOut
        )
        return
    }

    AuthenticatedOpsShell(user = user, onSignedOut = onSignedOut)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedOpsShell(
    user: FirebaseUser,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: OpsViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                OpsViewModel(
                    repository = OpsRepository(db),
                    currentUserId = user.uid,
                    currentUserName = user.displayName.orEmpty(),
                    currentUserEmail = user.email.orEmpty(),
                    emailVerified = user.isEmailVerified
                )
            }
        }
    )

    val profileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val rosterState by viewModel.teamRoster.collectAsStateWithLifecycle()
    val allowlistState by viewModel.teamAllowlist.collectAsStateWithLifecycle()
    val shiftLogsState by viewModel.shiftLogs.collectAsStateWithLifecycle()
    val safetyState by viewModel.safetyReports.collectAsStateWithLifecycle()
    val sharedAlertsState by viewModel.sharedOpenAlerts.collectAsStateWithLifecycle()
    val complianceState by viewModel.complianceChecks.collectAsStateWithLifecycle()
    val toolsState by viewModel.tools.collectAsStateWithLifecycle()
    val dispatchState by viewModel.dispatches.collectAsStateWithLifecycle()
    val blastState by viewModel.blastReports.collectAsStateWithLifecycle()
    val manpowerState by viewModel.manpowerRecords.collectAsStateWithLifecycle()
    val workTasksState by viewModel.workTasks.collectAsStateWithLifecycle()
    val teamChatState by viewModel.teamChat.collectAsStateWithLifecycle()
    val supabaseState by viewModel.supabaseState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    val workTasksList = (workTasksState as? UiState.Success)?.data.orEmpty()
    val flaggedOpenNotices = workTasksList.filter { it.noticeFlag && it.status != TaskStatus.DONE.code }
    val latestFlaggedNotice = flaggedOpenNotices.firstOrNull()
    val chatList = (teamChatState as? UiState.Success)?.data.orEmpty()
    val openComplaintCount = chatList.count { it.messageType == ChatMessageType.COMPLAINT.code && !it.resolved }

    val pendingAccessCount = remember(rosterState, allowlistState) {
        val profiles = (rosterState as? UiState.Success)?.data.orEmpty()
        val allowByEmail = (allowlistState as? UiState.Success)?.data.orEmpty()
            .associateBy { normalizeEmailId(it.email) }
        profiles.count { p ->
            val key = normalizeEmailId(p.email)
            !key.equals(SUPERVISOR_EMAIL, ignoreCase = true) &&
                (allowByEmail[key]?.status?.let { AccessStatus.fromRaw(it) } ?: AccessStatus.fromRaw(p.accessStatus)) == AccessStatus.PENDING
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showRoster by rememberSaveable { mutableStateOf(false) }
    var showTeamAccess by rememberSaveable { mutableStateOf(false) }
    var showMasterSheet by rememberSaveable { mutableStateOf(false) }
    var showBlastScreen by rememberSaveable { mutableStateOf(false) }
    var showManpowerScreen by rememberSaveable { mutableStateOf(false) }
    var showWorkScreen by rememberSaveable { mutableStateOf(false) }
    var showTeamChat by rememberSaveable { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showSupabaseSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            snackbarHostState.showSnackbar(event.message)
        }
    }

    val isSubScreen = showMasterSheet || showRoster || showTeamAccess || showBlastScreen || showManpowerScreen || showWorkScreen || showTeamChat
    if (showTeamChat) {
        BackHandler { showTeamChat = false }
    } else if (showTeamAccess) {
        BackHandler { showTeamAccess = false }
    } else if (showWorkScreen) {
        BackHandler { showWorkScreen = false }
    } else if (showBlastScreen) {
        BackHandler { showBlastScreen = false }
    } else if (showManpowerScreen) {
        BackHandler { showManpowerScreen = false }
    } else if (showMasterSheet) {
        BackHandler { showMasterSheet = false }
    } else if (showRoster) {
        BackHandler { showRoster = false }
    } else if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
    }

    val currentProfile = (profileState as? UiState.Success)?.data
    val memberDisplayName = currentProfile?.displayName?.ifBlank { user.displayName ?: "Member" }
        ?: user.displayName.orEmpty().ifBlank { user.email?.substringBefore("@").orEmpty().ifBlank { "Member" } }

    fun shareCsvResult(prefix: String, subject: String, content: String) {
        val result = CsvExportHelper.shareCsv(context, prefix, subject, content)
        result.onFailure {
            scope.launch { snackbarHostState.showSnackbar("Export failed: ${it.localizedMessage}") }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                fontFamily = SpaceGroteskFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = when {
                                    showTeamChat -> "Team Chat & Complaints"
                                    showTeamAccess -> "Team Access Control"
                                    showWorkScreen -> "Work Notices & Assigned Tasks"
                                    showBlastScreen -> "Blast Report · Sales & Client GRN"
                                    showManpowerScreen -> "Manpower · Payroll, PF/ESI & FnF"
                                    showMasterSheet -> "Master Database · Excel Workbook"
                                    showRoster -> "Team Roster & Attendance"
                                    selectedTab == 0 -> "BDEPL Safety & Operations Portal"
                                    selectedTab == 1 -> "Safety Log · UA, UC, Near Miss, JCC & Meetings"
                                    selectedTab == 2 -> "Compliance · PESO & Client Site Audits"
                                    selectedTab == 3 -> "Tools Inspection & Lockout Tagging"
                                    else -> "Dispatch · SME Bulk Supply"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showTeamChat = true },
                            modifier = Modifier.testTag("team_chat_top_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Forum,
                                contentDescription = if (openComplaintCount > 0) {
                                    "Team chat, $openComplaintCount open complaints"
                                } else {
                                    "Team chat and complaints"
                                },
                                tint = if (openComplaintCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = { showWorkScreen = true },
                            modifier = Modifier.testTag("work_notices_bell_button")
                        ) {
                            Icon(
                                imageVector = if (flaggedOpenNotices.isNotEmpty()) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone,
                                contentDescription = if (flaggedOpenNotices.isNotEmpty()) {
                                    "${flaggedOpenNotices.size} flagged work notices"
                                } else {
                                    "Work notices and tasks"
                                },
                                tint = if (flaggedOpenNotices.isNotEmpty()) SafetyAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = { showSupabaseSheet = true },
                            modifier = Modifier.testTag("supabase_sync_button")
                        ) {
                            val (cloudIcon, cloudTint) = when (supabaseState) {
                                is SupabaseConnectionState.Connected,
                                is SupabaseConnectionState.Synced ->
                                    Icons.Filled.CloudDone to MaterialTheme.colorScheme.primary
                                SupabaseConnectionState.NotConfigured,
                                is SupabaseConnectionState.Error ->
                                    Icons.Filled.CloudOff to MaterialTheme.colorScheme.onSurfaceVariant
                                else ->
                                    Icons.Filled.CloudSync to MaterialTheme.colorScheme.secondary
                            }
                            Icon(
                                imageVector = cloudIcon,
                                contentDescription = "Supabase cloud sync",
                                tint = cloudTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = { showExportSheet = true },
                            modifier = Modifier.testTag("export_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Export CSV reports",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = { showProfileSheet = true },
                            modifier = Modifier.testTag("profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = "Team member profile",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail && !isSubScreen) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        APP_TABS.forEach { tab ->
                            val selected = selectedTab == tab.index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab.index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            ) {
                if (useRail && !isSubScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        APP_TABS.forEach { tab ->
                            val selected = selectedTab == tab.index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab.index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (showTeamChat) {
                        TeamChatScreen(
                            currentUserId = user.uid,
                            isSupervisor = viewModel.isSupervisor,
                            isSubmitting = isSubmitting,
                            chatState = teamChatState,
                            onBack = { showTeamChat = false },
                            onSendMessage = viewModel::sendChatMessage,
                            onResolveComplaint = viewModel::resolveChatComplaint,
                            onDeleteMessage = viewModel::deleteChatMessage
                        )
                    } else if (showTeamAccess) {
                        TeamAccessScreen(
                            rosterState = rosterState,
                            allowlistState = allowlistState,
                            isSubmitting = isSubmitting,
                            onBack = { showTeamAccess = false },
                            onSetAccessStatus = viewModel::setMemberAccessStatus,
                            onRemoveAllowlistEntry = viewModel::removeAllowlistEntry
                        )
                    } else if (showWorkScreen) {
                        WorkTasksScreen(
                            currentUserId = user.uid,
                            isSupervisor = viewModel.isSupervisor,
                            isSubmitting = isSubmitting,
                            tasksState = workTasksState,
                            roster = (rosterState as? UiState.Success)?.data.orEmpty(),
                            onBack = { showWorkScreen = false },
                            onAddTask = { assigneeName, assigneeEmail, title, instructions, frequency, priority, dueDate, noticeFlag, onCreated ->
                                viewModel.addWorkTask(
                                    assigneeName = assigneeName,
                                    assigneeEmail = assigneeEmail,
                                    title = title,
                                    instructions = instructions,
                                    frequency = frequency,
                                    priority = priority,
                                    dueDate = dueDate,
                                    noticeFlag = noticeFlag,
                                    onCreated = {
                                        if (noticeFlag) {
                                            WorkNotificationHelper.postWorkNotice(
                                                context = context,
                                                notificationId = (title + assigneeName + dueDate).hashCode(),
                                                title = "Work Assigned: $title",
                                                body = "$assigneeName · ${frequency.label} · Due $dueDate",
                                                isUrgent = priority == com.example.data.TaskPriority.URGENT
                                            )
                                        }
                                        onCreated()
                                    }
                                )
                            },
                            onUpdateStatus = viewModel::updateWorkTaskStatus,
                            onDeleteTask = viewModel::deleteWorkTask
                        )
                    } else if (showBlastScreen) {
                        BlastGrnScreen(
                            isSubmitting = isSubmitting,
                            state = blastState,
                            onBack = { showBlastScreen = false },
                            onAddBlastReport = viewModel::addBlastReport,
                            onUpdateGrn = viewModel::updateBlastGrnAndPayment,
                            onDeleteReport = viewModel::deleteBlastReport
                        )
                    } else if (showManpowerScreen) {
                        ManpowerScreen(
                            isSubmitting = isSubmitting,
                            state = manpowerState,
                            onBack = { showManpowerScreen = false },
                            onAddRecord = viewModel::addManpowerRecord,
                            onUpdateSettlement = viewModel::updateManpowerSettlement,
                            onDeleteRecord = viewModel::deleteManpowerRecord
                        )
                    } else if (showMasterSheet) {
                        MasterRegisterScreen(
                            shifts = (shiftLogsState as? UiState.Success)?.data.orEmpty(),
                            safety = (safetyState as? UiState.Success)?.data.orEmpty(),
                            compliance = (complianceState as? UiState.Success)?.data.orEmpty(),
                            tools = (toolsState as? UiState.Success)?.data.orEmpty(),
                            dispatches = (dispatchState as? UiState.Success)?.data.orEmpty(),
                            blastReports = (blastState as? UiState.Success)?.data.orEmpty(),
                            manpowerRecords = (manpowerState as? UiState.Success)?.data.orEmpty(),
                            workTasks = workTasksList,
                            onBack = { showMasterSheet = false },
                            onFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )
                    } else if (showRoster) {
                        RosterScreen(
                            rosterState = rosterState,
                            shiftLogsState = shiftLogsState,
                            onBack = { showRoster = false },
                            onExportAttendanceCsv = {
                                val logs = (shiftLogsState as? UiState.Success)?.data.orEmpty()
                                shareCsvResult(
                                    "BD_Attendance",
                                    "Daily Shift Attendance CSV",
                                    CsvExportHelper.buildShiftCsv(logs)
                                )
                            }
                        )
                    } else {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                currentUserId = user.uid,
                                memberName = memberDisplayName,
                                isSupervisor = viewModel.isSupervisor,
                                isSubmitting = isSubmitting,
                                profileState = profileState,
                                rosterState = rosterState,
                                shiftLogsState = shiftLogsState,
                                safetyState = safetyState,
                                complianceState = complianceState,
                                toolsState = toolsState,
                                dispatchState = dispatchState,
                                sharedAlertsState = sharedAlertsState,
                                onCheckIn = viewModel::checkInShift,
                                onCheckOut = { logId -> viewModel.checkOutShift(logId) },
                                onNavigateTab = { selectedTab = it },
                                onOpenRoster = { showRoster = true },
                                onOpenMasterSheet = { showMasterSheet = true },
                                blastCount = (blastState as? UiState.Success)?.data?.size ?: 0,
                                manpowerCount = (manpowerState as? UiState.Success)?.data?.size ?: 0,
                                workTaskCount = workTasksList.size,
                                flaggedNoticeCount = flaggedOpenNotices.size,
                                latestNoticeTitle = latestFlaggedNotice?.let { "${it.title} (${it.assigneeName.ifBlank { "Officer" }})" }.orEmpty(),
                                pendingAccessCount = pendingAccessCount,
                                chatMessageCount = chatList.size,
                                openComplaintCount = openComplaintCount,
                                onOpenBlastGrn = { showBlastScreen = true },
                                onOpenManpower = { showManpowerScreen = true },
                                onOpenWorkTasks = { showWorkScreen = true },
                                onOpenTeamAccess = { showTeamAccess = true },
                                onOpenTeamChat = { showTeamChat = true }
                            )
                            1 -> SafetyScreen(
                                currentUserId = user.uid,
                                isSupervisor = viewModel.isSupervisor,
                                isSubmitting = isSubmitting,
                                state = safetyState,
                                sharedAlertsState = sharedAlertsState,
                                onAddReport = viewModel::addSafetyReport,
                                onUpdateStatus = viewModel::updateSafetyStatus,
                                onDeleteReport = viewModel::deleteSafetyReport,
                                onExportSafetyCsv = {
                                    val safetyList = (safetyState as? UiState.Success)?.data.orEmpty()
                                    shareCsvResult(
                                        "BD_Safety_Log",
                                        "Safety Data Log CSV",
                                        CsvExportHelper.buildSafetyCsv(safetyList)
                                    )
                                }
                            )
                            2 -> ComplianceScreen(
                                currentUserId = user.uid,
                                isSupervisor = viewModel.isSupervisor,
                                isSubmitting = isSubmitting,
                                state = complianceState,
                                onAddCheck = viewModel::addComplianceCheck,
                                onDeleteCheck = viewModel::deleteComplianceCheck
                            )
                            3 -> ToolsScreen(
                                currentUserId = user.uid,
                                isSupervisor = viewModel.isSupervisor,
                                isSubmitting = isSubmitting,
                                state = toolsState,
                                onAddTool = viewModel::addToolAsset,
                                onCycleTag = viewModel::updateToolTag,
                                onDeleteTool = viewModel::deleteToolAsset
                            )
                            else -> DispatchScreen(
                                currentUserId = user.uid,
                                isSupervisor = viewModel.isSupervisor,
                                isSubmitting = isSubmitting,
                                state = dispatchState,
                                onAddDispatch = viewModel::addDispatch,
                                onAdvanceStatus = viewModel::advanceDispatch,
                                onDeleteDispatch = viewModel::deleteDispatch
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExportSheet) {
        val shifts = (shiftLogsState as? UiState.Success)?.data.orEmpty()
        val safety = (safetyState as? UiState.Success)?.data.orEmpty()
        val compliance = (complianceState as? UiState.Success)?.data.orEmpty()
        val tools = (toolsState as? UiState.Success)?.data.orEmpty()
        val dispatches = (dispatchState as? UiState.Success)?.data.orEmpty()
        val blastReports = (blastState as? UiState.Success)?.data.orEmpty()
        val manpowerRecords = (manpowerState as? UiState.Success)?.data.orEmpty()

        ExportCsvSheet(
            shiftCount = shifts.size,
            safetyCount = safety.size,
            complianceCount = compliance.size,
            toolsCount = tools.size,
            dispatchCount = dispatches.size,
            extraCount = blastReports.size + manpowerRecords.size + workTasksList.size,
            onDismiss = { showExportSheet = false },
            onOpenMasterTable = {
                showExportSheet = false
                showMasterSheet = true
            },
            onShareExcel = {
                showExportSheet = false
                ExcelWorkbookHelper.shareWorkbook(context, shifts, safety, compliance, tools, dispatches, blastReports, manpowerRecords, workTasksList)
                    .onFailure { scope.launch { snackbarHostState.showSnackbar("Excel export failed: ${it.localizedMessage}") } }
            },
            onShareMasterSingleCsv = {
                showExportSheet = false
                val masterRows = buildMasterRegisterRows(shifts, safety, compliance, tools, dispatches, blastReports, manpowerRecords, workTasksList)
                ExcelWorkbookHelper.shareMasterCsv(context, masterRows)
                    .onFailure { scope.launch { snackbarHostState.showSnackbar("CSV export failed: ${it.localizedMessage}") } }
            },
            onExportFull = {
                showExportSheet = false
                shareCsvResult(
                    "BD_Operations_Pack",
                    "Black Diamond Operations Report Pack",
                    CsvExportHelper.buildFullPackCsv(shifts, safety, compliance, tools, dispatches)
                )
            },
            onExportShifts = {
                showExportSheet = false
                shareCsvResult("BD_Attendance", "Daily Shift Attendance", CsvExportHelper.buildShiftCsv(shifts))
            },
            onExportSafety = {
                showExportSheet = false
                shareCsvResult("BD_Safety_Reports", "Safety & Near-Miss Log", CsvExportHelper.buildSafetyCsv(safety))
            },
            onExportCompliance = {
                showExportSheet = false
                shareCsvResult("BD_Compliance", "Compliance Audit Report", CsvExportHelper.buildComplianceCsv(compliance))
            },
            onExportTools = {
                showExportSheet = false
                shareCsvResult("BD_Tools_Tags", "Tools Inspection & Tagging Register", CsvExportHelper.buildToolsCsv(tools))
            },
            onExportDispatches = {
                showExportSheet = false
                shareCsvResult("BD_SME_Dispatch", "SME Explosives Dispatch Log", CsvExportHelper.buildDispatchCsv(dispatches))
            }
        )
    }

    if (showProfileSheet) {
        ProfileSheet(
            profile = currentProfile,
            fallbackName = memberDisplayName,
            email = user.email.orEmpty(),
            isSupervisor = viewModel.isSupervisor,
            isSubmitting = isSubmitting,
            onDismiss = { showProfileSheet = false },
            onSave = { name, empCode, zone, shift ->
                viewModel.updateProfile(name, empCode, zone, shift)
                showProfileSheet = false
            },
            onSignOut = {
                showProfileSheet = false
                signOut(credentialManager = credentialManager, scope = scope, onSignOutComplete = onSignedOut)
            }
        )
    }

    if (showSupabaseSheet) {
        val roster = (rosterState as? UiState.Success)?.data.orEmpty()
        val shifts = (shiftLogsState as? UiState.Success)?.data.orEmpty()
        val safety = (safetyState as? UiState.Success)?.data.orEmpty()
        val compliance = (complianceState as? UiState.Success)?.data.orEmpty()
        val tools = (toolsState as? UiState.Success)?.data.orEmpty()
        val dispatches = (dispatchState as? UiState.Success)?.data.orEmpty()
        val blastList = (blastState as? UiState.Success)?.data.orEmpty()
        val manpowerList = (manpowerState as? UiState.Success)?.data.orEmpty()
        val online = isDeviceOnline(context)
        val photoCount = safety.count { it.photoBase64.isNotBlank() } +
            tools.count { it.photoBase64.isNotBlank() } +
            chatList.count { it.photoBase64.isNotBlank() }

        SupabaseSyncSheet(
            projectInfo = viewModel.supabaseProjectInfo,
            state = supabaseState,
            isOnline = online,
            memberCount = roster.size.coerceAtLeast(if (currentProfile != null) 1 else 0),
            shiftCount = shifts.size,
            safetyCount = safety.size,
            complianceCount = compliance.size,
            toolsCount = tools.size,
            dispatchCount = dispatches.size,
            blastCount = blastList.size,
            manpowerCount = manpowerList.size,
            workTaskCount = workTasksList.size,
            chatCount = chatList.size,
            photoCount = photoCount,
            onDismiss = { showSupabaseSheet = false },
            onTestConnection = {
                if (isDeviceOnline(context)) {
                    viewModel.checkSupabaseConnection(emitToast = true)
                } else {
                    scope.launch { snackbarHostState.showSnackbar("No internet connection. Please turn on Wi-Fi or mobile data.") }
                }
            },
            onSyncAll = {
                if (isDeviceOnline(context)) {
                    viewModel.syncAllToSupabase()
                } else {
                    scope.launch { snackbarHostState.showSnackbar("No internet connection. Please reconnect before syncing.") }
                }
            }
        )
    }
}

private fun isDeviceOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportCsvSheet(
    shiftCount: Int,
    safetyCount: Int,
    complianceCount: Int,
    toolsCount: Int,
    dispatchCount: Int,
    extraCount: Int = 0,
    onDismiss: () -> Unit,
    onOpenMasterTable: () -> Unit,
    onShareExcel: () -> Unit,
    onShareMasterSingleCsv: () -> Unit,
    onExportFull: () -> Unit,
    onExportShifts: () -> Unit,
    onExportSafety: () -> Unit,
    onExportCompliance: () -> Unit,
    onExportTools: () -> Unit,
    onExportDispatches: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val total = shiftCount + safetyCount + complianceCount + toolsCount + dispatchCount + extraCount
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FormSheetHeader(
                title = "Excel Database & Export",
                subtitle = "9-sheet .xlsx workbook covering all BDEPL safety and site logs"
            )
            HorizontalDivider()
            Button(
                onClick = onShareExcel,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("export_excel_xlsx")
            ) {
                Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share Excel Workbook (.xlsx · 9 Sheets)")
            }
            OutlinedButton(
                onClick = onOpenMasterTable,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("open_master_table_from_sheet")
            ) {
                Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Master Register ($total records)")
            }
            ExportOptionRow("Unified Master Register CSV", "$total combined rows", onShareMasterSingleCsv)
            ExportOptionRow("Full Operations Pack CSV", "Combined text export", onExportFull)
            ExportOptionRow("Shift Attendance", "$shiftCount records", onExportShifts)
            ExportOptionRow("Safety & Near-Miss Logs", "$safetyCount reports", onExportSafety)
            ExportOptionRow("Compliance Audits", "$complianceCount audits", onExportCompliance)
            ExportOptionRow("Tools & Tagging Register", "$toolsCount tools", onExportTools)
            ExportOptionRow("SME Dispatch Log", "$dispatchCount trips", onExportDispatches)
        }
    }
}

@Composable
private fun ExportOptionRow(title: String, countLabel: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(countLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.Download, contentDescription = "Share CSV", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSheet(
    profile: UserProfile?,
    fallbackName: String,
    email: String,
    isSupervisor: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, ZoneOption, ShiftOption) -> Unit,
    onSignOut: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var displayName by remember(profile) { mutableStateOf(profile?.displayName?.ifBlank { fallbackName } ?: fallbackName) }
    var empCode by remember(profile) { mutableStateOf(profile?.employeeCode.orEmpty()) }
    var zone by remember(profile) { mutableStateOf(ZoneOption.fromRaw(profile?.assignedZone ?: ZoneOption.PLANT_10KM.code)) }
    var shift by remember(profile) { mutableStateOf(ShiftOption.fromRaw(profile?.shiftPreference ?: ShiftOption.SHIFT_A.code)) }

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
                    title = "My Profile",
                    subtitle = email,
                    modifier = Modifier.weight(1f)
                )
                StatusBadge(
                    label = if (isSupervisor) "Administrator" else JobRole.fromRaw(profile?.jobRole ?: JobRole.OPERATOR.code).label,
                    tone = if (isSupervisor) BadgeTone.CAUTION else BadgeTone.INFO
                )
            }
            HorizontalDivider()
            if (!profile?.spNumber.isNullOrBlank() || !profile?.workOrderNo.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (!profile?.spNumber.isNullOrBlank()) {
                            Text("SP Number: ${profile?.spNumber}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (!profile?.workOrderNo.isNullOrBlank()) {
                            Text("Work Order No.: ${profile?.workOrderNo}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 80) displayName = it },
                label = { Text("Full Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
            )
            OutlinedTextField(
                value = empCode,
                onValueChange = { if (it.length <= 32) empCode = it.uppercase() },
                label = { Text("Employee / Gate Pass ID (optional)") },
                placeholder = { Text("e.g., BDE-007") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Default Duty Zone", style = MaterialTheme.typography.titleSmall)
            ZoneSelectorRow(selected = zone, onSelect = { zone = it })
            Text("Default Shift", style = MaterialTheme.typography.titleSmall)
            ShiftSelectorRow(selected = shift, onSelect = { shift = it })
            Button(
                onClick = { onSave(displayName, empCode, zone, shift) },
                enabled = displayName.trim().length >= 2 && !isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("save_profile_button")
            ) {
                Text("Save Profile")
            }
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sign_out))
            }
        }
    }
}
