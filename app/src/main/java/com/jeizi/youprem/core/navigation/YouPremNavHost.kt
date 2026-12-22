package com.jeizi.youprem.core.navigation

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.jeizi.youprem.feature.discover.DiscoverScreen
import com.jeizi.youprem.feature.discover.DiscoverViewModel
import com.jeizi.youprem.feature.following.FollowingScreen
import com.jeizi.youprem.feature.library.LibraryScreen
import com.jeizi.youprem.feature.personalization.CreatorDiscoveryViewModel
import com.jeizi.youprem.feature.personalization.EditInterestsScreen
import com.jeizi.youprem.feature.personalization.ManageCreatorsScreen
import com.jeizi.youprem.feature.personalization.PersonalizationOnboardingScreen
import com.jeizi.youprem.feature.personalization.PersonalizationSettingsScreen
import com.jeizi.youprem.feature.search.SearchScreen
import com.jeizi.youprem.feature.search.SearchViewModel
import com.jeizi.youprem.feature.watch.WatchScreen
import com.jeizi.youprem.feature.watch.WatchViewModel
import com.jeizi.youprem.player.controller.StreamSelector
import com.jeizi.youprem.player.controller.YouPremPlayerController

private const val SESSION_TAG = "YouPremPlayer"

private object Routes {
    const val ONBOARDING = "onboarding"
    const val WATCH = "watch?url={url}"
    const val CHANNEL = "channel?url={url}"
    const val PERSONALIZATION_SETTINGS = "personalization_settings"
    const val EDIT_INTERESTS = "edit_interests"
    const val MANAGE_CREATORS = "manage_creators"

    fun watch(url: String): String = "watch?url=${Uri.encode(url)}"
    fun channel(url: String): String = "channel?url=${Uri.encode(url)}"
}

/**
 * Owns the single active [YouPremPlayerController] so configuration changes
 * (such as rotating into fullscreen from Watch Page) reuse the exact same ExoPlayer
 * instance with zero ghost audio or leaked players. Releases cleanly in [onCleared]
 * or when explicitly leaving the Watch Page.
 */
class PlaybackSessionViewModel : ViewModel() {
    private var playerController: YouPremPlayerController? = null

    fun ensureController(
        context: Context,
        onRefreshSource: suspend (videoUrl: String) -> PlaybackSource?,
        watchHistoryStore: WatchHistoryStore? = null
    ): YouPremPlayerController {
        val existing = playerController
        if (existing != null) {
            existing.updateRefreshCallback(onRefreshSource)
            existing.updateWatchHistoryStore(watchHistoryStore)
            return existing
        }
        return YouPremPlayerController(
            context = context.applicationContext,
            onRefreshSource = onRefreshSource,
            watchHistoryStore = watchHistoryStore
        ).also { created ->
            Log.d(SESSION_TAG, "PlaybackSessionViewModel created controller=${created.instanceId}")
            playerController = created
        }
    }

    fun releaseController() {
        val current = playerController ?: return
        Log.d(SESSION_TAG, "PlaybackSessionViewModel releasing controller=${current.instanceId}")
        playerController = null
        current.release()
    }

    override fun onCleared() {
        releaseController()
        super.onCleared()
    }
}

@Composable
fun YouPremNavHost(repository: ExtractorRepository) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val app = context.applicationContext as? YouPremApplication
    val savedStore = app?.savedVideosStore
    val searchHistoryStore = app?.searchHistoryStore
    val watchHistoryStore = app?.watchHistoryStore
    val interestStore = app?.interestPreferencesStore
    val followingStore = app?.followingStore
    val sessionViewModel: PlaybackSessionViewModel = viewModel()

    // Offer personalization onboarding once on first launch; never repeat once completed or skipped.
    val initialRoute = remember {
        if (interestStore?.shouldOfferOnboarding == true) {
            Routes.ONBOARDING
        } else {
            TopLevelDestination.DISCOVER.route
        }
    }

    // Shared ViewModels scoped to the Activity so Discover feeds and Search query/results
    // stay cached when switching between tabs.
    val discoverViewModel: DiscoverViewModel = viewModel(
        factory = DiscoverViewModel.Factory(
            repository = repository,
            savedVideosStore = savedStore,
            interestPreferencesStore = interestStore,
            followingStore = followingStore,
            watchHistoryStore = watchHistoryStore
        )
    )
    val searchViewModel: SearchViewModel = viewModel(
        factory = SearchViewModel.Factory(repository, searchHistoryStore, watchHistoryStore)
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentTopLevel = TopLevelDestination.entries.firstOrNull { it.route == currentRoute }
    val showFloatingDock = currentTopLevel != null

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
                    }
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

            composable(TopLevelDestination.FOLLOWING.route) {
                if (followingStore != null) {
                    FollowingScreen(
                        followingStore = followingStore,
                        onOpenChannel = { channelUrl ->
                            navController.navigate(Routes.channel(channelUrl))
                        },
                        onDiscoverCreators = {
                            navController.navigate(Routes.MANAGE_CREATORS)
                        },
                        onManageCreators = {
                            navController.navigate(Routes.MANAGE_CREATORS)
                        }
                    )
                }
            }

            composable(TopLevelDestination.LIBRARY.route) {
                if (savedStore != null) {
                    LibraryScreen(
                        savedVideosStore = savedStore,
                        onVideoClick = { video ->
                            navController.navigate(Routes.watch(video.url))
                        }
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
                if (interestStore != null) {
                    EditInterestsScreen(
                        interestStore = interestStore,
                        onBack = { navController.popBackStack() }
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
                    ChannelScreen(
                        channelUrl = channelUrl,
                        repository = repository,
                        followingStore = followingStore,
                        onVideoClick = { video ->
                            navController.navigate(Routes.watch(video.url))
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            composable(
                route = Routes.WATCH,
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val encodedUrl = backStackEntry.arguments?.getString("url").orEmpty()
                val videoUrl = Uri.decode(encodedUrl)
                val watchViewModel: WatchViewModel = viewModel(
                    key = videoUrl,
                    factory = WatchViewModel.Factory(videoUrl, repository, savedStore)
                )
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
                WatchScreen(
                    viewModel = watchViewModel,
                    controller = controller,
                    onLeaveWatchPage = { sessionViewModel.releaseController() },
                    onBack = { navController.popBackStack() }
                )
            }
        }

        AnimatedVisibility(
            visible = showFloatingDock,
            enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(220)),
            exit = fadeOut(tween(140)) + slideOutVertically(targetOffsetY = { it / 2 }, animationSpec = tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            YouPremFloatingDock(
                selectedDestination = currentTopLevel ?: TopLevelDestination.DISCOVER,
                onDestinationSelected = ::navigateToTopLevel
            )
        }
    }
}
