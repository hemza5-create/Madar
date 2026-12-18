package com.example

import android.app.Application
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Share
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
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.AccountRepository
import com.example.data.PersistedUserState
import com.example.data.PreferencesRepository
import com.example.data.SubmissionRepository
import com.example.model.AppStrings
import com.example.model.GlobalLanguage
import com.example.model.VideoPlaybackQuality
import com.example.auth.AppWipeSessionCleaner
import com.example.auth.AuthActionMode
import com.example.auth.AuthFlowUiState
import com.example.auth.FirebaseAuthCoordinator
import com.example.auth.SessionTokenManager
import com.example.sharing.SocialShareManager
import com.example.social.SocialSdkDispatcher
import com.example.sync.BackgroundSyncScheduler
import com.example.ui.MadarViewModel
import com.example.ui.components.AccountManagementBottomSheet
import com.example.ui.components.AnimatedCosmicBackdrop
import com.example.ui.components.DirectShareBottomSheet
import com.example.ui.components.MadarTopHeader
import com.example.ui.components.SubmitContentBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.ImpactScreen
import com.example.ui.screens.ShareStudioScreen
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

private object Routes {
    const val EXPLORE = "explore"
    const val STUDIO = "studio"
    const val IMPACT = "impact"
    const val DETAIL = "detail/{itemId}"
    fun detail(itemId: String) = "detail/$itemId"
}

private data class TopDestination(
    val route: String,
    val labelAr: String,
    val labelEn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topDestinations = listOf(
    TopDestination(
        route = Routes.EXPLORE,
        labelAr = "استكشاف",
        labelEn = "Explore",
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore
    ),
    TopDestination(
        route = Routes.STUDIO,
        labelAr = "استوديو النشر",
        labelEn = "Share Studio",
        selectedIcon = Icons.Filled.Share,
        unselectedIcon = Icons.Outlined.Share
    ),
    TopDestination(
        route = Routes.IMPACT,
        labelAr = "الأثر",
        labelEn = "Impact",
        selectedIcon = Icons.Filled.AutoGraph,
        unselectedIcon = Icons.Outlined.AutoGraph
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
        BackgroundSyncScheduler.schedulePeriodicRefresh(applicationContext, enabled = true)
        setContent {
            MadarRootApp()
        }
    }

    @Deprecated("Required for Facebook SDK CallbackManager activity result forwarding")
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
                AnimatedCosmicBackdrop(isDark = isDark)

                Crossfade(
                    targetState = rootScreen,
                    label = "madar_root_screen",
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
                                    rootScreen = RootScreen.AUTH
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
                                MadarApp(
                                    viewModel = viewModel,
                                    isSignedIn = user != null,
                                    userEmail = user?.email.orEmpty(),
                                    hasSavedSessionToken = savedSession?.isActive == true,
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
fun MadarApp(
    viewModel: MadarViewModel,
    isSignedIn: Boolean = true,
    userEmail: String = "",
    hasSavedSessionToken: Boolean = false,
    credentialManager: CredentialManager? = null,
    initialAuthSuccess: AuthFlowUiState.Success? = null,
    onConsumeAuthSuccess: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onAccountDeleted: () -> Unit = {},
    onLocalSessionsWiped: () -> Unit = {},
    onRequestAuthScreen: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDark = uiState.persisted.darkTheme ?: systemDark
    val isArabic = uiState.isArabic
    val strings = AppStrings.of(uiState.language)

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.EXPLORE
    val isTopLevel = currentRoute in topDestinations.map { it.route }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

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
            floatingActionButton = {
                if (currentRoute == Routes.EXPLORE) {
                    ExtendedFloatingActionButton(
                        onClick = viewModel::openSubmitSheet,
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = if (isArabic) "إرسال محتوى جديد" else "Submit Content"
                            )
                        },
                        text = {
                            Text(
                                text = if (isArabic) "إرسال محتوى" else "Submit Content",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("submit_content_fab")
                    )
                }
            },
            bottomBar = {
                if (!isWideScreen && isTopLevel) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.42f else 0.58f)
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = when (dest.route) {
                                Routes.STUDIO -> strings.studioNav
                                Routes.IMPACT -> strings.impactNav
                                else -> strings.exploreNav
                            }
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
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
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
                if (isWideScreen && isTopLevel) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.42f else 0.58f),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = when (dest.route) {
                                Routes.STUDIO -> strings.studioNav
                                Routes.IMPACT -> strings.impactNav
                                else -> strings.exploreNav
                            }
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
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
                                ),
                                modifier = Modifier.testTag("nav_rail_${dest.route}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (isTopLevel) {
                        val subtitle = when (currentRoute) {
                            Routes.STUDIO -> strings.studioSubtitle
                            Routes.IMPACT -> strings.impactSubtitle
                            else -> strings.exploreSubtitle
                        }
                        MadarTopHeader(
                            title = strings.appName,
                            subtitle = subtitle,
                            language = uiState.language,
                            isDark = isDark,
                            onLanguageSelected = { viewModel.setLanguage(it) },
                            onToggleTheme = { viewModel.toggleDarkTheme(isDark) },
                            isSignedIn = isSignedIn,
                            userAvatarPath = uiState.accountProfile?.avatarPath,
                            onUserProfileClick = viewModel::openAccountManagementSheet,
                            onSignOutClick = {
                                if (isSignedIn) {
                                    onSignOut()
                                } else {
                                    onRequestAuthScreen()
                                }
                            }
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.EXPLORE
                        ) {
                            composable(Routes.EXPLORE) {
                                ExploreScreen(
                                    uiState = uiState,
                                    isWideScreen = isWideScreen,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onSelectType = viewModel::selectType,
                                    onSelectCategory = viewModel::selectCategory,
                                    onOpenItem = { item ->
                                        navController.navigate(Routes.detail(item.id))
                                    },
                                    onToggleLike = viewModel::toggleLike,
                                    onToggleSave = viewModel::toggleSave,
                                    onOpenShareSheet = viewModel::openShareSheet,
                                    onQuickSharePlatform = { item, platform ->
                                        val formatted = SocialShareManager.formatCaptionForPlatform(
                                            item = item,
                                            platform = platform,
                                            language = uiState.language,
                                            includeBilingualBridge = true
                                        )
                                        viewModel.executeDirectShare(item, platform, formatted, context)
                                    },
                                    onManualRefresh = viewModel::triggerManualRefresh,
                                    onToggleAutoRefresh = viewModel::toggleAutoRefresh,
                                    onOpenSubmitContent = viewModel::openSubmitSheet,
                                    onRefreshGlobalTrends = viewModel::refreshGlobalTrends,
                                    onPublishTrendGlobally = viewModel::publishTrendGlobally,
                                    onRunGlobalAutoPublishNow = viewModel::runGlobalAutoPublishCycleNow,
                                    onTogglePreferredTopic = viewModel::togglePreferredTopic,
                                    onRefreshLiveTrendingApi = viewModel::refreshLiveTrendingContent,
                                    onSelectNewsRegion = viewModel::selectNewsRegion,
                                    onSelectNewsSource = viewModel::selectNewsSource,
                                    onSelectNewsSortOrder = viewModel::selectNewsSortOrder,
                                    onRefreshNewsRss = viewModel::refreshNewsRssFeeds,
                                    onOpenRssArticleUrl = { article ->
                                        viewModel.openRssArticleExternal(article, context)
                                    },
                                    onPublishRssArticle = viewModel::openShareSheetForRssArticle,
                                    onOpenRssArticleDetails = { article ->
                                        navController.navigate(Routes.detail(article.id))
                                    }
                                )
                            }

                            composable(Routes.STUDIO) {
                                ShareStudioScreen(
                                    uiState = uiState,
                                    onTitleChange = viewModel::updateStudioTitle,
                                    onBodyChange = viewModel::updateStudioBody,
                                    onHashtagsChange = viewModel::updateStudioHashtags,
                                    onSelectTemplate = viewModel::selectStudioTemplate,
                                    onPickImageUri = viewModel::setStudioPickedImageUri,
                                    onPickVideoUri = viewModel::setStudioPickedVideoUri,
                                    onSelectMediaKind = viewModel::selectStudioMediaKind,
                                    onEnhancementChange = viewModel::updateStudioEnhancement,
                                    onApplyAutoEnhance = viewModel::applyAutoEnhancePreset,
                                    onApplyUltraDenoise = viewModel::applyUltraDenoisePreset,
                                    onApplyCinemaHdr = viewModel::applyCinemaHdrPreset,
                                    onResetEnhancement = viewModel::resetEnhancement,
                                    onSelectFont = viewModel::selectStudioFont,
                                    onToggleFontOverlay = viewModel::toggleStudioFontOverlay,
                                    onFontSizeChange = viewModel::updateStudioOverlayFontSize,
                                    onToggleBilingual = viewModel::toggleStudioBilingual,
                                    onApplyStarter = { viewModel.applySmartStarterTemplate(isArabic) },
                                    onPublishToPlatform = { platform -> viewModel.publishStudioPost(platform, context) },
                                    onPublishViaWebLink = viewModel::publishStudioViaWebLink,
                                    onAutomateBackgroundCampaign = viewModel::queueStudioBackgroundCampaign,
                                    onRetryPublishJob = viewModel::retryPublishJob,
                                    onCancelPublishJob = viewModel::cancelPublishJob,
                                    onClearFinishedPublishJobs = viewModel::clearFinishedPublishJobs,
                                    onDispatchQueuedJobInteractive = { job ->
                                        viewModel.dispatchQueuedJobInteractive(job, context)
                                    },
                                    onRefreshGlobalTrends = viewModel::refreshGlobalTrends,
                                    onPublishTrendGlobally = viewModel::publishTrendGlobally,
                                    onToggleGlobalAutoPublish = viewModel::toggleGlobalAutoPublish,
                                    onSelectGlobalIntervalHours = viewModel::setGlobalAutoPublishIntervalHours,
                                    onUpdateGlobalPlatforms = viewModel::updateGlobalAutoPublishPlatforms,
                                    onRunGlobalAutoPublishNow = viewModel::runGlobalAutoPublishCycleNow,
                                    onTogglePushNotifications = viewModel::setPushNotificationsEnabled,
                                    onSendInstantGlobalAlert = viewModel::sendInstantGlobalAlertNow,
                                    onNotificationPermissionDenied = viewModel::onNotificationPermissionDenied,
                                    onPublishToNewsPlatform = { newsSource ->
                                        viewModel.publishStudioToNewsPlatform(newsSource, context)
                                    },
                                    onPublishToSelectedNewsPlatforms = { newsSources ->
                                        viewModel.publishStudioToSelectedNewsPlatforms(newsSources, context)
                                    }
                                )
                            }

                            composable(Routes.IMPACT) {
                                ImpactScreen(
                                    uiState = uiState,
                                    isSignedIn = isSignedIn,
                                    userEmail = userEmail,
                                    hasSavedSessionToken = hasSavedSessionToken,
                                    onSignOutOrSwitchAccount = {
                                        if (isSignedIn) {
                                            onSignOut()
                                        } else {
                                            onRequestAuthScreen()
                                        }
                                    },
                                    onOpenAccountManagement = viewModel::openAccountManagementSheet,
                                    onOpenItem = { item ->
                                        navController.navigate(Routes.detail(item.id))
                                    },
                                    onOpenShareSheet = viewModel::openShareSheet
                                )
                            }

                            composable(
                                route = Routes.DETAIL,
                                arguments = listOf(navArgument("itemId") { type = NavType.StringType })
                            ) { entry ->
                                val itemId = entry.arguments?.getString("itemId")
                                val item = uiState.allItems.firstOrNull { it.id == itemId }
                                if (item != null) {
                                    DetailScreen(
                                        item = item,
                                        language = uiState.language,
                                        isLiked = item.id in uiState.persisted.likedIds,
                                        isSaved = item.id in uiState.persisted.savedIds,
                                        selectedPollOption = uiState.persisted.pollVotes[item.id],
                                        selectedVideoQuality = VideoPlaybackQuality.fromId(uiState.persisted.videoQualityId),
                                        onSelectVideoQuality = viewModel::setVideoQuality,
                                        onBack = { navController.popBackStack() },
                                        onToggleLike = { viewModel.toggleLike(item.id) },
                                        onToggleSave = { viewModel.toggleSave(item.id) },
                                        onVotePoll = { optIdx -> viewModel.votePoll(item.id, optIdx) },
                                        onOpenShareSheet = { viewModel.openShareSheet(item) },
                                        onQuickSharePlatform = { platform ->
                                            val formatted = SocialShareManager.formatCaptionForPlatform(
                                                item = item,
                                                platform = platform,
                                                language = uiState.language,
                                                includeBilingualBridge = true
                                            )
                                            viewModel.executeDirectShare(item, platform, formatted, context)
                                        },
                                        onEditSubmission = if (item.isUserSubmitted) {
                                            { viewModel.openEditSubmissionSheet(item.id) }
                                        } else {
                                            null
                                        },
                                        onDeleteSubmission = if (item.isUserSubmitted) {
                                            {
                                                viewModel.deleteUserSubmission(item.id) {
                                                    navController.popBackStack()
                                                }
                                            }
                                        } else {
                                            null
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

    if (uiState.isSubmitSheetOpen) {
        SubmitContentBottomSheet(
            language = uiState.language,
            defaultAuthorName = uiState.effectiveAuthorName,
            isSubmitting = uiState.isSubmittingContent,
            errorMessage = uiState.submitErrorMessage,
            editingSubmission = uiState.editingSubmission,
            onDismiss = viewModel::dismissSubmitSheet,
            onSubmit = viewModel::submitNewContent
        )
    }

    if (uiState.accountManagement.isAccountSheetOpen) {
        AccountManagementBottomSheet(
            language = uiState.language,
            isSignedIn = isSignedIn,
            userEmail = userEmail,
            defaultDisplayName = uiState.effectiveAuthorName,
            hasSavedSessionToken = hasSavedSessionToken,
            savedCount = uiState.savedItems.size,
            totalSharesCount = uiState.persisted.platformShares.values.sum(),
            accountProfile = uiState.accountProfile,
            accountSnapshot = uiState.accountSnapshot,
            userSubmissions = uiState.userSubmissions,
            accountState = uiState.accountManagement,
            availableIdentityChallenges = uiState.availableIdentityChallenges,
            onDismiss = viewModel::dismissAccountManagementSheet,
            onRequestSignIn = onRequestAuthScreen,
            onRequestProfileEditEmailCode = viewModel::requestProfileEditEmailCode,
            onVerifyProfileEditEmailCode = viewModel::verifyProfileEditEmailCode,
            onSaveProfile = viewModel::updateAccountProfile,
            onEditSubmission = { submission ->
                viewModel.dismissAccountManagementSheet()
                viewModel.openEditSubmissionSheet(submission.id)
            },
            onDeleteSubmission = { submission ->
                viewModel.deleteUserSubmission(submission.id)
            },
            onWipeAllLocalSessions = {
                viewModel.wipeAllLocalSessions(
                    credentialManager = credentialManager,
                    onWipeComplete = onLocalSessionsWiped
                )
            },
            onSendVerificationEmail = viewModel::sendDeletionVerificationEmail,
            onClearDeletionError = viewModel::clearDeletionError,
            onConfirmPermanentDeleteAccount = { verification ->
                viewModel.executePermanentAccountDeletion(
                    verification = verification,
                    hostContext = context,
                    credentialManager = credentialManager,
                    onAccountDeleted = onAccountDeleted
                )
            }
        )
    }

    val shareTarget = uiState.shareTargetItem
    if (shareTarget != null) {
        DirectShareBottomSheet(
            item = shareTarget,
            language = uiState.language,
            onDismiss = viewModel::dismissShareSheet,
            onShareToPlatform = { platform, caption ->
                viewModel.executeDirectShare(shareTarget, platform, caption, context)
                viewModel.dismissShareSheet()
            },
            onShareViaWebLink = { platform, caption ->
                viewModel.executeDirectWebShare(shareTarget, platform, caption)
                viewModel.dismissShareSheet()
            },
            onQueueBackgroundPublish = { platform, caption ->
                viewModel.queueAsyncPublishItem(shareTarget, platform, caption)
                viewModel.dismissShareSheet()
            },
            onShareToNewsPlatform = { newsSource, caption ->
                viewModel.publishItemToNewsPlatform(shareTarget, newsSource, caption, context)
                viewModel.dismissShareSheet()
            },
            onShareSystem = { caption ->
                viewModel.executeSystemShare(shareTarget, caption)
                viewModel.dismissShareSheet()
            },
            onCopyMessage = { caption ->
                SocialShareManager.copyToClipboard(context, "Madar Caption", caption)
                viewModel.showMessage(
                    if (isArabic) "تم نسخ النص والوسوم بنجاح" else "Caption & hashtags copied"
                )
            }
        )
    }
}
