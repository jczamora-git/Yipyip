package com.jeizi.youprem

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.jeizi.youprem.core.network.NetworkModule
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.local.InterestPreferencesStore
import com.jeizi.youprem.data.local.LocalPlaylistsStore
import com.jeizi.youprem.data.local.PlaybackPreferencesStore
import com.jeizi.youprem.data.local.SavedVideosStore
import com.jeizi.youprem.data.local.SearchHistoryStore
import com.jeizi.youprem.data.local.WatchHistoryStore
import com.jeizi.youprem.data.repository.ExtractorRepository
import com.jeizi.youprem.data.repository.NewPipeExtractorRepository
import com.jeizi.youprem.feature.updates.UpdatePreferencesStore
import com.jeizi.youprem.feature.updates.UpdateRepository

class YouPremApplication : Application(), SingletonImageLoader.Factory {

    val extractorRepository: ExtractorRepository by lazy {
        NewPipeExtractorRepository()
    }

    val savedVideosStore: SavedVideosStore by lazy {
        SavedVideosStore(this)
    }

    val localPlaylistsStore: LocalPlaylistsStore by lazy {
        LocalPlaylistsStore(this, savedVideosStore)
    }

    val searchHistoryStore: SearchHistoryStore by lazy {
        SearchHistoryStore(this)
    }

    val watchHistoryStore: WatchHistoryStore by lazy {
        WatchHistoryStore(this)
    }

    val interestPreferencesStore: InterestPreferencesStore by lazy {
        InterestPreferencesStore(this)
    }

    val followingStore: FollowingStore by lazy {
        FollowingStore(this)
    }

    val playbackPreferencesStore: PlaybackPreferencesStore by lazy {
        PlaybackPreferencesStore(this)
    }

    val updateRepository: UpdateRepository by lazy {
        UpdateRepository()
    }

    val updatePreferencesStore: UpdatePreferencesStore by lazy {
        UpdatePreferencesStore(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { NetworkModule.okHttpClient }
                    )
                )
            }
            .build()
    }
}
