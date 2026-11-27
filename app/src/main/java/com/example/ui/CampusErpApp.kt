package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.CampusAiRepository
import com.example.data.ErpRepository
import com.example.firebase.authStateFlow
import com.example.firebase.signOutUser
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CampusAiChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LeaveManagementScreen
import com.example.ui.screens.OnboardingProfileScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RecordsVaultScreen
import com.example.viewmodel.CampusAiViewModel
import com.example.viewmodel.CampusErpViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class ErpTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    LEAVE("Leave", Icons.Filled.EventNote, Icons.Outlined.EventNote),
    RECORDS("Records", Icons.Filled.Description, Icons.Outlined.Description),
    AI("AI Help", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

@Composable
fun CampusErpRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        // Unauthenticated gate: No Firestore ViewModels or listeners are created here.
        AuthScreen(onAuthSuccess = {})
    } else {
        // Key by UID so signing out or switching accounts cleanly disposes old ViewModels & listeners.
        key(user.uid) {
            AuthenticatedErpWorkspace(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                userDisplayName = user.displayName.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedErpWorkspace(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val erpViewModel: CampusErpViewModel = viewModel(
        key = "erp_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CampusErpViewModel(
                    repository = ErpRepository(db),
                    aiRepository = CampusAiRepository(),
                    currentUserId = currentUserId,
                    currentUserEmail = userEmail,
                    currentUserDisplayName = userDisplayName
                )
            }
        }
    )

    val aiViewModel: CampusAiViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CampusAiViewModel(
                    erpRepository = ErpRepository(db),
                    aiRepository = CampusAiRepository(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by erpViewModel.profileState.collectAsStateWithLifecycle()
    val activeRole by erpViewModel.activePortalRole.collectAsStateWithLifecycle()
    val managedStudentsState by erpViewModel.managedStudentsState.collectAsStateWithLifecycle()
    val departmentMentorsState by erpViewModel.departmentMentorsState.collectAsStateWithLifecycle()
    val recordsState by erpViewModel.recordsState.collectAsStateWithLifecycle()
    val leavesState by erpViewModel.leavesState.collectAsStateWithLifecycle()
    val statusBanner by erpViewModel.statusBanner.collectAsStateWithLifecycle()
    val isBusy by erpViewModel.isActionBusy.collectAsStateWithLifecycle()
    val aiPulseState by erpViewModel.aiPulseState.collectAsStateWithLifecycle()

    val aiMessagesState by aiViewModel.messagesState.collectAsStateWithLifecycle()
    val aiStreamState by aiViewModel.streamState.collectAsStateWithLifecycle()
    val aiMode by aiViewModel.selectedMode.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val message = statusBanner
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            erpViewModel.clearStatusBanner()
        }
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Filled.Person,
                    title = "Could not load CampusERP profile",
                    message = pState.message
                )
            }
        }

        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                OnboardingProfileScreen(
                    defaultName = userDisplayName,
                    email = userEmail,
                    isBootstrapHod = erpViewModel.isBootstrapHodAdmin,
                    isBusy = isBusy,
                    onComplete = { name, dept, roll, sem ->
                        erpViewModel.completeOnboarding(name, dept, roll, sem)
                    }
                )
            } else {
                var currentTab by rememberSaveable { mutableStateOf(ErpTab.HOME) }
                val canSwitchRoles = erpViewModel.isBootstrapHodAdmin || profile.parsedRole == UserRole.HOD

                // BackHandler returns to Home tab from secondary tabs
                BackHandler(enabled = currentTab != ErpTab.HOME) {
                    currentTab = ErpTab.HOME
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    ErpTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useNavRail) {
                                NavigationRail(
                                    modifier = Modifier.fillMaxHeight(),
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    ErpTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                when (currentTab) {
                                    ErpTab.HOME -> DashboardScreen(
                                        profile = profile,
                                        activeRole = activeRole,
                                        canSwitchRoles = canSwitchRoles,
                                        managedStudentsState = managedStudentsState,
                                        departmentMentorsState = departmentMentorsState,
                                        recordsState = recordsState,
                                        leavesState = leavesState,
                                        aiPulseState = aiPulseState,
                                        onSwitchRole = erpViewModel::switchPortalPreview,
                                        onNavigateToLeave = { currentTab = ErpTab.LEAVE },
                                        onNavigateToRecords = { currentTab = ErpTab.RECORDS },
                                        onNavigateToAi = { currentTab = ErpTab.AI },
                                        onGenerateAiPulse = erpViewModel::generateAiDepartmentPulse,
                                        onAddStudent = erpViewModel::addDepartmentStudent,
                                        onRegisterMentor = erpViewModel::registerDepartmentMentor,
                                        onAssignMentor = erpViewModel::assignMentor,
                                        onUpdateStudentStats = erpViewModel::updateStudentStats
                                    )

                                    ErpTab.LEAVE -> LeaveManagementScreen(
                                        profile = profile,
                                        activeRole = activeRole,
                                        leavesState = leavesState,
                                        isBusy = isBusy,
                                        onApplyLeave = erpViewModel::submitLeaveApplication,
                                        onMentorDecision = erpViewModel::mentorReviewLeave,
                                        onHodDecision = erpViewModel::hodReviewLeave,
                                        onWithdrawLeave = erpViewModel::withdrawLeave,
                                        onPolishReason = erpViewModel::polishLeaveReasonWithAi
                                    )

                                    ErpTab.RECORDS -> RecordsVaultScreen(
                                        profile = profile,
                                        activeRole = activeRole,
                                        recordsState = recordsState,
                                        isBusy = isBusy,
                                        onAddRecord = erpViewModel::submitAcademicRecord,
                                        onReviewRecord = erpViewModel::reviewAcademicRecord,
                                        onDeleteRecord = erpViewModel::deleteRecord
                                    )

                                    ErpTab.AI -> CampusAiChatScreen(
                                        profile = profile,
                                        activeRole = activeRole,
                                        messagesState = aiMessagesState,
                                        streamState = aiStreamState,
                                        selectedMode = aiMode,
                                        onSelectMode = aiViewModel::setModelMode,
                                        onSendMessage = { prompt ->
                                            aiViewModel.sendMessage(prompt, profile, activeRole)
                                        },
                                        onClearHistory = aiViewModel::clearHistory,
                                        onDismissError = aiViewModel::dismissError
                                    )

                                    ErpTab.PROFILE -> ProfileScreen(
                                        profile = profile,
                                        activeRole = activeRole,
                                        onUpdateProfile = erpViewModel::updateProfile,
                                        onSignOut = {
                                            signOutUser(
                                                credentialManager = credentialManager,
                                                scope = scope
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
