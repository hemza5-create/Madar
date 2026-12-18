package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.AccountDeletionStep
import com.example.data.AccountIdentityChallenge
import com.example.data.AccountManagementUiState
import com.example.data.AccountProfile
import com.example.data.AccountProfileUpdateInput
import com.example.data.AccountRepository
import com.example.data.AccountUserMetadataSnapshot
import com.example.data.AccountVerificationInput
import com.example.data.ContentCatalog
import com.example.data.PersistedUserState
import com.example.data.PreferencesRepository
import com.example.data.SubmissionInput
import com.example.data.SubmissionRepository
import com.example.data.SyncStatusRecord
import com.example.data.UserMediaStorageManager
import com.example.data.UserSubmission
import com.example.data.toMediaContentItem
import com.example.media.MediaEnhancementSettings
import com.example.media.MediaEnhancer
import com.example.media.MediaSourceMetadata
import com.example.media.StudioMediaKind
import com.example.media.VideoUpscaleTarget
import com.example.model.ContentType
import com.example.model.GlobalLanguage
import com.example.model.MediaContentItem
import com.example.model.ShareRecord
import com.example.model.SocialPlatform
import com.example.model.TopicCategory
import com.example.model.VideoPlaybackQuality
import com.example.sharing.ShareLaunchOutcome
import com.example.sharing.SocialShareManager
import com.example.social.PlatformIntegrationStatus
import com.example.social.SocialPublishRequest
import com.example.social.UnifiedSocialLibrary
import com.example.social.queue.PublishJobEntity
import com.example.sync.BackgroundSyncScheduler
import com.example.sync.DataRefreshWorker
import com.example.sync.GlobalAutoPublishFormatter
import com.example.sync.GlobalAutoPublishScheduler
import com.example.sync.SocialAutomationScheduler
import com.example.sync.SyncCompletionEvent
import com.example.news.LocalNewsProcessor
import com.example.news.NewsDataOrigin
import com.example.news.NewsPipelineTelemetry
import com.example.news.NewsPlatformCredentialsConfig
import com.example.news.NewsPlatformIntegrationStatus
import com.example.news.NewsPlatformPublisher
import com.example.news.NewsPublishOutcome
import com.example.news.NewsPublishRecord
import com.example.news.NewsPublishRequest
import com.example.news.NewsPublisherSource
import com.example.news.NewsRegionGroup
import com.example.news.NewsRepositoryCoordinator
import com.example.news.NewsRssParser
import com.example.news.NewsRssUiState
import com.example.news.NewsSortOrder
import com.example.news.NewsSourceFeedStatus
import com.example.news.ProcessedNewsArticle
import com.example.news.RssNewsArticle
import com.example.notifications.GlobalNotificationManager
import com.example.recommendations.RecommendedFeedItem
import com.example.recommendations.SmartRecommendationEngine
import com.example.trends.GlobalCountryTrend
import com.example.trends.GlobalTrendsRepository
import com.example.trends.GlobalTrendsUiState
import com.example.trends.TrendingContentRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudioDraftState(
    val title: String = "",
    val body: String = "",
    val hashtags: String = "#مدار #تفاهم_عالمي #GlobalUnderstanding #ShareCulture",
    val selectedTemplateRes: Int = R.drawable.img_hero_global,
    val pickedImageUri: Uri? = null,
    val pickedVideoUri: Uri? = null,
    val selectedPlatform: SocialPlatform = SocialPlatform.INSTAGRAM,
    val includeBilingualTag: Boolean = true,
    val enhancement: MediaEnhancementSettings = MediaEnhancementSettings(),
    val sourceBitmap: Bitmap? = null,
    val enhancedBitmap: Bitmap? = null,
    val mediaMetadata: MediaSourceMetadata? = null,
    val isProcessingMedia: Boolean = false
)

data class BackgroundSyncUiState(
    val isSyncing: Boolean = false,
    val autoRefreshEnabled: Boolean = true,
    val lastSyncEpochMillis: Long = 0L,
    val lastSyncStatus: String = "IDLE",
    val lastSyncSource: String = "periodic_worker",
    val syncedSubmissionsCount: Int = 0,
    val remoteSyncRecord: SyncStatusRecord? = null,
    val streamError: String? = null
)

data class MadarUiState(
    val currentUserId: String = "",
    val defaultAuthorName: String = "",
    val allItems: List<MediaContentItem> = ContentCatalog.items,
    val userSubmissionCount: Int = 0,
    val selectedType: ContentType = ContentType.ALL,
    val selectedCategory: TopicCategory = TopicCategory.ALL,
    val searchQuery: String = "",
    val persisted: PersistedUserState = PersistedUserState(),
    val syncState: BackgroundSyncUiState = BackgroundSyncUiState(),
    val isPullRefreshing: Boolean = false,
    val isSubmitSheetOpen: Boolean = false,
    val isSubmittingContent: Boolean = false,
    val submitErrorMessage: String? = null,
    val shareTargetItem: MediaContentItem? = null,
    val shareHistory: List<ShareRecord> = emptyList(),
    val studioDraft: StudioDraftState = StudioDraftState(),
    val platformIntegrations: List<PlatformIntegrationStatus> = emptyList(),
    val publishQueue: List<PublishJobEntity> = emptyList(),
    val globalTrendsState: GlobalTrendsUiState = GlobalTrendsUiState.Loading,
    val recommendedItems: List<RecommendedFeedItem> = emptyList(),
    val isFetchingTrendingApi: Boolean = false,
    val liveTrendingCount: Int = 0,
    val newsRssState: NewsRssUiState = NewsRssUiState.Loading,
    val selectedNewsRegion: NewsRegionGroup? = null,
    val selectedNewsSource: NewsPublisherSource? = null,
    val selectedNewsSortOrder: NewsSortOrder = NewsSortOrder.SMART_RANKED,
    val newsPlatformIntegrations: List<NewsPlatformIntegrationStatus> = NewsPlatformCredentialsConfig.integrationStatuses(),
    val recentNewsDispatches: List<NewsPublishRecord> = emptyList(),
    val snackbarMessage: String? = null,
    val accountProfile: AccountProfile? = null,
    val accountSnapshot: AccountUserMetadataSnapshot = AccountUserMetadataSnapshot(),
    val userSubmissions: List<UserSubmission> = emptyList(),
    val editingSubmission: UserSubmission? = null,
    val accountManagement: AccountManagementUiState = AccountManagementUiState(),
    val availableIdentityChallenges: List<AccountIdentityChallenge> = emptyList()
) {
    val language: GlobalLanguage get() = persisted.language
    val isArabic: Boolean get() = language == GlobalLanguage.ARABIC
    val effectiveAuthorName: String
        get() = accountProfile?.displayName?.takeIf { it.isNotBlank() } ?: defaultAuthorName

    val filteredItems: List<MediaContentItem>
        get() = allItems.filter { item ->
            val matchesType = selectedType == ContentType.ALL || item.type == selectedType
            val matchesCat = selectedCategory == TopicCategory.ALL || item.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                GlobalLanguage.entries.any { lang ->
                    item.title.get(lang).lowercase().contains(q) ||
                        item.summary.get(lang).lowercase().contains(q)
                } ||
                item.hashtags.any { it.lowercase().contains(q) } ||
                item.author.get(language).lowercase().contains(q)
            matchesType && matchesCat && matchesQuery
        }

    val savedItems: List<MediaContentItem>
        get() = allItems.filter { it.id in persisted.savedIds }
}

private sealed interface StreamSnapshot<out T> {
    data class Data<T>(val value: T) : StreamSnapshot<T>
    data class Error(val message: String) : StreamSnapshot<Nothing>
}

class MadarViewModel(
    private val app: Application,
    private val currentUserId: String,
    private val defaultAuthorName: String,
    private val prefsRepo: PreferencesRepository,
    private val submissionRepo: SubmissionRepository?,
    private val accountRepo: AccountRepository? = null
) : ViewModel() {

    private val appContext = app.applicationContext

    private val _selectedType = MutableStateFlow(ContentType.ALL)
    private val _selectedCategory = MutableStateFlow(TopicCategory.ALL)
    private val _searchQuery = MutableStateFlow("")
    private val _shareTargetItem = MutableStateFlow<MediaContentItem?>(null)
    private val _shareHistory = MutableStateFlow<List<ShareRecord>>(emptyList())
    private val _studioDraft = MutableStateFlow(StudioDraftState())
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    private val _isSubmitSheetOpen = MutableStateFlow(false)
    private val _editingSubmission = MutableStateFlow<UserSubmission?>(null)
    private val _isSubmittingContent = MutableStateFlow(false)
    private val _submitErrorMessage = MutableStateFlow<String?>(null)
    private val _accountManagement = MutableStateFlow(AccountManagementUiState())
    private val _isPullRefreshing = MutableStateFlow(false)
    private val _streamRefreshEpoch = MutableStateFlow(0L)
    private val _lastWorkerCompletion = MutableStateFlow<SyncCompletionEvent?>(null)
    private val _workerFetchedSubmissions = MutableStateFlow<List<UserSubmission>?>(null)

    private val socialLibrary = UnifiedSocialLibrary()
    private val trendsRepo = GlobalTrendsRepository()
    private val trendingContentRepo = TrendingContentRepository()
    private val newsCoordinator = NewsRepositoryCoordinator(appContext)
    private val newsPublisher = NewsPlatformPublisher()
    private val _globalTrendsState = MutableStateFlow<GlobalTrendsUiState>(GlobalTrendsUiState.Loading)
    private val _liveTrendingItems = MutableStateFlow<List<MediaContentItem>>(emptyList())
    private val _isFetchingTrendingApi = MutableStateFlow(false)
    private val _rawProcessedNews = MutableStateFlow<List<ProcessedNewsArticle>>(emptyList())
    private val _newsSourceStatuses = MutableStateFlow<List<NewsSourceFeedStatus>>(emptyList())
    private val _newsTelemetry = MutableStateFlow(NewsPipelineTelemetry())
    private val _isNewsRefreshing = MutableStateFlow(false)
    private val _newsError = MutableStateFlow<Pair<String, String>?>(null)
    private val _newsRssState = MutableStateFlow<NewsRssUiState>(NewsRssUiState.Loading)
    private val _selectedNewsRegion = MutableStateFlow<NewsRegionGroup?>(null)
    private val _selectedNewsSource = MutableStateFlow<NewsPublisherSource?>(null)
    private val _selectedNewsSortOrder = MutableStateFlow(NewsSortOrder.SMART_RANKED)
    private val _rssNewsItems = MutableStateFlow<List<MediaContentItem>>(emptyList())
    private val _recentNewsDispatches = MutableStateFlow<List<NewsPublishRecord>>(emptyList())
    private val publishQueueFlow = SocialAutomationScheduler.observeQueue(appContext)

    private var previewRenderJob: Job? = null
    private var trendsFetchJob: Job? = null
    private var liveContentFetchJob: Job? = null
    private var newsRssFetchJob: Job? = null
    private var lastRecordedSearchKeyword = ""

    @OptIn(ExperimentalCoroutinesApi::class)
    private val submissionsStream = _streamRefreshEpoch.flatMapLatest {
        if (currentUserId.isNotBlank() && submissionRepo != null) {
            submissionRepo.observeSubmissions(currentUserId)
                .map<List<UserSubmission>, StreamSnapshot<List<UserSubmission>>> { items ->
                    _workerFetchedSubmissions.value = null
                    StreamSnapshot.Data(items)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing submissions", rootError)
                    emit(StreamSnapshot.Error(rootError.localizedMessage ?: "Failed to sync submissions"))
                }
        } else {
            flowOf(StreamSnapshot.Data(emptyList()))
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val remoteSyncStream = _streamRefreshEpoch.flatMapLatest {
        if (currentUserId.isNotBlank() && submissionRepo != null) {
            submissionRepo.observeSyncStatus(currentUserId)
                .map<SyncStatusRecord?, StreamSnapshot<SyncStatusRecord?>> { StreamSnapshot.Data(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing sync status", rootError)
                    emit(StreamSnapshot.Error(rootError.localizedMessage ?: "Sync telemetry unavailable"))
                }
        } else {
            flowOf(StreamSnapshot.Data(null))
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val profileStream = _streamRefreshEpoch.flatMapLatest {
        if (currentUserId.isNotBlank() && accountRepo != null) {
            accountRepo.observeProfile(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(null)
                }
        } else {
            flowOf(null)
        }
    }

    private val workerRunningFlow = BackgroundSyncScheduler.observeIsSyncing(appContext)

    private data class FilterState(
        val type: ContentType,
        val category: TopicCategory,
        val query: String,
        val shareTarget: MediaContentItem?,
        val history: List<ShareRecord>
    )

    private data class ComposerState(
        val isOpen: Boolean,
        val editingSubmission: UserSubmission?,
        val isSubmitting: Boolean,
        val error: String?,
        val draft: StudioDraftState,
        val snackbar: String?,
        val accountManagement: AccountManagementUiState
    )

    private val filterFlow = combine(
        _selectedType,
        _selectedCategory,
        _searchQuery,
        _shareTargetItem,
        _shareHistory
    ) { type, category, query, shareTarget, history ->
        FilterState(type, category, query, shareTarget, history)
    }

    private val composerBaseFlow = combine(
        _isSubmitSheetOpen,
        _isSubmittingContent,
        _submitErrorMessage,
        _studioDraft,
        _snackbarMessage
    ) { isOpen, isSubmitting, err, draft, snackbar ->
        ComposerState(
            isOpen = isOpen,
            editingSubmission = null,
            isSubmitting = isSubmitting,
            error = err,
            draft = draft,
            snackbar = snackbar,
            accountManagement = AccountManagementUiState()
        )
    }

    private val composerFlow = combine(
        composerBaseFlow,
        _editingSubmission,
        _accountManagement
    ) { base, editing, accountUi ->
        base.copy(
            editingSubmission = editing,
            accountManagement = accountUi
        )
    }

    private val workerSyncFlow = combine(
        workerRunningFlow,
        _isPullRefreshing,
        _lastWorkerCompletion,
        _workerFetchedSubmissions
    ) { workerRunning, pullRefreshing, workerCompletion, workerFetched ->
        WorkerSyncSnapshot(workerRunning, pullRefreshing, workerCompletion, workerFetched)
    }

    private val cloudStateFlow = combine(
        submissionsStream,
        remoteSyncStream,
        workerSyncFlow,
        profileStream
    ) { subs, syncRec, workerSync, profile ->
        CloudSyncBundle(subs, syncRec, workerSync, profile)
    }

    private data class WorkerSyncSnapshot(
        val workerRunning: Boolean,
        val pullRefreshing: Boolean,
        val workerCompletion: SyncCompletionEvent?,
        val workerFetched: List<UserSubmission>?
    )

    private data class CloudSyncBundle(
        val subs: StreamSnapshot<List<UserSubmission>>,
        val syncRec: StreamSnapshot<SyncStatusRecord?>,
        val workerSync: WorkerSyncSnapshot,
        val profile: AccountProfile?
    )

    private data class NewsFeedBundle(
        val rssState: NewsRssUiState,
        val selectedRegion: NewsRegionGroup?,
        val selectedSource: NewsPublisherSource?,
        val selectedSortOrder: NewsSortOrder,
        val rssItems: List<MediaContentItem>,
        val recentDispatches: List<NewsPublishRecord>
    )

    private data class AutomationBundle(
        val publishQueue: List<PublishJobEntity>,
        val trendsState: GlobalTrendsUiState,
        val liveTrendingItems: List<MediaContentItem>,
        val isFetchingTrendingApi: Boolean,
        val newsBundle: NewsFeedBundle
    )

    private val newsSelectionFlow = combine(
        _selectedNewsRegion,
        _selectedNewsSource,
        _selectedNewsSortOrder
    ) { selectedRegion, selectedSource, selectedSort ->
        Triple(selectedRegion, selectedSource, selectedSort)
    }

    private val newsBundleFlow = combine(
        _newsRssState,
        newsSelectionFlow,
        _rssNewsItems,
        _recentNewsDispatches
    ) { rssState, selection, rssItems, recentDispatches ->
        NewsFeedBundle(
            rssState = rssState,
            selectedRegion = selection.first,
            selectedSource = selection.second,
            selectedSortOrder = selection.third,
            rssItems = rssItems,
            recentDispatches = recentDispatches
        )
    }

    private val automationBundleFlow = combine(
        publishQueueFlow,
        _globalTrendsState,
        _liveTrendingItems,
        _isFetchingTrendingApi,
        newsBundleFlow
    ) { publishQueue, trendsState, liveTrendingItems, isFetchingTrendingApi, newsBundle ->
        AutomationBundle(publishQueue, trendsState, liveTrendingItems, isFetchingTrendingApi, newsBundle)
    }

    val uiState: StateFlow<MadarUiState> = combine(
        prefsRepo.userState,
        filterFlow,
        composerFlow,
        cloudStateFlow,
        automationBundleFlow
    ) { persisted, filters, composer, cloud, automation ->
        val publishQueue = automation.publishQueue
        val newsBundle = automation.newsBundle
        val subsSnap = cloud.subs
        val syncSnap = cloud.syncRec
        val workerSync = cloud.workerSync
        val activeSubmissions = when {
            workerSync.workerFetched != null -> workerSync.workerFetched
            subsSnap is StreamSnapshot.Data -> subsSnap.value
            else -> emptyList()
        }
        val userSubmissions = activeSubmissions.map { it.toMediaContentItem() }
        val remoteSyncRecord = when (syncSnap) {
            is StreamSnapshot.Data -> syncSnap.value
            is StreamSnapshot.Error -> null
        }
        val streamError = if (workerSync.workerFetched == null) {
            (subsSnap as? StreamSnapshot.Error)?.message
                ?: (syncSnap as? StreamSnapshot.Error)?.message
        } else {
            null
        }

        val combinedItems = (userSubmissions + newsBundle.rssItems + automation.liveTrendingItems + ContentCatalog.items)
            .distinctBy { it.id }
        val liveTrendTopics = (automation.trendsState as? GlobalTrendsUiState.Loaded)
            ?.trends
            ?.map { it.topTopic }
            .orEmpty()
        val recommendedItems = SmartRecommendationEngine.recommendItems(
            allItems = combinedItems,
            persisted = persisted,
            activeSearchQuery = filters.query,
            liveTrendTopics = liveTrendTopics
        )

        val remoteEpochMillis = remoteSyncRecord?.updatedAt?.toDate()?.time ?: 0L
        val workerEpochMillis = workerSync.workerCompletion?.timestampMillis ?: 0L
        val latestSyncMillis = maxOf(
            persisted.lastSyncEpochMillis,
            remoteEpochMillis,
            workerEpochMillis
        )

        val latestStatus = when {
            workerSync.workerRunning || workerSync.pullRefreshing -> "SYNCING"
            remoteSyncRecord?.status == "SUCCESS" || workerEpochMillis > 0L -> "SUCCESS"
            else -> persisted.lastSyncStatus
        }

        val latestSource = remoteSyncRecord?.source
            ?: workerSync.workerCompletion?.source
            ?: persisted.lastSyncSource

        val effectiveCount = when {
            workerSync.workerFetched != null -> userSubmissions.size
            subsSnap is StreamSnapshot.Data -> userSubmissions.size
            else -> maxOf(persisted.lastSyncedCount, workerSync.workerCompletion?.syncedCount ?: 0)
        }

        val syncUi = BackgroundSyncUiState(
            isSyncing = workerSync.workerRunning || workerSync.pullRefreshing,
            autoRefreshEnabled = persisted.autoRefreshEnabled,
            lastSyncEpochMillis = latestSyncMillis,
            lastSyncStatus = latestStatus,
            lastSyncSource = latestSource,
            syncedSubmissionsCount = effectiveCount,
            remoteSyncRecord = remoteSyncRecord,
            streamError = streamError
        )

        MadarUiState(
            currentUserId = currentUserId,
            defaultAuthorName = defaultAuthorName,
            allItems = combinedItems,
            userSubmissionCount = userSubmissions.size,
            selectedType = filters.type,
            selectedCategory = filters.category,
            searchQuery = filters.query,
            persisted = persisted,
            syncState = syncUi,
            isPullRefreshing = workerSync.pullRefreshing,
            isSubmitSheetOpen = composer.isOpen,
            isSubmittingContent = composer.isSubmitting,
            submitErrorMessage = composer.error,
            shareTargetItem = filters.shareTarget,
            shareHistory = filters.history,
            studioDraft = composer.draft,
            platformIntegrations = socialLibrary.getIntegrationStatuses(),
            publishQueue = publishQueue,
            globalTrendsState = automation.trendsState,
            recommendedItems = recommendedItems,
            isFetchingTrendingApi = automation.isFetchingTrendingApi,
            liveTrendingCount = automation.liveTrendingItems.size,
            newsRssState = newsBundle.rssState,
            selectedNewsRegion = newsBundle.selectedRegion,
            selectedNewsSource = newsBundle.selectedSource,
            selectedNewsSortOrder = newsBundle.selectedSortOrder,
            newsPlatformIntegrations = NewsPlatformCredentialsConfig.integrationStatuses(),
            recentNewsDispatches = newsBundle.recentDispatches,
            snackbarMessage = composer.snackbar,
            accountProfile = cloud.profile,
            accountSnapshot = accountRepo?.currentAccountSnapshot() ?: AccountUserMetadataSnapshot(),
            userSubmissions = activeSubmissions,
            editingSubmission = composer.editingSubmission,
            accountManagement = composer.accountManagement,
            availableIdentityChallenges = accountRepo?.availableIdentityChallenges().orEmpty()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MadarUiState(
            currentUserId = currentUserId,
            defaultAuthorName = defaultAuthorName
        )
    )

    init {
        refreshStudioSourcePreview()
        refreshGlobalTrends()
        refreshLiveTrendingContent()
        observeNewsCacheAndPipeline()
        refreshNewsRssFeeds()

        viewModelScope.launch {
            prefsRepo.userState
                .map { it.autoRefreshEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    BackgroundSyncScheduler.schedulePeriodicRefresh(appContext, enabled = enabled)
                }
        }

        viewModelScope.launch {
            prefsRepo.userState
                .map { it.globalAutoPublishEnabled to it.globalAutoPublishIntervalHours }
                .distinctUntilChanged()
                .collect { (enabled, intervalHours) ->
                    GlobalAutoPublishScheduler.schedulePeriodicGlobalPublish(
                        context = appContext,
                        enabled = enabled,
                        intervalHours = intervalHours
                    )
                }
        }

        viewModelScope.launch {
            prefsRepo.userState
                .map { Triple(it.pushNotificationsEnabled, it.language, it.preferredTopics) }
                .distinctUntilChanged()
                .collect { (enabled, lang, preferredTopics) ->
                    GlobalNotificationManager.syncGlobalFcmSubscriptions(
                        enabled = enabled,
                        language = lang,
                        preferredTopics = preferredTopics
                    )
                    if (enabled) {
                        GlobalNotificationManager.requestFcmToken { token ->
                            viewModelScope.launch { prefsRepo.setFcmToken(token) }
                        }
                    }
                }
        }

        viewModelScope.launch {
            BackgroundSyncScheduler.observeSyncCompletions(appContext).collect { event ->
                _lastWorkerCompletion.value = event
                if (currentUserId.isNotBlank() && submissionRepo != null) {
                    val fetched = submissionRepo.fetchLatestSubmissions(currentUserId)
                    if (fetched.isSuccess) {
                        _workerFetchedSubmissions.value = fetched.getOrNull()
                    }
                    _streamRefreshEpoch.update { it + 1 }
                }
            }
        }

        BackgroundSyncScheduler.triggerImmediateRefresh(appContext, source = DataRefreshWorker.SOURCE_MANUAL)
    }

    fun openSubmitSheet() {
        _editingSubmission.value = null
        _submitErrorMessage.value = null
        _isSubmitSheetOpen.value = true
    }

    fun openEditSubmissionSheet(submissionId: String) {
        val target = uiState.value.userSubmissions.firstOrNull { it.id == submissionId } ?: return
        _editingSubmission.value = target
        _submitErrorMessage.value = null
        _isSubmitSheetOpen.value = true
    }

    fun dismissSubmitSheet() {
        if (!_isSubmittingContent.value) {
            _isSubmitSheetOpen.value = false
            _editingSubmission.value = null
            _submitErrorMessage.value = null
        }
    }

    fun submitNewContent(
        input: SubmissionInput,
        pickedMediaUri: Uri? = null,
        removeExistingMedia: Boolean = false
    ) {
        val repo = submissionRepo
        if (currentUserId.isBlank() || repo == null) {
            _submitErrorMessage.value = if (uiState.value.isArabic) {
                "يرجى تسجيل الدخول بحسابك أولاً لحفظ ومزامنة المحتوى."
            } else {
                "Please sign in first to save and sync content."
            }
            return
        }
        val editing = _editingSubmission.value
        viewModelScope.launch {
            _isSubmittingContent.value = true
            _submitErrorMessage.value = null
            val isArabic = uiState.value.isArabic

            var finalMediaPath = editing?.mediaPath?.takeIf { it.isNotBlank() }
            var finalMediaMime = editing?.mediaMimeType?.takeIf { it.isNotBlank() }
            var newlySavedPath: String? = null

            if (pickedMediaUri != null) {
                val saveRes = UserMediaStorageManager.saveSubmissionMedia(
                    context = appContext,
                    userId = currentUserId,
                    sourceUri = pickedMediaUri,
                    previousFilePath = finalMediaPath
                )
                if (saveRes.isFailure) {
                    _isSubmittingContent.value = false
                    _submitErrorMessage.value = saveRes.exceptionOrNull()?.localizedMessage ?: if (isArabic) {
                        "تعذر حفظ الملف الجديد أو مسح الملف القديم من التخزين"
                    } else {
                        "Failed to store new file or remove old file"
                    }
                    return@launch
                }
                val saved = saveRes.getOrThrow()
                finalMediaPath = saved.filePath
                finalMediaMime = saved.mimeType
                newlySavedPath = saved.filePath
            } else if (removeExistingMedia && finalMediaPath != null) {
                // Safe deletion order: delete storage file permanently FIRST before updating DB record
                val deleteOld = UserMediaStorageManager.deleteFilePermanently(appContext, finalMediaPath)
                if (deleteOld.isFailure) {
                    _isSubmittingContent.value = false
                    _submitErrorMessage.value = deleteOld.exceptionOrNull()?.localizedMessage ?: if (isArabic) {
                        "تعذر حذف الملف القديم من التخزين"
                    } else {
                        "Failed to permanently delete old media file"
                    }
                    return@launch
                }
                finalMediaPath = null
                finalMediaMime = null
            }

            val enrichedInput = input.copy(
                mediaPath = finalMediaPath,
                mediaMimeType = finalMediaMime
            )

            val result = if (editing != null) {
                repo.updateSubmission(currentUserId, editing.id, enrichedInput)
            } else {
                repo.createSubmission(enrichedInput).map { }
            }

            if (result.isFailure && newlySavedPath != null && editing == null) {
                UserMediaStorageManager.deleteFilePermanently(appContext, newlySavedPath)
            }

            _isSubmittingContent.value = false
            if (result.isSuccess) {
                _workerFetchedSubmissions.value = null
                _streamRefreshEpoch.update { it + 1 }
                _isSubmitSheetOpen.value = false
                _editingSubmission.value = null
                BackgroundSyncScheduler.triggerImmediateRefresh(
                    appContext,
                    source = DataRefreshWorker.SOURCE_MANUAL
                )
                _snackbarMessage.value = if (editing != null) {
                    if (isArabic) "تم تحديث المحتوى ومزامنته بنجاح" else "Content updated and synced"
                } else {
                    if (isArabic) "تم إرسال المحتوى وحفظه ومزامنته في السحابة بنجاح" else "Content submitted, saved, and synced to cloud"
                }
            } else {
                val err = result.exceptionOrNull()?.localizedMessage
                _submitErrorMessage.value = err ?: if (isArabic) {
                    "تعذر حفظ المحتوى، يرجى التحقق من الحقول"
                } else {
                    "Could not submit content. Please check all fields."
                }
            }
        }
    }

    fun deleteUserSubmission(submissionId: String, onDeleted: () -> Unit = {}) {
        val repo = submissionRepo ?: return
        if (currentUserId.isBlank()) return
        val existing = uiState.value.userSubmissions.firstOrNull { it.id == submissionId }
        viewModelScope.launch {
            val isArabic = uiState.value.isArabic
            // Strict safe deletion order: Storage files FIRST, then DB record
            if (!existing?.mediaPath.isNullOrBlank()) {
                val fileDelete = UserMediaStorageManager.deleteFilePermanently(
                    appContext,
                    existing?.mediaPath
                )
                if (fileDelete.isFailure) {
                    _snackbarMessage.value = fileDelete.exceptionOrNull()?.localizedMessage ?: if (isArabic) {
                        "تعذر حذف ملف المحتوى من التخزين، لم يتم حذف السجل"
                    } else {
                        "Failed to delete media file from storage; record preserved"
                    }
                    return@launch
                }
            }

            val result = repo.deleteSubmission(currentUserId, submissionId)
            if (result.isSuccess) {
                _workerFetchedSubmissions.value = null
                _streamRefreshEpoch.update { it + 1 }
                BackgroundSyncScheduler.triggerImmediateRefresh(
                    appContext,
                    source = DataRefreshWorker.SOURCE_MANUAL
                )
                _snackbarMessage.value = if (isArabic) "تم حذف المحتوى وملفاته نهائياً" else "Content & files permanently deleted"
                onDeleted()
            } else {
                _snackbarMessage.value = if (isArabic) "تعذر حذف المحتوى" else "Failed to delete submission"
            }
        }
    }

    fun openAccountManagementSheet() {
        _accountManagement.update {
            it.copy(
                isAccountSheetOpen = true,
                profileErrorMessage = null,
                profileEditVerificationError = null,
                deletionErrorMessage = null
            )
        }
    }

    fun dismissAccountManagementSheet() {
        val state = _accountManagement.value
        if (state.deletionStep == AccountDeletionStep.IDLE &&
            !state.isUpdatingProfile &&
            !state.isWipingAllLocalSessions
        ) {
            _accountManagement.update {
                it.copy(
                    isAccountSheetOpen = false,
                    profileErrorMessage = null,
                    isProfileEditUnlocked = false,
                    profileEditEmailSentTo = null,
                    profileEditVerificationError = null,
                    deletionErrorMessage = null
                )
            }
        }
    }

    fun requestProfileEditEmailCode() {
        val repo = accountRepo ?: return
        viewModelScope.launch {
            _accountManagement.update {
                it.copy(
                    isSendingProfileEditEmailCode = true,
                    profileEditVerificationError = null
                )
            }
            val result = repo.sendVerificationEmailForProfileEdit(uiState.value.language)
            if (result.isSuccess) {
                val email = result.getOrThrow()
                val isArabic = uiState.value.isArabic
                _accountManagement.update {
                    it.copy(
                        isSendingProfileEditEmailCode = false,
                        profileEditEmailSentTo = email,
                        profileEditVerificationError = null
                    )
                }
                _snackbarMessage.value = if (isArabic) {
                    "تم إرسال رمز/رابط التحقق إلى بريدك المسجّل: $email"
                } else {
                    "Verification code sent to registered email: $email"
                }
            } else {
                _accountManagement.update {
                    it.copy(
                        isSendingProfileEditEmailCode = false,
                        profileEditVerificationError = result.exceptionOrNull()?.localizedMessage
                    )
                }
            }
        }
    }

    fun verifyProfileEditEmailCode(codeOrLink: String) {
        val repo = accountRepo ?: return
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            val isArabic = uiState.value.isArabic
            _accountManagement.update {
                it.copy(
                    isVerifyingProfileEditCode = true,
                    profileEditVerificationError = null
                )
            }
            val result = repo.verifyEmailCodeForProfileEdit(
                expectedUserId = currentUserId,
                codeOrLink = codeOrLink,
                language = uiState.value.language
            )
            if (result.isSuccess) {
                _accountManagement.update {
                    it.copy(
                        isVerifyingProfileEditCode = false,
                        isProfileEditUnlocked = true,
                        profileEditVerificationError = null
                    )
                }
                _snackbarMessage.value = if (isArabic) {
                    "تم تأكيد البريد الإلكتروني، يمكنك الآن تعديل معلومات حسابك"
                } else {
                    "Email verified. Account editing is now unlocked"
                }
            } else {
                _accountManagement.update {
                    it.copy(
                        isVerifyingProfileEditCode = false,
                        profileEditVerificationError = result.exceptionOrNull()?.localizedMessage
                            ?: if (isArabic) "رمز التحقق غير صحيح" else "Invalid verification code"
                    )
                }
            }
        }
    }

    fun wipeAllLocalSessions(
        credentialManager: CredentialManager?,
        onWipeComplete: () -> Unit
    ) {
        if (_accountManagement.value.isWipingAllLocalSessions) return
        viewModelScope.launch {
            val isArabic = uiState.value.isArabic
            _accountManagement.update { it.copy(isWipingAllLocalSessions = true) }
            val result = if (accountRepo != null) {
                accountRepo.wipeAllSessionsFromDevice(credentialManager)
            } else {
                com.example.auth.AppWipeSessionCleaner.wipeAllLocalSessionsAndAppDataNow(
                    context = appContext,
                    credentialManager = credentialManager
                )
            }
            if (result.isSuccess) {
                _accountManagement.value = AccountManagementUiState()
                onWipeComplete()
            } else {
                _accountManagement.update {
                    it.copy(
                        isWipingAllLocalSessions = false,
                        profileErrorMessage = result.exceptionOrNull()?.localizedMessage
                            ?: if (isArabic) "تعذر مسح الجلسات المحلية" else "Failed to clear local sessions"
                    )
                }
            }
        }
    }

    fun updateAccountProfile(input: AccountProfileUpdateInput) {
        val repo = accountRepo ?: return
        if (currentUserId.isBlank()) return
        val isArabic = uiState.value.isArabic
        if (!_accountManagement.value.isProfileEditUnlocked) {
            _accountManagement.update {
                it.copy(
                    profileErrorMessage = if (isArabic) {
                        "يجب طلب رمز التحقق وتأكيده عبر بريدك الإلكتروني المسجّل قبل تعديل بيانات الحساب."
                    } else {
                        "Please request and verify an email code before modifying account info."
                    }
                )
            }
            return
        }
        viewModelScope.launch {
            _accountManagement.update { it.copy(isUpdatingProfile = true, profileErrorMessage = null) }
            val result = repo.updateAccountProfile(
                userId = currentUserId,
                currentProfile = uiState.value.accountProfile,
                input = input
            )
            if (result.isSuccess) {
                _streamRefreshEpoch.update { it + 1 }
                _accountManagement.update { it.copy(isUpdatingProfile = false, profileErrorMessage = null) }
                _snackbarMessage.value = if (isArabic) {
                    "تم تحديث بيانات الحساب والملفات بنجاح"
                } else {
                    "Account profile and media updated"
                }
            } else {
                val msg = result.exceptionOrNull()?.localizedMessage ?: if (isArabic) {
                    "تعذر تحديث بيانات الحساب"
                } else {
                    "Failed to update account profile"
                }
                _accountManagement.update { it.copy(isUpdatingProfile = false, profileErrorMessage = msg) }
            }
        }
    }

    fun sendDeletionVerificationEmail() {
        val repo = accountRepo ?: return
        viewModelScope.launch {
            _accountManagement.update {
                it.copy(isSendingDeletionEmailCode = true, deletionErrorMessage = null)
            }
            val result = repo.sendVerificationEmailForDeletion(uiState.value.language)
            if (result.isSuccess) {
                val email = result.getOrThrow()
                _accountManagement.update {
                    it.copy(
                        isSendingDeletionEmailCode = false,
                        deletionEmailSentTo = email,
                        deletionErrorMessage = null
                    )
                }
            } else {
                _accountManagement.update {
                    it.copy(
                        isSendingDeletionEmailCode = false,
                        deletionErrorMessage = result.exceptionOrNull()?.localizedMessage
                    )
                }
            }
        }
    }

    fun clearDeletionError() {
        _accountManagement.update { it.copy(deletionErrorMessage = null) }
    }

    fun executePermanentAccountDeletion(
        verification: AccountVerificationInput,
        hostContext: Context,
        credentialManager: CredentialManager?,
        onAccountDeleted: () -> Unit
    ) {
        val repo = accountRepo ?: return
        if (currentUserId.isBlank()) return
        if (_accountManagement.value.deletionStep != AccountDeletionStep.IDLE) return

        viewModelScope.launch {
            _accountManagement.update {
                it.copy(
                    deletionStep = AccountDeletionStep.REAUTHENTICATING,
                    deletionErrorMessage = null
                )
            }
            val result = repo.deleteAccountPermanently(
                userId = currentUserId,
                verification = verification,
                hostContext = hostContext,
                credentialManager = credentialManager,
                language = uiState.value.language,
                trackedSubmissions = uiState.value.userSubmissions,
                currentProfile = uiState.value.accountProfile,
                onStepChanged = { step ->
                    _accountManagement.update { it.copy(deletionStep = step) }
                }
            )
            if (result.isSuccess) {
                _accountManagement.value = AccountManagementUiState()
                onAccountDeleted()
            } else {
                _accountManagement.update {
                    it.copy(
                        deletionStep = AccountDeletionStep.IDLE,
                        deletionErrorMessage = result.exceptionOrNull()?.localizedMessage
                            ?: if (uiState.value.isArabic) "تعذر حذف الحساب. يرجى المحاولة مجدداً." else "Account deletion failed. Please try again."
                    )
                }
            }
        }
    }

    fun triggerManualRefresh() {
        if (_isPullRefreshing.value) return
        viewModelScope.launch {
            _isPullRefreshing.value = true
            val isArabic = uiState.value.isArabic
            try {
                if (currentUserId.isNotBlank() && submissionRepo != null) {
                    val fetched = submissionRepo.fetchLatestSubmissions(currentUserId)
                    if (fetched.isSuccess) {
                        _workerFetchedSubmissions.value = fetched.getOrNull()
                    }
                    val result = submissionRepo.refreshAndRecordSync(
                        userId = currentUserId,
                        source = DataRefreshWorker.SOURCE_MANUAL,
                        autoRefreshEnabled = uiState.value.persisted.autoRefreshEnabled
                    )
                    val now = System.currentTimeMillis()
                    if (result.isSuccess) {
                        val count = result.getOrDefault(0)
                        prefsRepo.updateSyncTelemetry(
                            epochMillis = now,
                            status = "SUCCESS",
                            source = DataRefreshWorker.SOURCE_MANUAL,
                            syncedCount = count
                        )
                        _streamRefreshEpoch.update { it + 1 }
                        _snackbarMessage.value = if (isArabic) {
                            "تم تحديث البيانات والواجهة بنجاح"
                        } else {
                            "Data fetched and feed refreshed"
                        }
                    } else {
                        prefsRepo.updateSyncTelemetry(
                            epochMillis = now,
                            status = "CACHED",
                            source = DataRefreshWorker.SOURCE_MANUAL,
                            syncedCount = uiState.value.userSubmissionCount
                        )
                        _snackbarMessage.value = if (isArabic) {
                            "تم التحديث من النسخة المحلية المحفوظة"
                        } else {
                            "Refreshed from local cached data"
                        }
                    }
                } else {
                    delay(350)
                    prefsRepo.updateSyncTelemetry(
                        epochMillis = System.currentTimeMillis(),
                        status = "CACHED",
                        source = DataRefreshWorker.SOURCE_MANUAL,
                        syncedCount = 0
                    )
                    _snackbarMessage.value = if (isArabic) {
                        "تم تحديث القائمة بنجاح"
                    } else {
                        "Content list refreshed"
                    }
                }
            } finally {
                _isPullRefreshing.value = false
            }
        }
    }

    fun toggleAutoRefresh(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoRefreshEnabled(enabled)
            BackgroundSyncScheduler.schedulePeriodicRefresh(appContext, enabled = enabled)
            val isArabic = uiState.value.isArabic
            _snackbarMessage.value = if (enabled) {
                if (isArabic) "تم تفعيل التحديث التلقائي بالخلفية كل 15 دقيقة" else "Background auto-refresh enabled (15m)"
            } else {
                if (isArabic) "تم إيقاف التحديث التلقائي بالخلفية مؤقتاً" else "Background auto-refresh paused"
            }
        }
    }

    fun selectType(type: ContentType) {
        _selectedType.value = type
    }

    fun selectCategory(category: TopicCategory) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        val cleaned = query.trim()
        if (cleaned.length >= 3 && !cleaned.equals(lastRecordedSearchKeyword, ignoreCase = true)) {
            lastRecordedSearchKeyword = cleaned
            viewModelScope.launch { prefsRepo.recordSearchKeyword(cleaned) }
        }
    }

    fun togglePreferredTopic(category: TopicCategory) {
        viewModelScope.launch {
            prefsRepo.togglePreferredTopic(category)
        }
    }

    fun refreshLiveTrendingContent() {
        liveContentFetchJob?.cancel()
        liveContentFetchJob = viewModelScope.launch {
            _isFetchingTrendingApi.value = true
            val result = trendingContentRepo.fetchLiveTrendingContent()
            if (result.isSuccess) {
                val liveItems = result.getOrDefault(emptyList())
                _liveTrendingItems.value = liveItems
                val currentPersisted = runCatching { prefsRepo.userState.first() }.getOrNull()
                if (currentPersisted != null && currentPersisted.pushNotificationsEnabled) {
                    val liveTrendTopics = (_globalTrendsState.value as? GlobalTrendsUiState.Loaded)
                        ?.trends?.map { it.topTopic }.orEmpty()
                    val topRec = SmartRecommendationEngine.recommendItems(
                        allItems = liveItems,
                        persisted = currentPersisted,
                        liveTrendTopics = liveTrendTopics,
                        maxResults = 1
                    ).firstOrNull()
                    if (topRec != null && currentPersisted.preferredTopics.isNotEmpty()) {
                        GlobalNotificationManager.notifySmartRecommendationMatch(
                            context = appContext,
                            headline = topRec.item.title.get(currentPersisted.language),
                            matchPercent = topRec.matchScorePercent,
                            language = currentPersisted.language
                        )
                    }
                }
            }
            _isFetchingTrendingApi.value = false
        }
    }

    fun toggleLike(itemId: String) {
        val wasLiked = itemId in uiState.value.persisted.likedIds
        val item = uiState.value.allItems.firstOrNull { it.id == itemId }
        viewModelScope.launch {
            prefsRepo.toggleLike(itemId)
            if (item?.isUserSubmitted == true && currentUserId.isNotBlank() && submissionRepo != null) {
                submissionRepo.incrementSubmissionStats(
                    userId = currentUserId,
                    submissionId = itemId,
                    likesDelta = if (wasLiked) -1L else 1L
                )
            }
        }
    }

    fun toggleSave(itemId: String) {
        viewModelScope.launch { prefsRepo.toggleSave(itemId) }
    }

    fun votePoll(itemId: String, optionIndex: Int) {
        viewModelScope.launch { prefsRepo.votePoll(itemId, optionIndex) }
    }

    fun setLanguage(language: GlobalLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(language) }
    }

    fun toggleDarkTheme(currentDark: Boolean) {
        viewModelScope.launch { prefsRepo.setDarkTheme(!currentDark) }
    }

    fun setVideoQuality(quality: VideoPlaybackQuality) {
        viewModelScope.launch {
            prefsRepo.setVideoQuality(quality.id)
            val isArabic = uiState.value.isArabic
            _snackbarMessage.value = if (isArabic) {
                "تم ضبط جودة الفيديو: ${quality.title(true)} (${quality.dataUsageLabel(true)})"
            } else {
                "Video quality set to ${quality.title(false)} (${quality.dataUsageLabel(false)})"
            }
        }
    }

    fun openShareSheet(item: MediaContentItem) {
        _shareTargetItem.value = item
    }

    fun dismissShareSheet() {
        _shareTargetItem.value = null
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun updateStudioTitle(value: String) {
        _studioDraft.update { it.copy(title = value) }
    }

    fun updateStudioBody(value: String) {
        _studioDraft.update { it.copy(body = value) }
    }

    fun updateStudioHashtags(value: String) {
        _studioDraft.update { it.copy(hashtags = value) }
    }

    fun selectStudioTemplate(drawableRes: Int) {
        _studioDraft.update {
            it.copy(
                selectedTemplateRes = drawableRes,
                pickedImageUri = null,
                pickedVideoUri = null
            )
        }
        refreshStudioSourcePreview()
    }

    fun setStudioPickedImageUri(uri: Uri?) {
        _studioDraft.update {
            it.copy(
                pickedImageUri = uri,
                pickedVideoUri = null,
                enhancement = it.enhancement.copy(mediaKind = StudioMediaKind.PHOTO)
            )
        }
        refreshStudioSourcePreview()
    }

    fun setStudioPickedVideoUri(uri: Uri?) {
        _studioDraft.update {
            it.copy(
                pickedVideoUri = uri,
                pickedImageUri = null,
                enhancement = it.enhancement.copy(mediaKind = StudioMediaKind.VIDEO)
            )
        }
        refreshStudioSourcePreview()
    }

    fun selectStudioMediaKind(kind: StudioMediaKind) {
        _studioDraft.update {
            it.copy(enhancement = it.enhancement.copy(mediaKind = kind))
        }
        refreshStudioSourcePreview()
    }

    fun updateStudioEnhancement(newSettings: MediaEnhancementSettings) {
        _studioDraft.update { it.copy(enhancement = newSettings) }
        schedulePreviewReprocess()
    }

    fun selectStudioFont(fontId: String) {
        _studioDraft.update {
            it.copy(enhancement = it.enhancement.copy(selectedFontId = fontId))
        }
    }

    fun toggleStudioFontOverlay(enabled: Boolean) {
        _studioDraft.update {
            it.copy(enhancement = it.enhancement.copy(overlayTextEnabled = enabled))
        }
    }

    fun updateStudioOverlayFontSize(sizeSp: Float) {
        _studioDraft.update {
            it.copy(enhancement = it.enhancement.copy(overlayFontSizeSp = sizeSp))
        }
    }

    fun applyAutoEnhancePreset() {
        _studioDraft.update {
            val current = it.enhancement
            it.copy(
                enhancement = current.copy(
                    denoiseStrength = 0.45f,
                    sharpness = 0.58f,
                    contrast = 1.18f,
                    brightness = 8f,
                    saturation = 1.24f,
                    hdrBoost = true
                )
            )
        }
        schedulePreviewReprocess()
    }

    fun applyUltraDenoisePreset() {
        _studioDraft.update {
            val current = it.enhancement
            it.copy(
                enhancement = current.copy(
                    denoiseStrength = 0.88f,
                    sharpness = 0.42f,
                    contrast = 1.10f,
                    brightness = 4f,
                    saturation = 1.10f,
                    audioVoiceDenoise = true
                )
            )
        }
        schedulePreviewReprocess()
    }

    fun applyCinemaHdrPreset() {
        _studioDraft.update {
            val current = it.enhancement
            it.copy(
                enhancement = current.copy(
                    denoiseStrength = 0.35f,
                    sharpness = 0.66f,
                    contrast = 1.32f,
                    brightness = 6f,
                    saturation = 1.35f,
                    hdrBoost = true,
                    upscaleTarget = VideoUpscaleTarget.UHD_4K
                )
            )
        }
        schedulePreviewReprocess()
    }

    fun resetEnhancement() {
        _studioDraft.update {
            val currentKind = it.enhancement.mediaKind
            val currentFont = it.enhancement.selectedFontId
            it.copy(
                enhancement = MediaEnhancementSettings(
                    mediaKind = currentKind,
                    denoiseStrength = 0f,
                    sharpness = 0f,
                    contrast = 1f,
                    brightness = 0f,
                    saturation = 1f,
                    hdrBoost = false,
                    selectedFontId = currentFont
                )
            )
        }
        schedulePreviewReprocess()
    }

    fun toggleStudioBilingual(enabled: Boolean) {
        _studioDraft.update { it.copy(includeBilingualTag = enabled) }
    }

    fun applySmartStarterTemplate(isArabic: Boolean) {
        _studioDraft.update {
            if (isArabic) {
                it.copy(
                    title = "جسور الثقافات: لحظة ملهمة بدقة فائقة للعالم",
                    body = "تجمعنا القصص البصرية والابتكارات المحلية مهما اختلفت لغاتنا. شاركونا رؤيتكم من مدينتكم!",
                    hashtags = "#مدار #تفاهم_عالمي #تنوع_ثقافي #GlobalUnderstanding"
                )
            } else {
                it.copy(
                    title = "Bridges of Culture: Ultra-Crisp Global Story",
                    body = "Visual stories and local creativity unite us across every border. Share what inspires your community!",
                    hashtags = "#Madar #GlobalUnderstanding #CultureConnect #ShareYourStory"
                )
            }
        }
    }

    private fun refreshStudioSourcePreview() {
        previewRenderJob?.cancel()
        previewRenderJob = viewModelScope.launch {
            val draft = _studioDraft.value
            _studioDraft.update { it.copy(isProcessingMedia = true) }

            val activeUri = if (draft.enhancement.mediaKind == StudioMediaKind.VIDEO) {
                draft.pickedVideoUri ?: draft.pickedImageUri
            } else {
                draft.pickedImageUri
            }

            val (sourceBmp, meta) = MediaEnhancer.loadSourcePreview(
                context = appContext,
                mediaKind = draft.enhancement.mediaKind,
                pickedUri = activeUri,
                fallbackRes = draft.selectedTemplateRes
            )
            val enhancedBmp = sourceBmp?.let { MediaEnhancer.processPreview(it, draft.enhancement) }
            _studioDraft.update {
                it.copy(
                    sourceBitmap = sourceBmp,
                    enhancedBitmap = enhancedBmp,
                    mediaMetadata = meta,
                    isProcessingMedia = false
                )
            }
        }
    }

    private fun schedulePreviewReprocess() {
        previewRenderJob?.cancel()
        previewRenderJob = viewModelScope.launch {
            delay(85)
            val draft = _studioDraft.value
            val source = draft.sourceBitmap ?: return@launch
            _studioDraft.update { it.copy(isProcessingMedia = true) }
            val enhancedBmp = MediaEnhancer.processPreview(source, draft.enhancement)
            _studioDraft.update {
                it.copy(
                    enhancedBitmap = enhancedBmp,
                    isProcessingMedia = false
                )
            }
        }
    }

    fun executeDirectShare(
        item: MediaContentItem,
        platform: SocialPlatform,
        customCaption: String,
        hostContext: Context = appContext
    ) {
        viewModelScope.launch {
            val uri = kotlinx.coroutines.withContext(Dispatchers.IO) {
                SocialShareManager.exportDrawableToUri(appContext, item.imageRes, item.id)
            }
            val storyUrl = item.externalSourceUrl ?: "https://madar.global/story/${item.id}"
            val outcome = socialLibrary.dispatchInteractive(
                context = hostContext,
                request = SocialPublishRequest(
                    platform = platform,
                    title = item.title.get(uiState.value.language),
                    caption = customCaption,
                    mediaUrl = storyUrl,
                    localMediaUri = uri,
                    mimeType = "image/*"
                )
            )
            recordShare(item.title.get(uiState.value.language), platform, outcome, item)
        }
    }

    fun queueAsyncPublishItem(
        item: MediaContentItem,
        platform: SocialPlatform,
        customCaption: String
    ) {
        viewModelScope.launch {
            val isArabic = uiState.value.isArabic
            val uri = kotlinx.coroutines.withContext(Dispatchers.IO) {
                SocialShareManager.exportDrawableToUri(appContext, item.imageRes, item.id)
            }
            val storyUrl = item.externalSourceUrl ?: "https://madar.global/story/${item.id}"
            SocialAutomationScheduler.enqueuePublishJob(
                context = appContext,
                platform = platform,
                title = item.title.get(uiState.value.language),
                caption = customCaption,
                mediaUrl = storyUrl,
                localMediaUri = uri,
                mimeType = if (item.type == ContentType.VIDEO) "video/*" else "image/*"
            )
            _snackbarMessage.value = if (isArabic) {
                "تمت جدولة النشر غير المتزامن إلى ${platform.labelAr} بالخلفية"
            } else {
                "Queued async background publish to ${platform.labelEn}"
            }
        }
    }

    fun executeDirectWebShare(
        item: MediaContentItem,
        platform: SocialPlatform,
        customCaption: String
    ) {
        val storyUrl = item.externalSourceUrl ?: "https://madar.global/story/${item.id}"
        val opened = SocialShareManager.launchDirectWebShare(
            context = appContext,
            platform = platform,
            text = customCaption,
            mediaUrl = storyUrl
        )
        if (opened) {
            recordShare(
                item.title.get(uiState.value.language),
                platform,
                ShareLaunchOutcome.LaunchedFallback(platform, viaWeb = true),
                item
            )
        } else {
            val isArabic = uiState.value.isArabic
            _snackbarMessage.value = if (isArabic) {
                "تم نسخ النص والرابط للحافظة"
            } else {
                "Caption & share link copied to clipboard"
            }
        }
    }

    fun executeSystemShare(item: MediaContentItem, customCaption: String) {
        val uri = SocialShareManager.exportDrawableToUri(appContext, item.imageRes, item.id)
        SocialShareManager.copyToClipboard(appContext, "Madar Share", customCaption)
        SocialShareManager.openSystemChooser(appContext, customCaption, uri, "image/*")
        recordShare(item.title.get(uiState.value.language), SocialPlatform.FACEBOOK, ShareLaunchOutcome.LaunchedSystemSheet, item)
    }

    private fun buildStudioCaption(platform: SocialPlatform): Pair<String, String> {
        val draft = _studioDraft.value
        val isArabic = uiState.value.isArabic
        val title = draft.title.ifBlank {
            if (isArabic) "رسالة عالمية عبر مدار" else "Global Perspective via Madar"
        }
        val body = buildString {
            append(
                draft.body.ifBlank {
                    if (isArabic) "محتوى ملهم لتعزيز التواصل والفهم العالمي." else "Inspiring visual story for global understanding."
                }
            )
            if (draft.includeBilingualTag) {
                append(if (isArabic) "\n\n🌍 Shared globally via Madar" else "\n\n🌍 مشاركة عالمية عبر مدار")
            }
        }
        val formatted = SocialShareManager.formatCustomCaption(title, body, draft.hashtags, platform)
        return title to formatted
    }

    fun publishStudioPost(platform: SocialPlatform, hostContext: Context = appContext) {
        viewModelScope.launch {
            val draft = _studioDraft.value
            val (title, formatted) = buildStudioCaption(platform)

            val usePickedVideo = draft.enhancement.mediaKind == StudioMediaKind.VIDEO && draft.pickedVideoUri != null
            val mediaUri: Uri?
            val mimeType: String

            if (usePickedVideo) {
                mediaUri = draft.pickedVideoUri
                mimeType = "video/*"
            } else {
                _studioDraft.update { it.copy(isProcessingMedia = true) }
                val enhancedUri = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    draft.sourceBitmap?.let { src ->
                        MediaEnhancer.exportEnhancedForSharing(
                            context = appContext,
                            source = src,
                            settings = draft.enhancement,
                            overlayHeadline = title
                        )
                    } ?: draft.pickedImageUri ?: SocialShareManager.exportDrawableToUri(
                        appContext,
                        draft.selectedTemplateRes,
                        "studio_${draft.selectedTemplateRes}"
                    )
                }
                _studioDraft.update { it.copy(isProcessingMedia = false) }
                mediaUri = enhancedUri
                mimeType = "image/*"
            }

            val outcome = socialLibrary.dispatchInteractive(
                context = hostContext,
                request = SocialPublishRequest(
                    platform = platform,
                    title = title,
                    caption = formatted,
                    mediaUrl = "https://madar.global/studio",
                    localMediaUri = mediaUri,
                    mimeType = mimeType
                )
            )
            recordShare(title, platform, outcome, null)
        }
    }

    fun queueStudioBackgroundCampaign(platforms: List<SocialPlatform>) {
        if (platforms.isEmpty()) return
        viewModelScope.launch {
            val draft = _studioDraft.value
            val isArabic = uiState.value.isArabic
            val title = draft.title.ifBlank {
                if (isArabic) "رسالة عالمية عبر مدار" else "Global Perspective via Madar"
            }

            val usePickedVideo = draft.enhancement.mediaKind == StudioMediaKind.VIDEO && draft.pickedVideoUri != null
            val mediaUri: Uri?
            val mimeType: String

            if (usePickedVideo) {
                mediaUri = draft.pickedVideoUri
                mimeType = "video/*"
            } else {
                _studioDraft.update { it.copy(isProcessingMedia = true) }
                mediaUri = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    draft.sourceBitmap?.let { src ->
                        MediaEnhancer.exportEnhancedForSharing(
                            context = appContext,
                            source = src,
                            settings = draft.enhancement,
                            overlayHeadline = title
                        )
                    } ?: draft.pickedImageUri ?: SocialShareManager.exportDrawableToUri(
                        appContext,
                        draft.selectedTemplateRes,
                        "studio_${draft.selectedTemplateRes}"
                    )
                }
                _studioDraft.update { it.copy(isProcessingMedia = false) }
                mimeType = "image/*"
            }

            SocialAutomationScheduler.enqueueCampaign(
                context = appContext,
                platforms = platforms,
                title = title,
                captionProvider = { platform -> buildStudioCaption(platform).second },
                mediaUrl = "https://madar.global/studio",
                localMediaUri = mediaUri,
                mimeType = mimeType
            )

            _snackbarMessage.value = if (isArabic) {
                "تمت جدولة النشر غير المتزامن على ${platforms.size} منصات بالخلفية"
            } else {
                "Scheduled async background publishing across ${platforms.size} platforms"
            }
        }
    }

    fun retryPublishJob(jobId: String) {
        viewModelScope.launch {
            SocialAutomationScheduler.retryJob(appContext, jobId)
        }
    }

    fun cancelPublishJob(jobId: String) {
        viewModelScope.launch {
            SocialAutomationScheduler.cancelAndRemoveJob(appContext, jobId)
        }
    }

    fun clearFinishedPublishJobs() {
        viewModelScope.launch {
            SocialAutomationScheduler.clearFinishedJobs(appContext)
        }
    }

    fun refreshGlobalTrends() {
        trendsFetchJob?.cancel()
        trendsFetchJob = viewModelScope.launch {
            _globalTrendsState.value = GlobalTrendsUiState.Loading
            val result = trendsRepo.fetchGlobalCountryTrends()
            if (result.isSuccess) {
                val trends = result.getOrDefault(emptyList())
                _globalTrendsState.value = GlobalTrendsUiState.Loaded(
                    trends = trends,
                    lastUpdatedEpochMillis = System.currentTimeMillis()
                )
            } else {
                _globalTrendsState.value = GlobalTrendsUiState.Error(
                    messageAr = "تعذر الاتصال بمصادر الاتجاهات العالمية الحية حالياً. تحقق من الإنترنت وأعد المحاولة.",
                    messageEn = "Unable to reach live global search trend feeds right now. Check connection and retry."
                )
            }
        }
    }

    fun toggleGlobalAutoPublish(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setGlobalAutoPublishEnabled(enabled)
            val interval = uiState.value.persisted.globalAutoPublishIntervalHours
            GlobalAutoPublishScheduler.schedulePeriodicGlobalPublish(appContext, enabled, interval)
            val isArabic = uiState.value.isArabic
            _snackbarMessage.value = if (enabled) {
                if (isArabic) "تم تفعيل النشر التلقائي العالمي كل $interval ساعات" else "Global auto-publish enabled (every ${interval}h)"
            } else {
                if (isArabic) "تم إيقاف النشر التلقائي العالمي مؤقتاً" else "Global auto-publish paused"
            }
        }
    }

    fun setGlobalAutoPublishIntervalHours(hours: Int) {
        viewModelScope.launch {
            prefsRepo.setGlobalAutoPublishIntervalHours(hours)
            val enabled = uiState.value.persisted.globalAutoPublishEnabled
            GlobalAutoPublishScheduler.schedulePeriodicGlobalPublish(appContext, enabled, hours)
            val isArabic = uiState.value.isArabic
            _snackbarMessage.value = if (isArabic) {
                "تم ضبط دورة النشر العالمي التلقائي كل $hours ساعات"
            } else {
                "Global auto-publish cadence set to every ${hours}h"
            }
        }
    }

    fun updateGlobalAutoPublishPlatforms(platforms: Set<SocialPlatform>) {
        if (platforms.isEmpty()) return
        viewModelScope.launch {
            prefsRepo.setGlobalAutoPublishPlatforms(platforms)
        }
    }

    fun publishTrendGlobally(trend: GlobalCountryTrend) {
        viewModelScope.launch {
            val state = uiState.value
            val isArabic = state.isArabic
            val platforms = state.persisted.globalAutoPublishPlatforms.toList()
                .ifEmpty { SocialPlatform.entries }
            val uri = kotlinx.coroutines.withContext(Dispatchers.IO) {
                SocialShareManager.exportDrawableToUri(
                    appContext,
                    R.drawable.img_hero_global,
                    "trend_${trend.countryCode}"
                )
            }
            val title = "${trend.flagEmoji} ${trend.countryName(state.language)}: ${trend.topTopic}"
            SocialAutomationScheduler.enqueueCampaign(
                context = appContext,
                platforms = platforms,
                title = title,
                captionProvider = { platform ->
                    GlobalAutoPublishFormatter.buildSingleTrendCaption(
                        trend = trend,
                        platform = platform,
                        language = state.language
                    )
                },
                mediaUrl = trend.sourceUrl,
                localMediaUri = uri,
                mimeType = "image/*"
            )
            prefsRepo.updateGlobalPublishTelemetry(
                epochMillis = System.currentTimeMillis(),
                topic = title,
                countriesCount = 1
            )
            _snackbarMessage.value = if (isArabic) {
                "تمت جدولة نشر موضوع «${trend.topTopic}» عالمياً على ${platforms.size} منصات"
            } else {
                "Scheduled global publish for \"${trend.topTopic}\" across ${platforms.size} platforms"
            }
        }
    }

    fun setPushNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setPushNotificationsEnabled(enabled)
            val state = uiState.value
            val isArabic = state.isArabic
            GlobalNotificationManager.syncGlobalFcmSubscriptions(
                enabled = enabled,
                language = state.language,
                preferredTopics = state.persisted.preferredTopics
            )
            if (enabled) {
                GlobalNotificationManager.requestFcmToken { token ->
                    viewModelScope.launch { prefsRepo.setFcmToken(token) }
                }
            }
            _snackbarMessage.value = if (enabled) {
                if (isArabic) "تم تفعيل الإشعارات الفورية للوصول العالمي" else "Instant global push notifications enabled"
            } else {
                if (isArabic) "تم إيقاف الإشعارات الفورية مؤقتاً" else "Global push notifications paused"
            }
        }
    }

    fun sendInstantGlobalAlertNow() {
        val state = uiState.value
        val isArabic = state.isArabic
        val topItemTitle = state.recommendedItems.firstOrNull()?.item?.title?.get(state.language)
            ?: if (isArabic) "محتوى عالمي مميز عبر Madar" else "Featured Global Story on Madar"
        val posted = GlobalNotificationManager.notifyGlobalPublishDispatched(
            context = appContext,
            topicTitle = topItemTitle,
            platformCount = state.persisted.globalAutoPublishPlatforms.size.coerceAtLeast(1),
            language = state.language
        )
        _snackbarMessage.value = if (posted) {
            if (isArabic) "تم إرسال إشعار بث عالمي فوري بنجاح" else "Instant global broadcast notification dispatched"
        } else {
            if (isArabic) "يرجى منح إذن الإشعارات من النظام لعرض التنبيه" else "Please allow system notifications to display alerts"
        }
    }

    fun onNotificationPermissionDenied() {
        val isArabic = uiState.value.isArabic
        _snackbarMessage.value = if (isArabic) {
            "تم رفض إذن الإشعارات. يمكنك تفعيله من إعدادات التطبيق."
        } else {
            "Notification permission denied. You can enable it in Android settings."
        }
    }

    fun runGlobalAutoPublishCycleNow() {
        GlobalAutoPublishScheduler.triggerImmediateGlobalPublish(appContext)
        val isArabic = uiState.value.isArabic
        _snackbarMessage.value = if (isArabic) {
            "بدأت دورة النشر التلقائي العالمي بالخلفية عبر جميع المنصات"
        } else {
            "Global background auto-publish cycle started across platforms"
        }
    }

    fun dispatchQueuedJobInteractive(job: PublishJobEntity, hostContext: Context = appContext) {
        val platform = SocialPlatform.entries.firstOrNull { it.id == job.platformId } ?: return
        val uri = job.localMediaUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val outcome = socialLibrary.dispatchInteractive(
            context = hostContext,
            request = SocialPublishRequest(
                platform = platform,
                title = job.title,
                caption = job.caption,
                mediaUrl = job.mediaUrl,
                localMediaUri = uri,
                mimeType = job.mimeType
            )
        )
        recordShare(job.title, platform, outcome, null)
    }

    fun publishStudioViaWebLink(platform: SocialPlatform) {
        val (title, formatted) = buildStudioCaption(platform)
        val opened = SocialShareManager.launchDirectWebShare(
            context = appContext,
            platform = platform,
            text = formatted,
            mediaUrl = "https://madar.global/studio"
        )
        if (opened) {
            recordShare(title, platform, ShareLaunchOutcome.LaunchedFallback(platform, viaWeb = true), null)
        } else {
            val isArabic = uiState.value.isArabic
            _snackbarMessage.value = if (isArabic) {
                "تم نسخ النص ورابط النشر المباشر"
            } else {
                "Studio caption & link copied to clipboard"
            }
        }
    }

    private fun recordShare(
        title: String,
        platform: SocialPlatform,
        outcome: ShareLaunchOutcome,
        item: MediaContentItem?
    ) {
        val isArabic = uiState.value.isArabic
        viewModelScope.launch {
            prefsRepo.incrementShare(platform)
            if (item?.isUserSubmitted == true && currentUserId.isNotBlank() && submissionRepo != null) {
                submissionRepo.incrementSubmissionStats(
                    userId = currentUserId,
                    submissionId = item.id,
                    sharesDelta = 1L
                )
            }
        }
        val record = ShareRecord(
            id = "${System.currentTimeMillis()}_${platform.id}",
            itemTitle = title,
            platform = platform,
            language = uiState.value.language,
            timestampLabel = if (isArabic) "الآن" else "Just now"
        )
        _shareHistory.update { listOf(record) + it.take(19) }

        val msg = when (outcome) {
            is ShareLaunchOutcome.LaunchedNativeApp ->
                if (isArabic) "تم تصدير النسخة المحسّنة وفتح ${platform.labelAr}" else "Enhanced media exported & ${platform.labelEn} opened"
            is ShareLaunchOutcome.LaunchedFallback ->
                if (outcome.viaWeb) {
                    if (isArabic) "تم نسخ النص وفتح ${platform.labelAr} عبر المتصفح" else "Caption copied & opened ${platform.labelEn} web"
                } else {
                    if (isArabic) "تم تجهيز النسخة المحسّنة في نافذة المشاركة" else "Enhanced media & caption ready in Share Sheet"
                }
            ShareLaunchOutcome.LaunchedSystemSheet ->
                if (isArabic) "تم تجهيز المحتوى والوسوم في نافذة المشاركة" else "Media & caption ready in System Share"
        }
        _snackbarMessage.value = msg
    }

    private fun observeNewsCacheAndPipeline() {
        // 1. Instant local SQLite cache hydration on startup
        viewModelScope.launch {
            val cached = newsCoordinator.loadInitialCacheSnapshot()
            if (cached.isNotEmpty() && _rawProcessedNews.value.isEmpty()) {
                _rawProcessedNews.value = cached
                _newsTelemetry.value = NewsPipelineTelemetry(
                    dataOrigin = NewsDataOrigin.LOCAL_CACHE,
                    cachedArticleCount = cached.size,
                    localProcessingMs = 1L,
                    lastSyncedEpochMillis = cached.maxOfOrNull { it.cachedAtEpochMillis } ?: System.currentTimeMillis()
                )
            }
            newsCoordinator.observeCachedProcessedArticles().collect { roomItems ->
                if (roomItems.isNotEmpty()) {
                    _rawProcessedNews.value = roomItems
                }
            }
        }

        // 2. Background off-UI-thread filtering, classification scoring, and sorting pipeline
        viewModelScope.launch {
            val criteriaFlow = combine(
                _selectedNewsSortOrder,
                _selectedNewsRegion,
                _selectedNewsSource,
                prefsRepo.userState.map { it.preferredTopics }.distinctUntilChanged(),
                _searchQuery
            ) { sortOrder, region, source, preferredTopics, query ->
                NewsCriteria(sortOrder, region, source, preferredTopics, query)
            }

            val rawStateFlow = combine(
                _rawProcessedNews,
                _newsSourceStatuses,
                _newsTelemetry,
                _isNewsRefreshing,
                _newsError
            ) { rawItems, statuses, telemetry, isRefreshing, err ->
                NewsRawState(rawItems, statuses, telemetry, isRefreshing, err)
            }

            combine(rawStateFlow, criteriaFlow) { raw, criteria ->
                raw to criteria
            }.collect { (raw, criteria) ->
                if (raw.rawItems.isEmpty()) {
                    _newsRssState.value = when {
                        raw.error != null -> NewsRssUiState.Error(
                            messageAr = raw.error.first,
                            messageEn = raw.error.second
                        )
                        else -> NewsRssUiState.Loading
                    }
                    return@collect
                }

                val startNs = System.nanoTime()
                val keywords = criteria.searchQuery
                    .split(Regex("\\s+"))
                    .map { it.trim().lowercase() }
                    .filter { it.length >= 2 }

                val sortedProcessed = LocalNewsProcessor.filterAndSort(
                    items = raw.rawItems,
                    sortOrder = criteria.sortOrder,
                    selectedRegion = criteria.region,
                    selectedSource = criteria.source,
                    preferredTopics = criteria.preferredTopics,
                    searchKeywords = keywords
                )
                val sortMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

                val effectiveStatuses = raw.statuses.ifEmpty {
                    val countsBySource = raw.rawItems.groupingBy { it.article.source }.eachCount()
                    NewsPublisherSource.entries.map { src ->
                        val count = countsBySource[src] ?: 0
                        NewsSourceFeedStatus(
                            source = src,
                            activeFeedUrl = "cache://madar_news_cache.db",
                            articleCount = count,
                            isSuccess = count > 0
                        )
                    }
                }

                val updatedTelemetry = raw.telemetry.copy(
                    cachedArticleCount = raw.rawItems.size,
                    localProcessingMs = if (raw.telemetry.localProcessingMs > 0L) raw.telemetry.localProcessingMs else sortMs
                )

                val plainArticles = sortedProcessed.map { it.article }
                _rssNewsItems.value = raw.rawItems.map { processed ->
                    NewsRssParser.toMediaContentItem(processed.article).copy(
                        category = processed.topicCategory
                    )
                }
                _newsRssState.value = NewsRssUiState.Loaded(
                    articles = plainArticles,
                    sourceStatuses = effectiveStatuses,
                    lastUpdatedEpochMillis = updatedTelemetry.lastSyncedEpochMillis.takeIf { it > 0L }
                        ?: System.currentTimeMillis(),
                    isRefreshing = raw.isRefreshing,
                    processedArticles = sortedProcessed,
                    telemetry = updatedTelemetry
                )
            }
        }
    }

    private data class NewsCriteria(
        val sortOrder: NewsSortOrder,
        val region: NewsRegionGroup?,
        val source: NewsPublisherSource?,
        val preferredTopics: Set<TopicCategory>,
        val searchQuery: String
    )

    private data class NewsRawState(
        val rawItems: List<ProcessedNewsArticle>,
        val statuses: List<NewsSourceFeedStatus>,
        val telemetry: NewsPipelineTelemetry,
        val isRefreshing: Boolean,
        val error: Pair<String, String>?
    )

    fun selectNewsRegion(region: NewsRegionGroup?) {
        _selectedNewsRegion.value = region
        val currentSource = _selectedNewsSource.value
        if (region != null && currentSource != null && currentSource.regionGroup != region) {
            _selectedNewsSource.value = null
        }
    }

    fun selectNewsSource(source: NewsPublisherSource?) {
        _selectedNewsSource.value = source
        if (source != null) {
            _selectedNewsRegion.value = source.regionGroup
        }
    }

    fun selectNewsSortOrder(order: NewsSortOrder) {
        _selectedNewsSortOrder.value = order
    }

    fun refreshNewsRssFeeds() {
        newsRssFetchJob?.cancel()
        newsRssFetchJob = viewModelScope.launch {
            _isNewsRefreshing.value = true
            _newsError.value = null
            val currentPrefs = runCatching { prefsRepo.userState.first() }.getOrDefault(PersistedUserState())
            val keywords = _searchQuery.value
                .split(Regex("\\s+"))
                .map { it.trim().lowercase() }
                .filter { it.length >= 2 }

            val result = newsCoordinator.refreshAndCache(
                preferredTopics = currentPrefs.preferredTopics,
                searchKeywords = keywords,
                maxItemsPerSource = 4
            )

            if (result.isSuccess) {
                val payload = result.getOrThrow()
                _newsSourceStatuses.value = payload.sourceStatuses
                _newsTelemetry.value = payload.telemetry
                _rawProcessedNews.value = payload.processedArticles
            } else if (_rawProcessedNews.value.isEmpty()) {
                _newsError.value =
                    "تعذر تحميل الأخبار من السيرفر أو خلاصات RSS. تحقق من الشبكة وأعد المحاولة." to
                        "Unable to reach news server or RSS feeds right now. Check connection and retry."
            }
            _isNewsRefreshing.value = false
        }
    }

    fun openRssArticleExternal(article: RssNewsArticle, hostContext: Context = appContext) {
        val opened = NewsPlatformPublisher.openExternalUrl(hostContext, article.link)
        if (!opened) {
            val isRtl = uiState.value.language.isRtl
            _snackbarMessage.value = if (isRtl) {
                "تعذر فتح رابط المقال في المتصفح"
            } else {
                "Could not open article link in browser"
            }
        }
    }

    fun openShareSheetForRssArticle(article: RssNewsArticle) {
        val matched = _rssNewsItems.value.firstOrNull { it.id == article.id }
            ?: NewsRssParser.toMediaContentItem(article)
        _shareTargetItem.value = matched
    }

    fun publishStudioToNewsPlatform(source: NewsPublisherSource, hostContext: Context = appContext) {
        viewModelScope.launch {
            val language = uiState.value.language
            val draft = _studioDraft.value
            val isRtl = language.isRtl
            val title = draft.title.ifBlank {
                if (isRtl) "رسالة إخبارية من تطبيق مدار" else "Global News Dispatch via Madar"
            }
            val body = draft.body.ifBlank {
                if (isRtl) "تغطية وقصة ميدانية مشتركة عبر منصة مدار العالمية." else "Field dispatch and community report via Madar Global."
            }
            val hashtags = draft.hashtags.split(Regex("\\s+")).filter { it.isNotBlank() }
            val outcome = newsPublisher.publishToNewsPlatform(
                context = hostContext,
                request = NewsPublishRequest(
                    source = source,
                    title = title,
                    summary = body.take(180),
                    body = body,
                    author = defaultAuthorName.ifBlank { "Madar Contributor" },
                    hashtags = hashtags,
                    languageCode = language.code,
                    referenceUrl = "https://madar.global/studio"
                ),
                language = language,
                openPortalIfNoWebhook = true
            )
            recordNewsDispatchOutcome(title, outcome)
        }
    }

    fun publishStudioToSelectedNewsPlatforms(
        sources: List<NewsPublisherSource>,
        hostContext: Context = appContext
    ) {
        if (sources.isEmpty()) return
        viewModelScope.launch {
            val language = uiState.value.language
            val draft = _studioDraft.value
            val isRtl = language.isRtl
            val title = draft.title.ifBlank {
                if (isRtl) "رسالة إخبارية من تطبيق مدار" else "Global News Dispatch via Madar"
            }
            val body = draft.body.ifBlank {
                if (isRtl) "تغطية وقصة ميدانية مشتركة عبر منصة مدار العالمية." else "Field dispatch and community report via Madar Global."
            }
            val hashtags = draft.hashtags.split(Regex("\\s+")).filter { it.isNotBlank() }
            val outcomes = newsPublisher.publishToMultiplePlatforms(
                context = hostContext,
                sources = sources,
                requestTemplate = { src ->
                    NewsPublishRequest(
                        source = src,
                        title = title,
                        summary = body.take(180),
                        body = body,
                        author = defaultAuthorName.ifBlank { "Madar Contributor" },
                        hashtags = hashtags,
                        languageCode = language.code,
                        referenceUrl = "https://madar.global/studio"
                    )
                },
                language = language,
                openPortalForPrimaryFallback = sources.size == 1
            )
            val records = outcomes.map { outcome -> toNewsPublishRecord(title, outcome) }
            _recentNewsDispatches.update { (records.reversed() + it).take(12) }

            val apiSuccessCount = outcomes.count { it is NewsPublishOutcome.PublishedViaWebhook }
            val bridgeCount = outcomes.count { it is NewsPublishOutcome.DispatchedViaEditorialBridge }
            _snackbarMessage.value = if (isRtl) {
                if (apiSuccessCount > 0) {
                    "تم إرسال المحتوى إلى $apiSuccessCount منصة عبر API وتجهيز $bridgeCount صياغة تحريرية"
                } else {
                    "تم تجهيز ونسخ النشرة التحريرية لإرسالها إلى ${sources.size} منصات إخبارية"
                }
            } else {
                if (apiSuccessCount > 0) {
                    "Published to $apiSuccessCount news APIs & prepared $bridgeCount editorial dispatches"
                } else {
                    "Formatted & copied news dispatch across ${sources.size} global news platforms"
                }
            }
        }
    }

    fun publishItemToNewsPlatform(
        item: MediaContentItem,
        source: NewsPublisherSource,
        customCaption: String,
        hostContext: Context = appContext
    ) {
        viewModelScope.launch {
            val language = uiState.value.language
            val title = item.title.get(language)
            val outcome = newsPublisher.publishToNewsPlatform(
                context = hostContext,
                request = NewsPublishRequest(
                    source = source,
                    title = title,
                    summary = item.summary.get(language),
                    body = customCaption.ifBlank { item.fullStory.get(language) },
                    author = item.author.get(language),
                    hashtags = item.hashtags,
                    languageCode = language.code,
                    referenceUrl = item.externalSourceUrl ?: "https://madar.global/story/${item.id}"
                ),
                language = language,
                openPortalIfNoWebhook = true
            )
            recordNewsDispatchOutcome(title, outcome)
        }
    }

    private fun recordNewsDispatchOutcome(title: String, outcome: NewsPublishOutcome) {
        val isRtl = uiState.value.language.isRtl
        val record = toNewsPublishRecord(title, outcome)
        _recentNewsDispatches.update { (listOf(record) + it).take(12) }
        _snackbarMessage.value = when (outcome) {
            is NewsPublishOutcome.PublishedViaWebhook ->
                if (isRtl) outcome.messageAr else outcome.messageEn
            is NewsPublishOutcome.DispatchedViaEditorialBridge ->
                if (isRtl) outcome.messageAr else outcome.messageEn
            is NewsPublishOutcome.Failed ->
                if (isRtl) {
                    "تعذر النشر إلى ${outcome.source.labelAr}: ${outcome.errorMessage}"
                } else {
                    "Publish failed for ${outcome.source.labelEn}: ${outcome.errorMessage}"
                }
        }
    }

    private fun toNewsPublishRecord(title: String, outcome: NewsPublishOutcome): NewsPublishRecord {
        val now = System.currentTimeMillis()
        return when (outcome) {
            is NewsPublishOutcome.PublishedViaWebhook -> NewsPublishRecord(
                id = "${now}_${outcome.source.id}",
                source = outcome.source,
                title = title,
                viaWebhookApi = true,
                statusDetailAr = outcome.messageAr,
                statusDetailEn = outcome.messageEn,
                timestampEpochMillis = now
            )
            is NewsPublishOutcome.DispatchedViaEditorialBridge -> NewsPublishRecord(
                id = "${now}_${outcome.source.id}",
                source = outcome.source,
                title = title,
                viaWebhookApi = false,
                statusDetailAr = outcome.messageAr,
                statusDetailEn = outcome.messageEn,
                timestampEpochMillis = now
            )
            is NewsPublishOutcome.Failed -> NewsPublishRecord(
                id = "${now}_${outcome.source.id}",
                source = outcome.source,
                title = title,
                viaWebhookApi = false,
                statusDetailAr = "فشل الإرسال: ${outcome.errorMessage}",
                statusDetailEn = "Failed: ${outcome.errorMessage}",
                timestampEpochMillis = now
            )
        }
    }

    companion object {
        private const val TAG = "MadarViewModel"
    }
}
