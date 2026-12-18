package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AppWipeSessionCleaner
import com.example.auth.AuthActionMode
import com.example.auth.AuthFlowUiState
import com.example.auth.FirebaseAuthCoordinator
import com.example.auth.LocalAuthSession
import com.example.auth.SessionTokenManager
import com.example.data.AccountRepository
import com.example.data.PersistedUserState
import com.example.data.PreferencesRepository
import com.example.data.SubmissionRepository
import com.example.model.AppStrings
import com.example.model.GlobalLanguage
import com.example.social.SocialSdkDispatcher
import com.example.ui.MadarViewModel
import com.example.ui.components.PermanentAccountDeletionDialog
import com.example.ui.components.ProfileEditSheet
import com.example.ui.components.SecureSignOutDialog
import com.example.ui.components.SessionTopBar
import com.example.ui.components.VaultBackdrop
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SessionsScreen
import com.example.ui.screens.SignUpScreen
import com.example.ui.theme.MadarTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

private enum class RootScreen {
    AUTH,
    SIGN_UP,
    HOME
}

private object SessionRoutes {
    const val PROFILE = "profile"
    const val SESSIONS = "sessions"
}

private data class SessionDestination(
    val route: String,
    val labelAr: String,
    val labelEn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val sessionDestinations = listOf(
    SessionDestination(
        route = SessionRoutes.PROFILE,
        labelAr = "الملف الشخصي",
        labelEn = "Profile",
        selectedIcon = Icons.Filled.AccountCircle,
        unselectedIcon = Icons.Outlined.AccountCircle
    ),
    SessionDestination(
        route = SessionRoutes.SESSIONS,
        labelAr = "إدارة الجلسات",
        labelEn = "Sessions",
        selectedIcon = Icons.Filled.Security,
        unselectedIcon = Icons.Outlined.Security
    )
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MadarRootApp()
        }
    }

    @Deprecated("Required for social SDK activity result forwarding")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        SocialSdkDispatcher.handleActivityResult(requestCode, resultCode, data)
    }
}

@Composable
fun MadarRootApp(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
    val sessionTokenManager = remember(context) { SessionTokenManager(context.applicationContext) }
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    val persisted by prefsRepo.userState.collectAsStateWithLifecycle(initialValue = PersistedUserState())
    val savedSession by sessionTokenManager.sessionFlow.collectAsStateWithLifecycle(initialValue = null)
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val suppressSilentOnLaunch = remember { AppWipeSessionCleaner.shouldSuppressSilentSignIn() }
    var rootScreen by rememberSaveable {
        mutableStateOf(
            if (!suppressSilentOnLaunch && auth.currentUser != null) RootScreen.HOME else RootScreen.AUTH
        )
    }
    var signUpReturnScreen by rememberSaveable { mutableStateOf(RootScreen.AUTH) }
    var skippedToHome by rememberSaveable { mutableStateOf(false) }
    var justSignedOut by rememberSaveable { mutableStateOf(false) }
    var justDeletedAccount by rememberSaveable { mutableStateOf(false) }
    var lastAuthSuccess by remember { mutableStateOf<AuthFlowUiState.Success?>(null) }

    val systemDark = isSystemInDarkTheme()
    val isDark = persisted.darkTheme ?: systemDark
    val layoutDirection = if (persisted.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val rootScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val wiped = AppWipeSessionCleaner.ensureCleanSessionOnStartup(
            context = context.applicationContext,
            auth = auth,
            credentialManager = credentialManager,
            sessionTokenManager = sessionTokenManager
        )
        if (wiped) {
            justSignedOut = false
            justDeletedAccount = false
            skippedToHome = false
            lastAuthSuccess = null
            rootScreen = RootScreen.AUTH
        }
    }

    LaunchedEffect(currentUser?.uid) {
        val activeUser = currentUser
        if (activeUser != null) {
            skippedToHome = false
            justSignedOut = false
            justDeletedAccount = false
            AppWipeSessionCleaner.clearSilentSignInSuppression()
            val sentinelId = AppWipeSessionCleaner.getOrCreateInstallSentinel(context.applicationContext)
            runCatching { sessionTokenManager.persistFirebaseUser(activeUser, sentinelId) }
            rootScreen = RootScreen.HOME
        } else if (rootScreen == RootScreen.HOME && !skippedToHome) {
            rootScreen = RootScreen.AUTH
        }
    }

    val performFullSignOut: () -> Unit = {
        rootScope.launch {
            justSignedOut = true
            justDeletedAccount = false
            lastAuthSuccess = null
            skippedToHome = false
            FirebaseAuthCoordinator.signOutAndClearSession(
                credentialManager = credentialManager,
                sessionTokenManager = sessionTokenManager,
                auth = auth
            )
            rootScreen = RootScreen.AUTH
        }
    }

    val onAccountDeletedComplete: () -> Unit = {
        justDeletedAccount = true
        justSignedOut = true
        lastAuthSuccess = null
        skippedToHome = false
        rootScreen = RootScreen.AUTH
    }

    val onLocalSessionsWipedComplete: () -> Unit = {
        justDeletedAccount = false
        justSignedOut = true
        lastAuthSuccess = null
        skippedToHome = false
        rootScreen = RootScreen.AUTH
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MadarTheme(darkTheme = isDark) {
            Box(modifier = Modifier.fillMaxSize()) {
                VaultBackdrop(isDark = isDark)

                Crossfade(
                    targetState = rootScreen,
                    label = "madar_session_root_screen",
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1f)
                ) { screen ->
                    when (screen) {
                        RootScreen.AUTH -> {
                            AuthScreen(
                                language = persisted.language,
                                isDark = isDark,
                                justSignedOut = justSignedOut,
                                justDeletedAccount = justDeletedAccount,
                                skipSilentSignIn = AppWipeSessionCleaner.shouldSuppressSilentSignIn(),
                                onConsumeSignedOutNotice = {
                                    justSignedOut = false
                                    justDeletedAccount = false
                                },
                                onCycleLanguage = {
                                    val entries = GlobalLanguage.entries
                                    val next = entries[(entries.indexOf(persisted.language) + 1) % entries.size]
                                    rootScope.launch { prefsRepo.setLanguage(next) }
                                },
                                onToggleTheme = {
                                    rootScope.launch { prefsRepo.setDarkTheme(!isDark) }
                                },
                                onAuthSuccess = { successState ->
                                    justSignedOut = false
                                    justDeletedAccount = false
                                    skippedToHome = false
                                    lastAuthSuccess = successState
                                    rootScreen = RootScreen.HOME
                                },
                                onOpenCreateAccount = {
                                    justSignedOut = false
                                    justDeletedAccount = false
                                    signUpReturnScreen = RootScreen.AUTH
                                    rootScreen = RootScreen.SIGN_UP
                                },
                                onSkipToHome = {
                                    justSignedOut = false
                                    justDeletedAccount = false
                                    skippedToHome = true
                                    rootScreen = RootScreen.HOME
                                }
                            )
                        }

                        RootScreen.SIGN_UP -> {
                            SignUpScreen(
                                language = persisted.language,
                                onBack = {
                                    rootScreen = signUpReturnScreen
                                },
                                onAuthSuccess = { successState ->
                                    justSignedOut = false
                                    justDeletedAccount = false
                                    skippedToHome = false
                                    lastAuthSuccess = successState
                                    rootScreen = RootScreen.HOME
                                }
                            )
                        }

                        RootScreen.HOME -> {
                            val user = currentUser
                            val uidKey = user?.uid ?: "guest_local"
                            key(uidKey) {
                                val viewModel: MadarViewModel = viewModel(
                                    key = uidKey,
                                    factory = viewModelFactory {
                                        initializer {
                                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                                "APPLICATION_KEY missing from CreationExtras"
                                            }
                                            val firestore = if (user != null) {
                                                runCatching {
                                                    val databaseId = app.getString(R.string.firestore_database_id)
                                                    FirebaseFirestore.getInstance(databaseId)
                                                }.getOrNull()
                                            } else {
                                                null
                                            }
                                            val repo = firestore?.let { SubmissionRepository(it, auth) }
                                            val accountRepo = firestore?.let {
                                                AccountRepository(
                                                    appContext = app.applicationContext,
                                                    db = it,
                                                    auth = auth,
                                                    prefsRepo = PreferencesRepository(app.applicationContext),
                                                    sessionTokenManager = SessionTokenManager(app.applicationContext)
                                                )
                                            }
                                            MadarViewModel(
                                                app = app,
                                                currentUserId = user?.uid ?: "",
                                                defaultAuthorName = user?.displayName ?: "",
                                                prefsRepo = PreferencesRepository(app.applicationContext),
                                                submissionRepo = repo,
                                                accountRepo = accountRepo
                                            )
                                        }
                                    }
                                )
                                SessionHubWorkspace(
                                    viewModel = viewModel,
                                    isSignedIn = user != null,
                                    userEmail = user?.email.orEmpty(),
                                    savedSession = savedSession,
                                    credentialManager = credentialManager,
                                    initialAuthSuccess = lastAuthSuccess,
                                    onConsumeAuthSuccess = { lastAuthSuccess = null },
                                    onSignOut = performFullSignOut,
                                    onAccountDeleted = onAccountDeletedComplete,
                                    onLocalSessionsWiped = onLocalSessionsWipedComplete,
                                    onRequestAuthScreen = {
                                        skippedToHome = false
                                        justSignedOut = false
                                        justDeletedAccount = false
                                        rootScreen = RootScreen.AUTH
                                    },
                                    onRequestSignUpScreen = {
                                        justSignedOut = false
                                        justDeletedAccount = false
                                        signUpReturnScreen = RootScreen.HOME
                                        rootScreen = RootScreen.SIGN_UP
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

@Composable
fun SessionHubWorkspace(
    viewModel: MadarViewModel,
    isSignedIn: Boolean,
    userEmail: String,
    savedSession: LocalAuthSession?,
    credentialManager: CredentialManager?,
    initialAuthSuccess: AuthFlowUiState.Success?,
    onConsumeAuthSuccess: () -> Unit,
    onSignOut: () -> Unit,
    onAccountDeleted: () -> Unit,
    onLocalSessionsWiped: () -> Unit,
    onRequestAuthScreen: () -> Unit,
    onRequestSignUpScreen: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDark = uiState.persisted.darkTheme ?: systemDark
    val isRtl = uiState.language.isRtl
    val strings = AppStrings.of(uiState.language)

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: SessionRoutes.PROFILE

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var showSecureSignOutDialog by rememberSaveable { mutableStateOf(false) }
    var showEditProfileSheet by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccountDialog by rememberSaveable { mutableStateOf(false) }

    val resolvedUserName = uiState.accountProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: uiState.accountSnapshot.authDisplayName.takeIf { it.isNotBlank() }
        ?: savedSession?.displayName?.takeIf { it.isNotBlank() }
        ?: uiState.effectiveAuthorName

    LaunchedEffect(initialAuthSuccess?.uid) {
        val authSuccess = initialAuthSuccess
        if (authSuccess != null) {
            val base = if (authSuccess.isNewUser || authSuccess.mode == AuthActionMode.CREATE_ACCOUNT) {
                strings.authSuccessCreateAccount
            } else {
                strings.authSuccessSignIn
            }
            val userLabel = authSuccess.displayName.ifBlank { authSuccess.email }
            val fullMsg = if (userLabel.isNotBlank()) "$base • $userLabel" else base
            viewModel.showMessage(fullMsg)
            onConsumeAuthSuccess()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ) {
                        sessionDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = if (isRtl) dest.labelAr else dest.labelEn
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_bar_${dest.route}")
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
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        sessionDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = if (isRtl) dest.labelAr else dest.labelEn
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_rail_${dest.route}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    SessionTopBar(
                        language = uiState.language,
                        isDark = isDark,
                        isSignedIn = isSignedIn,
                        userName = resolvedUserName,
                        onCycleLanguage = {
                            val entries = GlobalLanguage.entries
                            val next = entries[(entries.indexOf(uiState.language) + 1) % entries.size]
                            viewModel.setLanguage(next)
                        },
                        onToggleTheme = { viewModel.toggleDarkTheme(isDark) },
                        onSignInClick = onRequestAuthScreen,
                        onSignOutClick = { showSecureSignOutDialog = true }
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = SessionRoutes.PROFILE
                        ) {
                            composable(SessionRoutes.PROFILE) {
                                ProfileScreen(
                                    language = uiState.language,
                                    isSignedIn = isSignedIn,
                                    userEmail = userEmail,
                                    defaultDisplayName = uiState.effectiveAuthorName,
                                    accountProfile = uiState.accountProfile,
                                    accountSnapshot = uiState.accountSnapshot,
                                    savedSession = savedSession,
                                    onSignInClick = onRequestAuthScreen,
                                    onCreateAccountClick = onRequestSignUpScreen,
                                    onSecureSignOutClick = { showSecureSignOutDialog = true },
                                    onOpenEditProfileClick = { showEditProfileSheet = true },
                                    onOpenDeleteAccountClick = { showDeleteAccountDialog = true },
                                    onCopyUid = {
                                        viewModel.showMessage(
                                            if (isRtl) "تم نسخ معرّف الحساب" else "Account UID copied"
                                        )
                                    }
                                )
                            }

                            composable(SessionRoutes.SESSIONS) {
                                SessionsScreen(
                                    language = uiState.language,
                                    isSignedIn = isSignedIn,
                                    userName = resolvedUserName,
                                    userEmail = userEmail,
                                    savedSession = savedSession,
                                    isWipingSessions = uiState.accountManagement.isWipingAllLocalSessions,
                                    onSignInClick = onRequestAuthScreen,
                                    onCreateAccountClick = onRequestSignUpScreen,
                                    onSecureSignOutClick = { showSecureSignOutDialog = true },
                                    onWipeAllLocalSessions = {
                                        viewModel.wipeAllLocalSessions(
                                            credentialManager = credentialManager,
                                            onWipeComplete = onLocalSessionsWiped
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

    if (showSecureSignOutDialog) {
        SecureSignOutDialog(
            language = uiState.language,
            userEmail = uiState.accountSnapshot.email.ifBlank { userEmail },
            onConfirmSecureSignOut = {
                showSecureSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSecureSignOutDialog = false }
        )
    }

    if (showEditProfileSheet && isSignedIn) {
        ProfileEditSheet(
            language = uiState.language,
            userEmail = userEmail,
            defaultDisplayName = uiState.effectiveAuthorName,
            accountProfile = uiState.accountProfile,
            accountSnapshot = uiState.accountSnapshot,
            accountState = uiState.accountManagement,
            onRequestProfileEditEmailCode = viewModel::requestProfileEditEmailCode,
            onVerifyProfileEditEmailCode = viewModel::verifyProfileEditEmailCode,
            onSaveProfile = { input ->
                viewModel.updateAccountProfile(input)
                showEditProfileSheet = false
            },
            onDismiss = { showEditProfileSheet = false }
        )
    }

    if (showDeleteAccountDialog && isSignedIn) {
        PermanentAccountDeletionDialog(
            language = uiState.language,
            userEmail = uiState.accountSnapshot.email.ifBlank { userEmail },
            availableChallenges = uiState.availableIdentityChallenges,
            deletionStep = uiState.accountManagement.deletionStep,
            isSendingEmailCode = uiState.accountManagement.isSendingDeletionEmailCode,
            emailSentTo = uiState.accountManagement.deletionEmailSentTo,
            errorMessage = uiState.accountManagement.deletionErrorMessage,
            onSendVerificationEmail = viewModel::sendDeletionVerificationEmail,
            onClearError = viewModel::clearDeletionError,
            onConfirmDelete = { verification ->
                viewModel.executePermanentAccountDeletion(
                    verification = verification,
                    hostContext = context,
                    credentialManager = credentialManager,
                    onAccountDeleted = {
                        showDeleteAccountDialog = false
                        onAccountDeleted()
                    }
                )
            },
            onDismiss = {
                showDeleteAccountDialog = false
                viewModel.clearDeletionError()
            }
        )
    }
}
