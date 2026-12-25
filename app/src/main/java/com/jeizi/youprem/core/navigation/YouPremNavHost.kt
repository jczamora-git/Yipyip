package com.jeizi.youprem.core.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jeizi.youprem.YouPremApplication
import com.jeizi.youprem.data.local.WatchHistoryStore
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.PlaybackSource
import com.jeizi.youprem.data.repository.ExtractorRepository
import com.jeizi.youprem.feature.channel.ChannelScreen
import com.jeizi.youprem.feature.channel.ChannelViewModel
import com.jeizi.youprem.feature.channel.PlaylistScreen
import com.jeizi.youprem.feature.discover.DiscoverScreen
import com.jeizi.youprem.feature.discover.DiscoverViewModel
import com.jeizi.youprem.feature.following.FollowingScreen
import com.jeizi.youprem.feature.library.LibraryScreen
import com.jeizi.youprem.feature.library.LibraryViewModel
import com.jeizi.youprem.feature.library.LocalPlaylistDetailScreen
import com.jeizi.youprem.feature.onboarding.AppOnboardingMode
import com.jeizi.youprem.feature.onboarding.AppOnboardingScreen
import com.jeizi.youprem.feature.personalization.CreatorDiscoveryViewModel
import com.jeizi.youprem.feature.personalization.ManageCreatorsScreen
import com.jeizi.youprem.feature.personalization.PersonalizationFlowMode
import com.jeizi.youprem.feature.personalization.PersonalizationOnboardingScreen
import com.jeizi.youprem.feature.personalization.PersonalizationSettingsScreen
import com.jeizi.youprem.feature.search.SearchScreen
import com.jeizi.youprem.feature.search.SearchViewModel
import com.jeizi.youprem.feature.trending.TrendingRepository
import com.jeizi.youprem.feature.trending.TrendingScreen
import com.jeizi.youprem.feature.trending.TrendingViewModel
import com.jeizi.youprem.feature.updates.UpdateBottomSheet
import com.jeizi.youprem.feature.updates.UpdateState
import com.jeizi.youprem.feature.updates.UpdateViewModel
import com.jeizi.youprem.feature.watch.WatchScreen
import com.jeizi.youprem.feature.watch.WatchViewModel
import com.jeizi.youprem.feature.youprem.AppSettingsScreen
import com.jeizi.youprem.feature.youprem.ExploreYipyipScreen
import com.jeizi.youprem.feature.youprem.OpenSourceLicensesScreen
import com.jeizi.youprem.feature.youprem.PlayerGuideReferenceScreen
import com.jeizi.youprem.feature.youprem.WatchHistoryScreen
import com.jeizi.youprem.feature.youprem.WatchInsightsScreen
import com.jeizi.youprem.feature.youprem.WatchInsightsViewModel
import com.jeizi.youprem.feature.youprem.YourYouPremScreen
import com.jeizi.youprem.player.controller.StreamSelector
import com.jeizi.youprem.player.controller.YouPremPlayerController
import com.jeizi.youprem.player.pip.PipCapabilities
import com.jeizi.youprem.player.pip.PipEligibility
import com.jeizi.youprem.player.pip.PipEligibilityInput
import com.jeizi.youprem.player.pip.PipHostState
import com.jeizi.youprem.player.service.YouPremPlaybackService

private const val SESSION_TAG = "YouPremPlayer"

private object Routes {
    const val APP_INTRO = "app_intro"
    const val APP_INTRO_REPLAY = "app_intro_replay"
    const val ONBOARDING = "onboarding"
    const val WATCH = "watch?url={url}"
    const val CHANNEL = "channel?url={url}"
    const val PLAYLIST = "playlist?url={url}"
    const val LOCAL_PLAYLIST = "local_playlist?id={id}"
    const val YOUR_CREATORS = "your_creators"
    const val WATCH_HISTORY = "watch_history"
    const val WATCH_INSIGHTS = "watch_insights"
    const val APP_SETTINGS = "app_settings"
    const val PLAYER_GUIDE = "player_guide"
    const val EXPLORE_YIPYIP = "explore_yipyip"
    const val LICENSES = "licenses"
    const val PERSONALIZATION_SETTINGS = "personalization_settings"
    const val EDIT_INTERESTS = "edit_interests"
    const val MANAGE_CREATORS = "manage_creators"
    const val TRENDING = "trending"

    fun watch(url: String): String = "watch?url=${Uri.encode(url)}"
    fun channel(url: String): String = "channel?url=${Uri.encode(url)}"
    fun playlist(url: String): String = "playlist?url=${Uri.encode(url)}"
    fun localPlaylist(id: String): String = "local_playlist?id=${Uri.encode(id)}"
}

/**
 * Activity-scoped owner of the single active [YouPremPlayerController] so configuration
 * changes and in-app navigation (Watch Page <-> Floating Mini-player) reuse the exact
 * same ExoPlayer instance with zero ghost audio or leaked players.
 */
class PlaybackSessionViewModel : ViewModel() {
    private val _activeController = MutableStateFlow<YouPremPlayerController?>(
        YouPremPlaybackService.peekController()
    )
    val activeController: StateFlow<YouPremPlayerController?> = _activeController.asStateFlow()

    fun ensureController(
        context: Context,
        onRefreshSource: suspend (videoUrl: String) -> PlaybackSource?,
        watchHistoryStore: WatchHistoryStore? = null
    ): YouPremPlayerController {
        val controller = YouPremPlaybackService.ensureController(
            context = context,
            onRefreshSource = onRefreshSource,
            watchHistoryStore = watchHistoryStore
        )
        if (_activeController.value !== controller) {
            Log.d(SESSION_TAG, "PlaybackSessionViewModel attached service controller=${controller.instanceId}")
            _activeController.value = controller
        }
        return controller
    }

    fun closeMiniPlayer(context: Context? = null) {
        if (context != null) {
            YouPremPlaybackService.stopAndClose(context)
        } else {
            _activeController.value?.stopAndClear()
        }
    }

    fun releaseController() {
        // Service owns the single authoritative ExoPlayer lifecycle so background playback
        // survives UI/Activity destruction. Explicit stop/close uses YouPremPlaybackService.stopAndClose.
        _activeController.value = YouPremPlaybackService.peekController()
    }

    override fun onCleared() {
        super.onCleared()
    }
}

@Composable
fun YouPremNavHost(
    repository: ExtractorRepository,
    isInPipMode: Boolean = false,
    onUpdatePipState: (PipHostState) -> Unit = {},
    onRequestEnterPip: () -> Boolean = { false }
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val app = context.applicationContext as? YouPremApplication
    val savedStore = app?.savedVideosStore
    val playlistsStore = app?.localPlaylistsStore
    val searchHistoryStore = app?.searchHistoryStore
    val watchHistoryStore = app?.watchHistoryStore
    val interestStore = app?.interestPreferencesStore
    val followingStore = app?.followingStore
    val playbackPrefsStore = app?.playbackPreferencesStore
    val updateRepository = app?.updateRepository
    val updatePrefsStore = app?.updatePreferencesStore
    val updateViewModel: UpdateViewModel? = if (updateRepository != null && updatePrefsStore != null) {
        viewModel(factory = UpdateViewModel.Factory(updateRepository, updatePrefsStore))
    } else {
        null
    }
    var scrollLibraryToHistory by remember { mutableStateOf(false) }
    val sessionViewModel: PlaybackSessionViewModel = viewModel()

    // Single authoritative startup destination:
    // 1. New user (no intro completed, no personalization) -> App Onboarding
    // 2. Intro done, personalization incomplete -> Personalization Onboarding
    // 3. Existing personalized user -> Discover
    val initialRoute = remember {
        when {
            interestStore?.shouldShowAppIntro == true -> Routes.APP_INTRO
            interestStore?.shouldOfferOnboarding == true -> Routes.ONBOARDING
            else -> TopLevelDestination.DISCOVER.route
        }
    }

    // Shared ViewModels scoped to the Activity so Discover feeds and Search query/results
    // stay cached when switching between tabs.
    val trendingRepository = remember(repository) { TrendingRepository(repository) }
    val discoverViewModel: DiscoverViewModel = viewModel(
        factory = DiscoverViewModel.Factory(
            repository = repository,
            savedVideosStore = savedStore,
            interestPreferencesStore = interestStore,
            followingStore = followingStore,
            watchHistoryStore = watchHistoryStore,
            searchHistoryStore = searchHistoryStore,
            trendingRepository = trendingRepository
        )
    )
    val searchViewModel: SearchViewModel = viewModel(
        factory = SearchViewModel.Factory(repository, searchHistoryStore, watchHistoryStore)
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentTopLevel = TopLevelDestination.entries.firstOrNull { it.route == currentRoute }
    val showFloatingDock = currentTopLevel != null
    val isOnWatchRoute = currentRoute?.startsWith("watch") == true
    val isOnOnboardingRoute = currentRoute == Routes.ONBOARDING || currentRoute == Routes.APP_INTRO
    val activeController by sessionViewModel.activeController.collectAsState()
    val playerState by (activeController?.uiState
        ?: remember { MutableStateFlow(com.jeizi.youprem.player.controller.PlayerUiState()) })
        .collectAsState()
    val showMiniPlayer = playerState.hasActiveMedia && !isOnWatchRoute && !isOnOnboardingRoute
    val backgroundPlaybackEnabled by (playbackPrefsStore?.backgroundPlaybackEnabled
        ?: remember { MutableStateFlow(true) })
        .collectAsState()
    val pipEnabled by (playbackPrefsStore?.pipEnabled
        ?: remember { MutableStateFlow(true) })
        .collectAsState()
    val pipCapability = remember(context) { PipCapabilities.detect(context) }
    var isSystemPipAllowed by remember(context) {
        mutableStateOf(PipCapabilities.isSystemPipPermissionAllowed(context))
    }
    val pipInput = PipEligibilityInput(
        isHostPipSupported = pipCapability.isSupported && isSystemPipAllowed,
        isPipEnabledByUser = pipEnabled,
        isOnWatchScreen = isOnWatchRoute,
        hasActiveMedia = playerState.hasActiveMedia,
        isPlaying = playerState.isPlaying,
        hasVideoFrame = playerState.hasRenderedFirstFrame,
        isAudioOnly = false,
        hasError = playerState.errorMessage != null,
        isEnded = playerState.isEnded,
        isInPipMode = isInPipMode,
        isOnboarding = isOnOnboardingRoute
    )
    val canEnterPipManually = PipEligibility.canEnterPipManually(pipInput)
    val canAutoEnterPip = PipEligibility.canAutoEnterPip(pipInput)
    val (pipRatioNum, pipRatioDen) = remember(playerState.videoAspectRatio) {
        PipEligibility.computeClampedAspectRatio(playerState.videoAspectRatio)
    }
    val pipHostState = remember(canAutoEnterPip, pipRatioNum, pipRatioDen) {
        PipHostState(
            canAutoEnter = canAutoEnterPip,
            aspectRatioNumerator = pipRatioNum,
            aspectRatioDenominator = pipRatioDen
        )
    }
    LaunchedEffect(pipHostState) {
        onUpdatePipState(pipHostState)
    }
    val updateState by (updateViewModel?.state
        ?: remember { MutableStateFlow<UpdateState>(UpdateState.Idle) })
        .collectAsState()
    val showUpdateSheet by (updateViewModel?.isSheetVisible
        ?: remember { MutableStateFlow(false) })
        .collectAsState()

    // Lightweight automatic update check (rate-limited to once every 24 hours).
    LaunchedEffect(updateViewModel) {
        updateViewModel?.performAutomaticCheckIfDue(context)
    }

    // Only present queued automatic update prompts on Discover (never during onboarding,
    // fullscreen playback, or over other destinations' modals).
    LaunchedEffect(currentRoute, updateState) {
        if (currentRoute == TopLevelDestination.DISCOVER.route) {
            updateViewModel?.tryPresentQueuedPrompt()
        }
    }

    // Start the native foreground playback service while Yipyip is foregrounded and media is active
    // so Android 14+ foreground-service start restrictions are always satisfied.
    LaunchedEffect(playerState.hasActiveMedia, playerState.isPlaying, backgroundPlaybackEnabled) {
        if (playerState.hasActiveMedia && (playerState.isPlaying || backgroundPlaybackEnabled)) {
            YouPremPlaybackService.ensureForegroundStarted(context)
        }
    }

    // Observe the APP/Activity lifecycle (NOT individual NavBackStackEntry destinations).
    // When Background Playback is ON and media is active, ON_PAUSE keeps audio playing
    // in the foreground service instead of pausing ExoPlayer.
    val appLifecycleOwner = LocalLifecycleOwner.current
    val hostActivity = remember(context) { context.findHostActivity() }
    var pausedDueToBackgroundSetting by remember { mutableStateOf(false) }
    DisposableEffect(appLifecycleOwner, activeController, hostActivity, backgroundPlaybackEnabled, isInPipMode, canAutoEnterPip) {
        val controller = activeController
        val observer = LifecycleEventObserver { _, event ->
            val active = controller ?: return@LifecycleEventObserver
            val changingConfig = hostActivity?.isChangingConfigurations == true
            val inPipOrEntering = isInPipMode ||
                hostActivity?.isInPictureInPictureMode == true ||
                canAutoEnterPip
            when (event) {
                Lifecycle.Event.ON_PAUSE -> if (!changingConfig) {
                    if (inPipOrEntering) {
                        pausedDueToBackgroundSetting = false
                        active.flushHistoryForBackground()
                    } else {
                        val allowBackground = backgroundPlaybackEnabled &&
                            active.uiState.value.hasActiveMedia &&
                            (active.player.isPlaying || active.player.playWhenReady)
                        if (allowBackground) {
                            pausedDueToBackgroundSetting = false
                            active.flushHistoryForBackground()
                        } else if (!backgroundPlaybackEnabled) {
                            pausedDueToBackgroundSetting = true
                            active.onPauseLifecycle()
                        }
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    isSystemPipAllowed = PipCapabilities.isSystemPipPermissionAllowed(context)
                    updateViewModel?.recheckInstallPermissionAndProceed(context)
                    if (!changingConfig && pausedDueToBackgroundSetting) {
                        pausedDueToBackgroundSetting = false
                        active.onResumeLifecycle()
                    }
                }
                else -> Unit
            }
        }
        appLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { appLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun navigateToTopLevel(destination: TopLevelDestination) {
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun exitOnboardingToDiscover() {
        navController.navigate(TopLevelDestination.DISCOVER.route) {
            popUpTo(Routes.ONBOARDING) { inclusive = true }
            launchSingleTop = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = initialRoute,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(Routes.APP_INTRO) {
                val exitIntro: () -> Unit = {
                    interestStore?.markAppIntroCompleted()
                    val nextRoute = if (interestStore?.shouldOfferOnboarding == true) {
                        Routes.ONBOARDING
                    } else {
                        TopLevelDestination.DISCOVER.route
                    }
                    navController.navigate(nextRoute) {
                        popUpTo(Routes.APP_INTRO) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                AppOnboardingScreen(
                    mode = AppOnboardingMode.FIRST_LAUNCH,
                    onFinish = exitIntro,
                    onSkip = exitIntro
                )
            }

            composable(Routes.APP_INTRO_REPLAY) {
                AppOnboardingScreen(
                    mode = AppOnboardingMode.REPLAY,
                    onFinish = { navController.popBackStack() },
                    onSkip = { navController.popBackStack() },
                    onBackExitReplay = { navController.popBackStack() },
                    bottomInsetPadding = if (showMiniPlayer) 104.dp else 0.dp
                )
            }

            composable(Routes.ONBOARDING) {
                if (interestStore != null && followingStore != null) {
                    val creatorViewModel: CreatorDiscoveryViewModel = viewModel(
                        factory = CreatorDiscoveryViewModel.Factory(repository, followingStore)
                    )
                    PersonalizationOnboardingScreen(
                        interestStore = interestStore,
                        followingStore = followingStore,
                        creatorViewModel = creatorViewModel,
                        onSkip = ::exitOnboardingToDiscover,
                        onComplete = ::exitOnboardingToDiscover,
                        onOpenChannel = { channelUrl ->
                            navController.navigate(Routes.channel(channelUrl))
                        }
                    )
                }
            }

            composable(TopLevelDestination.DISCOVER.route) {
                DiscoverScreen(
                    viewModel = discoverViewModel,
                    onVideoClick = { video ->
                        navController.navigate(Routes.watch(video.url))
                    },
                    onSearchClick = {
                        navigateToTopLevel(TopLevelDestination.SEARCH)
                    },
                    onCategoryClick = { category ->
                        searchViewModel.onQueryChanged(category.searchQuery)
                        searchViewModel.submitSearch()
                        navigateToTopLevel(TopLevelDestination.SEARCH)
                    },
                    onOpenPersonalization = {
                        navController.navigate(Routes.PERSONALIZATION_SETTINGS)
                    },
                    onOpenTrending = {
                        navController.navigate(Routes.TRENDING) { launchSingleTop = true }
                    },
                    followingStore = followingStore,
                    onOpenCreator = { channelUrl ->
                        navController.navigate(Routes.channel(channelUrl)) { launchSingleTop = true }
                    },
                    onManageCreators = {
                        navController.navigate(Routes.YOUR_CREATORS) { launchSingleTop = true }
                    }
                )
            }

            composable(Routes.TRENDING) {
                val trendingViewModel: TrendingViewModel = viewModel(
                    factory = TrendingViewModel.Factory(trendingRepository)
                )
                TrendingScreen(
                    viewModel = trendingViewModel,
                    onVideoClick = { video ->
                        navController.navigate(Routes.watch(video.url))
                    },
                    onBack = { navController.popBackStack() },
                    bottomPadding = if (showMiniPlayer) 112.dp else 36.dp
                )
            }

            composable(TopLevelDestination.SEARCH.route) {
                SearchScreen(
                    viewModel = searchViewModel,
                    onVideoSelected = { video ->
                        navController.navigate(Routes.watch(video.url))
                    }
                )
            }

            composable(TopLevelDestination.YOUPREM.route) {
                YourYouPremScreen(
                    onOpenYourCreators = {
                        navController.navigate(Routes.YOUR_CREATORS) { launchSingleTop = true }
                    },
                    onOpenWatchInsights = {
                        navController.navigate(Routes.WATCH_INSIGHTS) { launchSingleTop = true }
                    },
                    onOpenPreferences = {
                        navController.navigate(Routes.PERSONALIZATION_SETTINGS) { launchSingleTop = true }
                    },
                    onOpenAppSettings = {
                        navController.navigate(Routes.APP_SETTINGS) { launchSingleTop = true }
                    },
                    onOpenLicenses = {
                        navController.navigate(Routes.LICENSES) { launchSingleTop = true }
                    },
                    bottomPadding = if (showMiniPlayer) 204.dp else 112.dp
                )
            }

            composable(Routes.YOUR_CREATORS) {
                if (followingStore != null) {
                    FollowingScreen(
                        followingStore = followingStore,
                        onOpenChannel = { channelUrl ->
                            navController.navigate(Routes.channel(channelUrl)) {
                                launchSingleTop = true
                            }
                        },
                        onDiscoverCreators = {
                            navController.navigate(Routes.MANAGE_CREATORS) { launchSingleTop = true }
                        },
                        onManageCreators = {
                            navController.navigate(Routes.MANAGE_CREATORS) { launchSingleTop = true }
                        }
                    )
                }
            }

            composable(Routes.WATCH_HISTORY) {
                if (watchHistoryStore != null) {
                    WatchHistoryScreen(
                        watchHistoryStore = watchHistoryStore,
                        onVideoClick = { video ->
                            navController.navigate(Routes.watch(video.url))
                        },
                        onBack = { navController.popBackStack() },
                        bottomPadding = if (showMiniPlayer) 112.dp else 36.dp
                    )
                }
            }

            composable(Routes.WATCH_INSIGHTS) {
                if (watchHistoryStore != null) {
                    val insightsViewModel: WatchInsightsViewModel = viewModel(
                        factory = WatchInsightsViewModel.Factory(watchHistoryStore, interestStore)
                    )
                    WatchInsightsScreen(
                        viewModel = insightsViewModel,
                        onBack = { navController.popBackStack() },
                        bottomPadding = if (showMiniPlayer) 112.dp else 36.dp
                    )
                }
            }

            composable(Routes.APP_SETTINGS) {
                val installedVersion = remember(context, updateRepository) {
                    updateRepository?.getInstalledVersion(context)
                        ?: com.jeizi.youprem.feature.updates.InstalledAppVersion(
                            versionName = com.jeizi.youprem.core.design.YipyipAppInfo.VERSION_NAME,
                            versionCode = com.jeizi.youprem.core.design.YipyipAppInfo.VERSION_CODE.toLong(),
                            packageName = context.packageName,
                            isDebugSigned = false
                        )
                }
                AppSettingsScreen(
                    watchHistoryStore = watchHistoryStore,
                    searchHistoryStore = searchHistoryStore,
                    playbackPreferencesStore = playbackPrefsStore,
                    isPipSupported = pipCapability.isSupported,
                    isPipDeviceFeaturePresent = pipCapability.hasSystemFeature,
                    isSystemPipPermissionAllowed = isSystemPipAllowed,
                    onManagePipPermission = { PipCapabilities.openPipSettings(context) },
                    installedVersion = installedVersion,
                    updateState = updateState,
                    isUpdateSheetVisible = showUpdateSheet,
                    onCheckForUpdates = {
                        val vm = updateViewModel ?: return@AppSettingsScreen
                        if (updateState is UpdateState.UpdateAvailable ||
                            updateState is UpdateState.Downloading ||
                            updateState is UpdateState.ReadyToInstall ||
                            updateState is UpdateState.InstallPermissionRequired
                        ) {
                            vm.openSheetForCurrentUpdate()
                        } else {
                            vm.checkForUpdates(context = context, manual = true)
                        }
                    },
                    onViewAvailableUpdate = {
                        updateViewModel?.openSheetForCurrentUpdate()
                    },
                    onOpenPlayerGuide = {
                        navController.navigate(Routes.PLAYER_GUIDE) { launchSingleTop = true }
                    },
                    onOpenExploreYipyip = {
                        navController.navigate(Routes.EXPLORE_YIPYIP) { launchSingleTop = true }
                    },
                    onReplayIntro = {
                        navController.navigate(Routes.APP_INTRO_REPLAY) { launchSingleTop = true }
                    },
                    onBack = { navController.popBackStack() },
                    bottomPadding = if (showMiniPlayer) 112.dp else 36.dp
                )
            }

            composable(Routes.PLAYER_GUIDE) {
                PlayerGuideReferenceScreen(
                    onBack = { navController.popBackStack() },
                    bottomPadding = if (showMiniPlayer) 112.dp else 36.dp
                )
            }

            composable(Routes.EXPLORE_YIPYIP) {
                ExploreYipyipScreen(
                    onReplayIntro = {
                        navController.navigate(Routes.APP_INTRO_REPLAY) { launchSingleTop = true }
                    },
                    onBack = { navController.popBackStack() },
                    bottomPadding = if (showMiniPlayer) 112.dp else 36.dp
                )
            }

            composable(Routes.LICENSES) {
                OpenSourceLicensesScreen(
                    onBack = { navController.popBackStack() },
                    bottomPadding = if (showMiniPlayer) 112.dp else 36.dp
                )
            }

            composable(TopLevelDestination.LIBRARY.route) {
                if (savedStore != null) {
                    val libraryViewModel: LibraryViewModel = viewModel(
                        factory = LibraryViewModel.Factory(
                            repository = repository,
                            followingStore = followingStore,
                            playlistsStore = playlistsStore,
                            savedVideosStore = savedStore,
                            watchHistoryStore = watchHistoryStore
                        )
                    )
                    LibraryScreen(
                        viewModel = libraryViewModel,
                        playlistsStore = playlistsStore,
                        onVideoClick = { video ->
                            navController.navigate(Routes.watch(video.url))
                        },
                        onCreatorClick = { channelUrl ->
                            navController.navigate(Routes.channel(channelUrl)) {
                                launchSingleTop = true
                            }
                        },
                        onPlaylistClick = { playlistId ->
                            navController.navigate(Routes.localPlaylist(playlistId)) {
                                launchSingleTop = true
                            }
                        },
                        onDiscoverCreators = {
                            navController.navigate(Routes.MANAGE_CREATORS) {
                                launchSingleTop = true
                            }
                        },
                        scrollToHistory = scrollLibraryToHistory,
                        onConsumedScrollToHistory = { scrollLibraryToHistory = false },
                        bottomPadding = if (showMiniPlayer) 204.dp else 112.dp
                    )
                }
            }

            composable(
                route = Routes.LOCAL_PLAYLIST,
                arguments = listOf(
                    navArgument("id") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                if (playlistsStore != null) {
                    val playlistId = Uri.decode(backStackEntry.arguments?.getString("id").orEmpty())
                    LocalPlaylistDetailScreen(
                        playlistId = playlistId,
                        playlistsStore = playlistsStore,
                        onVideoClick = { video ->
                            navController.navigate(Routes.watch(video.url))
                        },
                        onBack = { navController.popBackStack() },
                        bottomPadding = if (showMiniPlayer) 112.dp else 36.dp
                    )
                }
            }

            composable(Routes.PERSONALIZATION_SETTINGS) {
                if (interestStore != null && followingStore != null) {
                    PersonalizationSettingsScreen(
                        interestStore = interestStore,
                        followingStore = followingStore,
                        onEditInterests = { navController.navigate(Routes.EDIT_INTERESTS) },
                        onManageCreators = { navController.navigate(Routes.MANAGE_CREATORS) },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            composable(Routes.EDIT_INTERESTS) {
                if (interestStore != null && followingStore != null) {
                    val creatorViewModel: CreatorDiscoveryViewModel = viewModel(
                        factory = CreatorDiscoveryViewModel.Factory(repository, followingStore)
                    )
                    PersonalizationOnboardingScreen(
                        interestStore = interestStore,
                        followingStore = followingStore,
                        creatorViewModel = creatorViewModel,
                        onSkip = { navController.popBackStack() },
                        onComplete = { navController.popBackStack() },
                        onOpenChannel = { channelUrl ->
                            navController.navigate(Routes.channel(channelUrl)) {
                                launchSingleTop = true
                            }
                        },
                        mode = PersonalizationFlowMode.EDIT_PREFERENCES,
                        bottomInsetPadding = if (showMiniPlayer) 104.dp else 0.dp
                    )
                }
            }

            composable(Routes.MANAGE_CREATORS) {
                if (followingStore != null) {
                    val creatorViewModel: CreatorDiscoveryViewModel = viewModel(
                        factory = CreatorDiscoveryViewModel.Factory(repository, followingStore)
                    )
                    ManageCreatorsScreen(
                        followingStore = followingStore,
                        creatorViewModel = creatorViewModel,
                        onOpenChannel = { channelUrl ->
                            navController.navigate(Routes.channel(channelUrl))
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            composable(
                route = Routes.CHANNEL,
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                if (followingStore != null) {
                    val channelUrl = Uri.decode(backStackEntry.arguments?.getString("url").orEmpty())
                    val channelViewModel: ChannelViewModel = viewModel(
                        key = channelUrl,
                        factory = ChannelViewModel.Factory(channelUrl, repository, followingStore)
                    )
                    ChannelScreen(
                        viewModel = channelViewModel,
                        followingStore = followingStore,
                        onVideoClick = { video ->
                            navController.navigate(Routes.watch(video.url))
                        },
                        onPlaylistClick = { playlist ->
                            navController.navigate(Routes.playlist(playlist.url)) {
                                launchSingleTop = true
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            composable(
                route = Routes.PLAYLIST,
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val playlistUrl = Uri.decode(backStackEntry.arguments?.getString("url").orEmpty())
                PlaylistScreen(
                    playlistUrl = playlistUrl,
                    repository = repository,
                    onVideoClick = { video ->
                        navController.navigate(Routes.watch(video.url))
                    },
                    onCreatorClick = { channelUrl ->
                        navController.navigate(Routes.channel(channelUrl)) {
                            launchSingleTop = true
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.WATCH,
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val encodedUrl = backStackEntry.arguments?.getString("url").orEmpty()
                val videoUrl = Uri.decode(encodedUrl)
                val controller = sessionViewModel.ensureController(
                    context = context,
                    onRefreshSource = { url ->
                        when (val result = repository.getVideoDetails(url)) {
                            is ExtractorResult.Success ->
                                StreamSelector.selectBestPlaybackSource(result.data)
                            is ExtractorResult.Failure -> null
                        }
                    },
                    watchHistoryStore = watchHistoryStore
                )
                val isSameVideo = controller.isSameActiveVideo(videoUrl)
                val watchViewModel: WatchViewModel = viewModel(
                    key = videoUrl,
                    factory = WatchViewModel.Factory(
                        initialVideoUrl = videoUrl,
                        repository = repository,
                        savedVideosStore = savedStore,
                        restoredDetails = if (isSameVideo) controller.currentDetailsSnapshot() else null,
                        restoredSource = if (isSameVideo) controller.currentSourceSnapshot() else null
                    )
                )
                WatchScreen(
                    viewModel = watchViewModel,
                    controller = controller,
                    onLeaveWatchPage = { /* Session remains alive for in-app floating mini-player. */ },
                    onBack = { navController.popBackStack() },
                    onCreatorClick = { channelUrl ->
                        navController.navigate(Routes.channel(channelUrl)) {
                            launchSingleTop = true
                        }
                    },
                    isInPipMode = isInPipMode,
                    canEnterPip = canEnterPipManually,
                    onEnterPip = { onRequestEnterPip() }
                )
            }
        }

        Column(
            modifier = Modifier.align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            YouPremMiniPlayer(
                visible = showMiniPlayer && !isInPipMode,
                controller = activeController,
                playerState = playerState,
                onTapBody = {
                    val activeUrl = playerState.activeVideoUrl ?: return@YouPremMiniPlayer
                    navController.navigate(Routes.watch(activeUrl)) {
                        launchSingleTop = true
                    }
                },
                onTogglePlayPause = {
                    activeController?.togglePlayPause()
                },
                onClose = {
                    sessionViewModel.closeMiniPlayer(context)
                },
                modifier = Modifier.then(
                    if (showFloatingDock) {
                        Modifier
                    } else {
                        Modifier
                            .navigationBarsPadding()
                            .padding(bottom = 12.dp)
                    }
                )
            )

            AnimatedVisibility(
                visible = showFloatingDock && !isInPipMode,
                enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(220)),
                exit = fadeOut(tween(140)) + slideOutVertically(targetOffsetY = { it / 2 }, animationSpec = tween(180))
            ) {
                YouPremFloatingDock(
                    selectedDestination = currentTopLevel ?: TopLevelDestination.DISCOVER,
                    onDestinationSelected = ::navigateToTopLevel
                )
            }
        }

        if (showUpdateSheet && updateViewModel != null) {
            UpdateBottomSheet(
                state = updateState,
                onDownload = { updateViewModel.startDownload(context) },
                onCancelDownload = { updateViewModel.cancelDownload(context) },
                onRetryDownload = { updateViewModel.startDownload(context) },
                onInstall = { updateViewModel.installUpdate(context) },
                onOpenInstallSettings = { updateViewModel.openUnknownSourcesSettings(context) },
                onDismiss = { updateViewModel.dismissSheet() }
            )
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
