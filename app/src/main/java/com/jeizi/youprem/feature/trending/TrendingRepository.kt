package com.jeizi.youprem.feature.trending

import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.data.repository.ExtractorRepository
import com.jeizi.youprem.data.repository.NewPipeExtractorRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.schabi.newpipe.extractor.Page

enum class TrendingCategory(
    val id: String,
    val kioskId: String,
    val chipLabel: String,
    val sectionTitle: String
) {
    MUSIC(
        id = "music",
        kioskId = NewPipeExtractorRepository.KIOSK_TRENDING_MUSIC,
        chipLabel = "Music",
        sectionTitle = "Trending Music"
    ),
    GAMING(
        id = "gaming",
        kioskId = NewPipeExtractorRepository.KIOSK_TRENDING_GAMING,
        chipLabel = "Gaming",
        sectionTitle = "Trending Gaming"
    ),
    MOVIES(
        id = "movies",
        kioskId = NewPipeExtractorRepository.KIOSK_TRENDING_MOVIES,
        chipLabel = "Movies",
        sectionTitle = "Trending Movies"
    ),
    PODCASTS(
        id = "podcasts",
        kioskId = NewPipeExtractorRepository.KIOSK_TRENDING_PODCASTS,
        chipLabel = "Podcasts",
        sectionTitle = "Trending Podcasts"
    )
}

data class TrendingCategoryCache(
    val category: TrendingCategory,
    val videos: List<VideoSummary>,
    val nextPage: Page?,
    val fetchedAtMs: Long,
    val countryCode: String? = null
)

data class TrendingCategoryFetchResult(
    val category: TrendingCategory,
    val videos: List<VideoSummary>,
    val nextPage: Page?,
    val countryCode: String? = null,
    val errorMessage: String? = null
)

/**
 * Shared in-memory cache and coordinator for category-specific YouTube trending kiosks.
 * Avoids the discontinued general `/feed/trending` endpoint and the live-heavy default kiosk.
 * Each category is fetched and cached independently with a 20-minute TTL and per-category
 * locking to prevent concurrent duplicate requests.
 */
class TrendingRepository(
    private val extractorRepository: ExtractorRepository,
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS
) {
    private val stateMutex = Mutex()
    private val categoryLocks = mutableMapOf<TrendingCategory, Mutex>()
    private val cache = mutableMapOf<TrendingCategory, TrendingCategoryCache>()

    fun supportedCategories(): List<TrendingCategory> {
        val availableIds = extractorRepository.getAvailableTrendingKioskIds()
        return TrendingCategory.entries.filter { it.kioskId in availableIds }
    }

    suspend fun getCachedCategory(category: TrendingCategory): TrendingCategoryCache? =
        stateMutex.withLock { cache[category] }

    suspend fun fetchCategory(
        category: TrendingCategory,
        forceRefresh: Boolean = false
    ): TrendingCategoryFetchResult {
        val lock = stateMutex.withLock {
            categoryLocks.getOrPut(category) { Mutex() }
        }
        return lock.withLock {
            val now = System.currentTimeMillis()
            val existing = stateMutex.withLock { cache[category] }
            if (!forceRefresh && existing != null && now - existing.fetchedAtMs < cacheTtlMs) {
                return@withLock TrendingCategoryFetchResult(
                    category = category,
                    videos = existing.videos,
                    nextPage = existing.nextPage,
                    countryCode = existing.countryCode
                )
            }

            try {
                when (val result = extractorRepository.getTrendingKioskPage(category.kioskId)) {
                    is ExtractorResult.Success -> {
                        val filtered = result.data.videos
                            .filter { !it.isLive && it.url.isNotBlank() && it.title.isNotBlank() }
                            .distinctBy(::canonicalVideoKey)
                        val entry = TrendingCategoryCache(
                            category = category,
                            videos = filtered,
                            nextPage = result.data.nextPage,
                            fetchedAtMs = now,
                            countryCode = result.data.countryCode
                        )
                        stateMutex.withLock { cache[category] = entry }
                        TrendingCategoryFetchResult(
                            category = category,
                            videos = filtered,
                            nextPage = result.data.nextPage,
                            countryCode = result.data.countryCode
                        )
                    }
                    is ExtractorResult.Failure -> {
                        TrendingCategoryFetchResult(
                            category = category,
                            videos = existing?.videos.orEmpty(),
                            nextPage = existing?.nextPage,
                            countryCode = existing?.countryCode,
                            errorMessage = result.error.message
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TrendingCategoryFetchResult(
                    category = category,
                    videos = existing?.videos.orEmpty(),
                    nextPage = existing?.nextPage,
                    countryCode = existing?.countryCode,
                    errorMessage = e.message
                )
            }
        }
    }

    suspend fun fetchMoreForCategory(
        category: TrendingCategory,
        page: Page
    ): TrendingCategoryFetchResult {
        val lock = stateMutex.withLock {
            categoryLocks.getOrPut(category) { Mutex() }
        }
        return lock.withLock {
            val existing = stateMutex.withLock { cache[category] }
            try {
                when (val result = extractorRepository.getMoreTrendingKioskItems(category.kioskId, page)) {
                    is ExtractorResult.Success -> {
                        val base = existing?.videos.orEmpty()
                        val seenKeys = base.mapTo(mutableSetOf(), ::canonicalVideoKey)
                        val appended = result.data.videos.filter { video ->
                            !video.isLive &&
                                video.url.isNotBlank() &&
                                video.title.isNotBlank() &&
                                seenKeys.add(canonicalVideoKey(video))
                        }
                        val merged = base + appended
                        val entry = TrendingCategoryCache(
                            category = category,
                            videos = merged,
                            nextPage = result.data.nextPage,
                            fetchedAtMs = existing?.fetchedAtMs ?: System.currentTimeMillis(),
                            countryCode = result.data.countryCode ?: existing?.countryCode
                        )
                        stateMutex.withLock { cache[category] = entry }
                        TrendingCategoryFetchResult(
                            category = category,
                            videos = merged,
                            nextPage = result.data.nextPage,
                            countryCode = entry.countryCode
                        )
                    }
                    is ExtractorResult.Failure -> {
                        TrendingCategoryFetchResult(
                            category = category,
                            videos = existing?.videos.orEmpty(),
                            nextPage = existing?.nextPage,
                            countryCode = existing?.countryCode,
                            errorMessage = result.error.message
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TrendingCategoryFetchResult(
                    category = category,
                    videos = existing?.videos.orEmpty(),
                    nextPage = existing?.nextPage,
                    countryCode = existing?.countryCode,
                    errorMessage = e.message
                )
            }
        }
    }

    suspend fun fetchAllCategories(
        forceRefresh: Boolean = false
    ): List<TrendingCategoryFetchResult> = coroutineScope {
        val categories = supportedCategories()
        categories.map { category ->
            async { fetchCategory(category, forceRefresh = forceRefresh) }
        }.awaitAll()
    }

    /**
     * Builds a diverse, deduplicated mixed Trending Now list by round-robin
     * sampling across supported trending categories and avoiding consecutive
     * items from the same creator where alternatives exist.
     */
    suspend fun fetchMixedTrending(
        maxItems: Int = 18,
        forceRefresh: Boolean = false
    ): Pair<List<VideoSummary>, String?> {
        val results = fetchAllCategories(forceRefresh = forceRefresh)
        val nonEmpty = results.filter { it.videos.isNotEmpty() }.map { it.videos }
        if (nonEmpty.isEmpty()) {
            val firstError = results.firstOrNull { it.errorMessage != null }?.errorMessage
            return emptyList<VideoSummary>() to firstError
        }
        return buildDiverseMix(nonEmpty, maxItems) to null
    }

    companion object {
        const val DEFAULT_CACHE_TTL_MS = 20 * 60 * 1000L

        fun canonicalVideoKey(video: VideoSummary): String {
            return video.id.ifBlank { video.url }.trim().lowercase()
        }

        fun buildDiverseMix(
            categoryLists: List<List<VideoSummary>>,
            maxItems: Int
        ): List<VideoSummary> {
            val mixed = mutableListOf<VideoSummary>()
            val seenIds = mutableSetOf<String>()
            val creatorCounts = mutableMapOf<String, Int>()
            val deferred = mutableListOf<VideoSummary>()

            var round = 0
            var progressed = true
            while (progressed && mixed.size < maxItems) {
                progressed = false
                for (list in categoryLists) {
                    val item = list.getOrNull(round) ?: continue
                    progressed = true
                    val key = canonicalVideoKey(item)
                    if (key.isBlank() || !seenIds.add(key)) continue
                    val creatorKey = item.channelUrl?.takeIf { it.isNotBlank() }
                        ?: item.channelName.trim().lowercase()
                    val count = creatorCounts.getOrDefault(creatorKey, 0)
                    if (creatorKey.isNotBlank() && count >= 1) {
                        deferred.add(item)
                    } else {
                        if (creatorKey.isNotBlank()) creatorCounts[creatorKey] = count + 1
                        mixed.add(item)
                        if (mixed.size >= maxItems) break
                    }
                }
                round++
            }

            // Fill remaining slots with deferred items if needed so shelf stays populated.
            for (item in deferred) {
                if (mixed.size >= maxItems) break
                mixed.add(item)
            }
            return mixed
        }
    }
}
