package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.firebase.attemptAutoSignIn
import com.example.core.firebase.signOutGoogle
import com.example.data.repository.FirestoreRepository
import com.example.ui.CloudSessionViewModel
import com.example.ui.CloudUiState
import com.example.ui.SkillgrahAiViewModel
import com.example.ui.SkillgrahViewModel
import com.example.ui.components.InlineStatusNotice
import com.example.ui.components.SkillgrahEmblemBadge
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.AiGuideSheet
import com.example.ui.screens.BookingsScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MentorScreen
import com.example.ui.screens.ProfileAndAuthScreen
import com.example.ui.screens.ServerSettingsDialog
import com.example.ui.screens.SkillDetailScreen
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.BrandPurpleSoft
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.MutedInk
import com.example.ui.theme.SoftSurface
import com.example.ui.theme.WarmPaper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

object SkillgrahRoutes {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val SKILL_DETAIL = "skill/{skillId}"
    const val MENTOR = "mentor"
    const val BOOKINGS = "bookings"
    const val PROFILE = "profile"
    const val ADMIN = "admin"

    fun skillDetail(skillId: String): String = "skill/$skillId"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    NavTab(SkillgrahRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavTab(SkillgrahRoutes.EXPLORE, "Explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    NavTab(SkillgrahRoutes.MENTOR, "Mentor", Icons.Filled.School, Icons.Outlined.School),
    NavTab(SkillgrahRoutes.BOOKINGS, "Bookings", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavTab(SkillgrahRoutes.PROFILE, "Account", Icons.Filled.Person, Icons.Outlined.Person)
)

@Composable
fun SkillgrahApp(
    viewModel: SkillgrahViewModel,
    aiViewModel: SkillgrahAiViewModel,
    firestoreRepo: FirestoreRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var cloudAuthError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            firebaseUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (firebaseUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { firebaseUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val cloudProfileState = firebaseUser?.let { user ->
        key(user.uid) {
            val cloudVm: CloudSessionViewModel = viewModel(
                key = user.uid,
                factory = CloudSessionViewModel.Factory(
                    userId = user.uid,
                    displayName = user.displayName.orEmpty(),
                    email = user.email.orEmpty(),
                    firestoreRepo = firestoreRepo
                )
            )
            val state by cloudVm.profileState.collectAsStateWithLifecycle()
            state
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val connectionMode by viewModel.connectionMode.collectAsStateWithLifecycle()
    val lastSyncMs by viewModel.lastSyncMs.collectAsStateWithLifecycle()
    val serverUrlInput by viewModel.serverUrlInput.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val allSkills by viewModel.skills.collectAsStateWithLifecycle()
    val filteredSkills by viewModel.filteredSkills.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val publicMentors by viewModel.publicMentors.collectAsStateWithLifecycle()
    val savedMentors by viewModel.savedMentors.collectAsStateWithLifecycle()
    val outbox by viewModel.pendingOutbox.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val myApps by viewModel.myApplications.collectAsStateWithLifecycle()
    val myGrants by viewModel.myGrants.collectAsStateWithLifecycle()
    val myAvailability by viewModel.myAvailability.collectAsStateWithLifecycle()
    val bookings by viewModel.bookings.collectAsStateWithLifecycle()
    val enquiryStatusResult by viewModel.enquiryStatusResult.collectAsStateWithLifecycle()
    val adminOverview by viewModel.adminOverview.collectAsStateWithLifecycle()
    val adminApps by viewModel.adminApplications.collectAsStateWithLifecycle()
    val adminGrants by viewModel.adminGrants.collectAsStateWithLifecycle()
    val adminEnquiries by viewModel.adminEnquiries.collectAsStateWithLifecycle()
    val adminReports by viewModel.adminSafetyReports.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val aiGuidanceState by aiViewModel.guidanceState.collectAsStateWithLifecycle()
    val aiPlanState by aiViewModel.planState.collectAsStateWithLifecycle()

    var showServerSettings by remember { mutableStateOf(false) }
    var showAiGuide by remember { mutableStateOf(false) }

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (showServerSettings) {
        ServerSettingsDialog(
            currentUrl = serverUrlInput,
            connectionMode = connectionMode,
            lastSyncMs = lastSyncMs,
            onSaveAndConnect = { viewModel.saveServerUrlAndSync(it) },
            onSwitchToDemoPreview = { viewModel.saveServerUrlAndSync("") },
            onDismiss = { showServerSettings = false }
        )
    }

    if (showAiGuide) {
        AiGuideSheet(
            skills = allSkills,
            guidanceState = aiGuidanceState,
            planState = aiPlanState,
            onAskGuide = { q -> aiViewModel.askGuide(q, allSkills) },
            onBuildPlan = { g -> aiViewModel.buildWeeklyPlan(g, allSkills) },
            onOpenSkill = { skillId -> navController.navigate(SkillgrahRoutes.skillDetail(skillId)) },
            onDismiss = { showAiGuide = false }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmPaper)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = WarmPaper,
            contentWindowInsets = WindowInsets.safeDrawing,
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { showAiGuide = true },
                    icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                    text = { Text("Skill Guide") },
                    containerColor = BrandPurple,
                    contentColor = SoftSurface,
                    modifier = Modifier.testTag("ai_guide_fab")
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = SoftSurface,
                        contentColor = DeepNavy,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentDest?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BrandPurple,
                                    selectedTextColor = BrandPurple,
                                    indicatorColor = BrandPurpleSoft,
                                    unselectedIconColor = MutedInk,
                                    unselectedTextColor = MutedInk
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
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
                if (useRail) {
                    NavigationRail(
                        containerColor = SoftSurface,
                        header = {
                            Box(modifier = Modifier.padding(top = 12.dp, bottom = 16.dp)) {
                                SkillgrahEmblemBadge(size = 38.dp)
                            }
                        }
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentDest?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = BrandPurple,
                                    selectedTextColor = BrandPurple,
                                    indicatorColor = BrandPurpleSoft,
                                    unselectedIconColor = MutedInk,
                                    unselectedTextColor = MutedInk
                                )
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    banner?.let { msg ->
                        InlineStatusNotice(
                            message = msg,
                            onDismiss = { viewModel.dismissBanner() },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    NavHost(
                        navController = navController,
                        startDestination = SkillgrahRoutes.HOME,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        composable(SkillgrahRoutes.HOME) {
                            HomeScreen(
                                categories = categories,
                                skills = allSkills,
                                connectionMode = connectionMode,
                                pendingOutboxCount = outbox.size,
                                onExploreAll = {
                                    viewModel.clearFilters()
                                    navigateTab(SkillgrahRoutes.EXPLORE)
                                },
                                onSelectCategory = { slug ->
                                    viewModel.clearFilters()
                                    viewModel.updateFilterCategory(slug)
                                    navigateTab(SkillgrahRoutes.EXPLORE)
                                },
                                onOpenMentor = { navigateTab(SkillgrahRoutes.MENTOR) },
                                onOpenSettings = { showServerSettings = true }
                            )
                        }

                        composable(SkillgrahRoutes.EXPLORE) {
                            ExploreScreen(
                                categories = categories,
                                skills = filteredSkills,
                                filter = filter,
                                connectionMode = connectionMode,
                                pendingOutboxCount = outbox.size,
                                onQueryChange = viewModel::updateFilterQuery,
                                onCategoryChange = viewModel::updateFilterCategory,
                                onLevelChange = viewModel::updateFilterLevel,
                                onFormatChange = viewModel::updateFilterFormat,
                                onDurationChange = viewModel::updateFilterDuration,
                                onClearFilters = viewModel::clearFilters,
                                onSelectSkill = { skill ->
                                    navController.navigate(SkillgrahRoutes.skillDetail(skill.id))
                                },
                                onOpenSettings = { showServerSettings = true }
                            )
                        }

                        composable(
                            route = SkillgrahRoutes.SKILL_DETAIL,
                            arguments = listOf(navArgument("skillId") { type = NavType.StringType })
                        ) { entry ->
                            val skillId = entry.arguments?.getString("skillId").orEmpty()
                            val skill = allSkills.firstOrNull { it.id == skillId }
                            if (skill != null) {
                                SkillDetailScreen(
                                    skill = skill,
                                    publicMentors = publicMentors,
                                    savedMentorIds = savedMentors.map { it.mentorId }.toSet(),
                                    currentUser = currentUser,
                                    connectionMode = connectionMode,
                                    isBusy = isBusy,
                                    onBack = { navController.popBackStack() },
                                    onToggleSaveMentor = viewModel::toggleSaveMentor,
                                    onSubmitEnquiry = { n, c, f, l, m ->
                                        viewModel.submitEnquiry(skill.id, n, c, f, l, m)
                                    },
                                    onCreateBooking = { mentorId, fmt, slot, note ->
                                        viewModel.createBooking(mentorId, skill.id, skill.level, fmt, slot, note)
                                    },
                                    onReportTarget = { navigateTab(SkillgrahRoutes.PROFILE) }
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                                    Text("Skill not found in current catalogue.", style = MaterialTheme.typography.bodyLarge, color = DeepNavy)
                                }
                            }
                        }

                        composable(SkillgrahRoutes.MENTOR) {
                            MentorScreen(
                                currentUser = currentUser,
                                categories = categories,
                                skills = allSkills,
                                myApplications = myApps,
                                myGrants = myGrants,
                                myAvailability = myAvailability,
                                connectionMode = connectionMode,
                                pendingOutboxCount = outbox.size,
                                isBusy = isBusy,
                                onSubmitApplication = viewModel::submitMentorApplication,
                                onAddAvailability = viewModel::addAvailability,
                                onOpenSettings = { showServerSettings = true }
                            )
                        }

                        composable(SkillgrahRoutes.BOOKINGS) {
                            BookingsScreen(
                                currentUser = currentUser,
                                bookings = bookings,
                                enquiryStatusResult = enquiryStatusResult,
                                connectionMode = connectionMode,
                                pendingOutboxCount = outbox.size,
                                isBusy = isBusy,
                                onLookupEnquiryStatus = viewModel::lookupEnquiryStatus,
                                onTransitionBooking = viewModel::transitionBooking,
                                onOpenSettings = { showServerSettings = true }
                            )
                        }

                        composable(SkillgrahRoutes.PROFILE) {
                            ProfileAndAuthScreen(
                                currentUser = currentUser,
                                firebaseUser = firebaseUser,
                                cloudProfileState = cloudProfileState,
                                cloudErrorMessage = cloudAuthError,
                                connectionMode = connectionMode,
                                pendingOutbox = outbox,
                                savedMentors = savedMentors,
                                notifications = notifications,
                                serverUrlInput = serverUrlInput,
                                isBusy = isBusy,
                                onGoogleAuthSuccess = {
                                    cloudAuthError = null
                                    firebaseUser = Firebase.auth.currentUser
                                },
                                onGoogleAuthError = { msg -> cloudAuthError = msg },
                                onGoogleSignOut = {
                                    signOutGoogle(credentialManager, scope) {
                                        cloudAuthError = null
                                        firebaseUser = null
                                    }
                                },
                                onLogin = { e, p -> viewModel.login(e, p) },
                                onRegister = { e, p, n, r, m -> viewModel.register(e, p, n, r, m) },
                                onLogout = viewModel::logout,
                                onRequestPasswordReset = viewModel::requestPasswordReset,
                                onRequestEmailVerification = viewModel::requestEmailVerification,
                                onSubmitGuardianConsent = viewModel::submitGuardianConsent,
                                onSubmitContact = viewModel::submitContact,
                                onSubmitSafetyReport = viewModel::submitSafetyReport,
                                onSaveServerUrl = viewModel::saveServerUrlAndSync,
                                onFlushOutbox = viewModel::flushOutbox,
                                onDiscardOutbox = viewModel::discardOutboxItem,
                                onOpenAdminConsole = {
                                    viewModel.loadAdminData()
                                    navController.navigate(SkillgrahRoutes.ADMIN)
                                },
                                onOpenSettings = { showServerSettings = true }
                            )
                        }

                        composable(SkillgrahRoutes.ADMIN) {
                            AdminConsoleScreen(
                                currentUser = currentUser,
                                connectionMode = connectionMode,
                                overview = adminOverview,
                                applications = adminApps,
                                grants = adminGrants,
                                enquiries = adminEnquiries,
                                safetyReports = adminReports,
                                auditLogs = auditLogs,
                                isBusy = isBusy,
                                onBack = { navController.popBackStack() },
                                onRefresh = viewModel::loadAdminData,
                                onScheduleInterview = viewModel::scheduleInterview,
                                onEvaluateInterview = viewModel::evaluateInterview,
                                onUpdateGrantDecision = viewModel::updateGrantDecision,
                                onUpdateEnquiryStatus = viewModel::updateEnquiryStatus
                            )
                        }
                    }
                }
            }
        }
    }
}
