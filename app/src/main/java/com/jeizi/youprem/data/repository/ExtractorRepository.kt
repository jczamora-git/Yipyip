package com.jeizi.youprem.data.repository

import com.jeizi.youprem.core.design.RichTextFormatter
import com.jeizi.youprem.data.extractor.NewPipeInitializer
import com.jeizi.youprem.data.model.AudioStreamFormat
import com.jeizi.youprem.data.model.ChannelDetails
import com.jeizi.youprem.data.model.ChannelSection
import com.jeizi.youprem.data.model.ChannelSectionType
import com.jeizi.youprem.data.model.ChannelTabPage
import com.jeizi.youprem.data.model.CommentItem
import com.jeizi.youprem.data.model.CommentsPage
import com.jeizi.youprem.data.model.CreatorSummary
import com.jeizi.youprem.data.model.DescriptionContent
import com.jeizi.youprem.data.model.DescriptionContentType
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.PlaylistDetails
import com.jeizi.youprem.data.model.PlaylistSummary
import com.jeizi.youprem.data.model.SubtitleTrack
import com.jeizi.youprem.data.model.TrendingKioskPage
import com.jeizi.youprem.data.model.VideoDetails
import com.jeizi.youprem.data.model.VideoStreamFormat
import com.jeizi.youprem.data.model.VideoSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.comments.CommentsInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.stream.Description
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

interface ExtractorRepository {
    suspend fun searchVideos(query: String): ExtractorResult<List<VideoSummary>>
    suspend fun getSearchSuggestions(query: String): ExtractorResult<List<String>>
    suspend fun searchVideosPage(query: String): ExtractorResult<Pair<List<VideoSummary>, Page?>>
    suspend fun getMoreSearchVideos(query: String, page: Page): ExtractorResult<Pair<List<VideoSummary>, Page?>>
    suspend fun searchChannels(query: String): ExtractorResult<List<CreatorSummary>>
    suspend fun searchChannelsPage(query: String): ExtractorResult<Pair<List<CreatorSummary>, Page?>>
    suspend fun getMoreSearchChannels(query: String, page: Page): ExtractorResult<Pair<List<CreatorSummary>, Page?>>
    suspend fun getChannelDetails(channelUrl: String): ExtractorResult<ChannelDetails>
    suspend fun getChannelTabContent(section: ChannelSection): ExtractorResult<ChannelTabPage>
    suspend fun getMoreChannelTabItems(section: ChannelSection, page: Page): ExtractorResult<ChannelTabPage>
    suspend fun getPlaylistDetails(playlistUrl: String): ExtractorResult<PlaylistDetails>
    suspend fun getMorePlaylistVideos(playlistUrl: String, page: Page): ExtractorResult<Pair<List<VideoSummary>, Page?>>
    suspend fun getTrendingVideos(): ExtractorResult<List<VideoSummary>>
    fun getAvailableTrendingKioskIds(): Set<String>
    suspend fun getTrendingKioskPage(kioskId: String): ExtractorResult<TrendingKioskPage>
    suspend fun getMoreTrendingKioskItems(kioskId: String, page: Page): ExtractorResult<TrendingKioskPage>
    suspend fun getExploreVideos(query: String): ExtractorResult<List<VideoSummary>>
    suspend fun getVideoDetails(videoUrl: String): ExtractorResult<VideoDetails>
    suspend fun getComments(videoUrl: String): ExtractorResult<CommentsPage>
    suspend fun getMoreComments(videoUrl: String, page: Page): ExtractorResult<CommentsPage>
    suspend fun getCommentReplies(videoUrl: String, repliesPage: Page): ExtractorResult<CommentsPage>
}

class NewPipeExtractorRepository(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ExtractorRepository {

    override suspend fun searchVideos(query: String): ExtractorResult<List<VideoSummary>> =
        when (val result = searchVideosPage(query)) {
            is ExtractorResult.Success -> ExtractorResult.Success(result.data.first)
            is ExtractorResult.Failure -> result
        }

    override suspend fun getSearchSuggestions(query: String): ExtractorResult<List<String>> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val trimmedQuery = query.trim()
                if (trimmedQuery.isEmpty()) {
                    return@withContext ExtractorResult.Success(emptyList())
                }
                val suggestions = ServiceList.YouTube.suggestionExtractor
                    .suggestionList(trimmedQuery)
                    .orEmpty()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .take(8)
                ExtractorResult.Success(suggestions)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun searchVideosPage(query: String): ExtractorResult<Pair<List<VideoSummary>, Page?>> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val trimmedQuery = query.trim()
                if (trimmedQuery.isEmpty()) {
                    return@withContext ExtractorResult.Success(emptyList<VideoSummary>() to null)
                }

                val youtube = ServiceList.YouTube
                val searchExtractor = youtube.getSearchExtractor(
                    trimmedQuery,
                    listOf("videos"),
                    ""
                )
                searchExtractor.fetchPage()

                val initialPage = searchExtractor.initialPage
                val items = initialPage.items
                    .filterIsInstance<StreamInfoItem>()
                    .filter { !it.url.isNullOrBlank() }
                    .map(::mapStreamInfoItem)

                ExtractorResult.Success(items to initialPage.nextPage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getMoreSearchVideos(
        query: String,
        page: Page
    ): ExtractorResult<Pair<List<VideoSummary>, Page?>> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val trimmedQuery = query.trim()
                if (trimmedQuery.isEmpty()) {
                    return@withContext ExtractorResult.Success(emptyList<VideoSummary>() to null)
                }

                val searchExtractor = ServiceList.YouTube.getSearchExtractor(
                    trimmedQuery,
                    listOf("videos"),
                    ""
                )
                val more = searchExtractor.getPage(page)
                val items = more.items
                    .filterIsInstance<StreamInfoItem>()
                    .filter { !it.url.isNullOrBlank() }
                    .map(::mapStreamInfoItem)

                ExtractorResult.Success(items to more.nextPage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun searchChannels(query: String): ExtractorResult<List<CreatorSummary>> =
        when (val result = searchChannelsPage(query)) {
            is ExtractorResult.Success -> ExtractorResult.Success(result.data.first)
            is ExtractorResult.Failure -> result
        }

    override suspend fun searchChannelsPage(query: String): ExtractorResult<Pair<List<CreatorSummary>, Page?>> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val trimmedQuery = query.trim()
                if (trimmedQuery.isEmpty()) {
                    return@withContext ExtractorResult.Success(emptyList<CreatorSummary>() to null)
                }
                val searchExtractor = ServiceList.YouTube.getSearchExtractor(
                    trimmedQuery,
                    listOf("channels"),
                    ""
                )
                searchExtractor.fetchPage()
                val initialPage = searchExtractor.initialPage
                val items = initialPage.items
                    .filterIsInstance<ChannelInfoItem>()
                    .filter { !it.url.isNullOrBlank() }
                    .map(::mapChannelInfoItem)
                    .distinctBy { it.url }
                ExtractorResult.Success(items to initialPage.nextPage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getMoreSearchChannels(
        query: String,
        page: Page
    ): ExtractorResult<Pair<List<CreatorSummary>, Page?>> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val trimmedQuery = query.trim()
                if (trimmedQuery.isEmpty()) {
                    return@withContext ExtractorResult.Success(emptyList<CreatorSummary>() to null)
                }
                val searchExtractor = ServiceList.YouTube.getSearchExtractor(
                    trimmedQuery,
                    listOf("channels"),
                    ""
                )
                val more = searchExtractor.getPage(page)
                val items = more.items
                    .filterIsInstance<ChannelInfoItem>()
                    .filter { !it.url.isNullOrBlank() }
                    .map(::mapChannelInfoItem)
                    .distinctBy { it.url }
                ExtractorResult.Success(items to more.nextPage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    private fun mapChannelInfoItem(item: ChannelInfoItem): CreatorSummary = CreatorSummary(
        id = item.url,
        url = item.url,
        name = item.name.orEmpty(),
        avatarUrl = bestImageUrl(item.thumbnails),
        subscriberCount = item.subscriberCount,
        description = item.description?.takeIf { it.isNotBlank() }
    )

    override suspend fun getChannelDetails(channelUrl: String): ExtractorResult<ChannelDetails> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val info = ChannelInfo.getInfo(ServiceList.YouTube, channelUrl)
                val mappedSections = buildList<ChannelSection> {
                    info.tabs.orEmpty().forEach { tabHandler ->
                        val filter = tabHandler.contentFilters?.firstOrNull()?.lowercase().orEmpty()
                        val type = when (filter) {
                            "videos" -> ChannelSectionType.VIDEOS
                            "shorts" -> ChannelSectionType.SHORTS
                            "livestreams", "live" -> ChannelSectionType.LIVE
                            "playlists" -> ChannelSectionType.PLAYLISTS
                            else -> null
                        }
                        if (type != null && none { it.type == type }) {
                            add(
                                ChannelSection(
                                    key = type.name.lowercase(),
                                    displayName = type.label,
                                    type = type,
                                    contentFilter = filter,
                                    linkHandler = tabHandler
                                )
                            )
                        }
                    }
                    add(
                        ChannelSection(
                            key = ChannelSectionType.ABOUT.name.lowercase(),
                            displayName = ChannelSectionType.ABOUT.label,
                            type = ChannelSectionType.ABOUT
                        )
                    )
                }

                val videosTab = mappedSections.firstOrNull { it.type == ChannelSectionType.VIDEOS }?.linkHandler
                    ?: info.tabs.firstOrNull()

                var initialVideos: List<VideoSummary> = emptyList()
                var nextVideosPage: Page? = null
                if (videosTab != null) {
                    runCatching {
                        val tabInfo = ChannelTabInfo.getInfo(ServiceList.YouTube, videosTab)
                        initialVideos = tabInfo.relatedItems
                            .orEmpty()
                            .filterIsInstance<StreamInfoItem>()
                            .filter { !it.url.isNullOrBlank() }
                            .map(::mapStreamInfoItem)
                        nextVideosPage = tabInfo.nextPage
                    }
                }

                ExtractorResult.Success(
                    ChannelDetails(
                        id = info.id.orEmpty().ifBlank { info.url.orEmpty() },
                        url = info.url.orEmpty().ifBlank { channelUrl },
                        name = info.name.orEmpty(),
                        avatarUrl = bestImageUrl(info.avatars),
                        bannerUrl = bestImageUrl(info.banners),
                        subscriberCount = info.subscriberCount,
                        description = info.description?.takeIf { it.isNotBlank() },
                        videos = initialVideos,
                        sections = mappedSections,
                        donationLinks = info.donationLinks?.filter { it.isNotBlank() }.orEmpty(),
                        tags = info.tags?.filter { it.isNotBlank() }.orEmpty(),
                        nextVideosPage = nextVideosPage
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getChannelTabContent(section: ChannelSection): ExtractorResult<ChannelTabPage> =
        withContext(ioDispatcher) {
            try {
                val handler = section.linkHandler
                    ?: return@withContext ExtractorResult.Success(ChannelTabPage(section))
                NewPipeInitializer.ensureInitialized()
                val tabInfo = ChannelTabInfo.getInfo(ServiceList.YouTube, handler)
                val items = tabInfo.relatedItems.orEmpty()
                ExtractorResult.Success(
                    ChannelTabPage(
                        section = section,
                        videos = items.filterIsInstance<StreamInfoItem>()
                            .filter { !it.url.isNullOrBlank() }
                            .map(::mapStreamInfoItem),
                        playlists = items.filterIsInstance<PlaylistInfoItem>()
                            .filter { !it.url.isNullOrBlank() }
                            .map(::mapPlaylistInfoItem),
                        nextPage = tabInfo.nextPage
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getMoreChannelTabItems(
        section: ChannelSection,
        page: Page
    ): ExtractorResult<ChannelTabPage> =
        withContext(ioDispatcher) {
            try {
                val handler = section.linkHandler
                    ?: return@withContext ExtractorResult.Success(ChannelTabPage(section))
                NewPipeInitializer.ensureInitialized()
                val more = ChannelTabInfo.getMoreItems(ServiceList.YouTube, handler, page)
                val items = more.items.orEmpty()
                ExtractorResult.Success(
                    ChannelTabPage(
                        section = section,
                        videos = items.filterIsInstance<StreamInfoItem>()
                            .filter { !it.url.isNullOrBlank() }
                            .map(::mapStreamInfoItem),
                        playlists = items.filterIsInstance<PlaylistInfoItem>()
                            .filter { !it.url.isNullOrBlank() }
                            .map(::mapPlaylistInfoItem),
                        nextPage = more.nextPage
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getPlaylistDetails(playlistUrl: String): ExtractorResult<PlaylistDetails> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val info = PlaylistInfo.getInfo(ServiceList.YouTube, playlistUrl)
                val videos = info.relatedItems
                    .orEmpty()
                    .filterIsInstance<StreamInfoItem>()
                    .filter { !it.url.isNullOrBlank() }
                    .map(::mapStreamInfoItem)
                val description = info.description?.let { desc ->
                    RichTextFormatter.toPlainFormattedText(mapDescription(desc)).takeIf { it.isNotBlank() }
                }
                ExtractorResult.Success(
                    PlaylistDetails(
                        id = info.id.orEmpty().ifBlank { info.url.orEmpty() },
                        url = info.url.orEmpty().ifBlank { playlistUrl },
                        name = info.name.orEmpty(),
                        thumbnailUrl = bestImageUrl(info.thumbnails),
                        uploaderName = info.uploaderName.orEmpty(),
                        uploaderUrl = info.uploaderUrl?.takeIf { it.isNotBlank() },
                        uploaderAvatarUrl = bestImageUrl(info.uploaderAvatars),
                        description = description,
                        streamCount = info.streamCount,
                        videos = videos,
                        nextPage = info.nextPage
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getMorePlaylistVideos(
        playlistUrl: String,
        page: Page
    ): ExtractorResult<Pair<List<VideoSummary>, Page?>> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val more = PlaylistInfo.getMoreItems(ServiceList.YouTube, playlistUrl, page)
                val videos = more.items
                    .orEmpty()
                    .filterIsInstance<StreamInfoItem>()
                    .filter { !it.url.isNullOrBlank() }
                    .map(::mapStreamInfoItem)
                ExtractorResult.Success(videos to more.nextPage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getTrendingVideos(): ExtractorResult<List<VideoSummary>> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val available = getAvailableTrendingKioskIds()
                val orderedIds = CATEGORY_TRENDING_KIOSK_IDS.filter { it in available }
                val collected = mutableListOf<List<VideoSummary>>()
                var lastFailure: ExtractorResult.Failure? = null

                for (kioskId in orderedIds) {
                    when (val res = getTrendingKioskPage(kioskId)) {
                        is ExtractorResult.Success -> {
                            if (res.data.videos.isNotEmpty()) {
                                collected.add(res.data.videos)
                            }
                        }
                        is ExtractorResult.Failure -> {
                            lastFailure = res
                        }
                    }
                }

                if (collected.isEmpty()) {
                    return@withContext lastFailure ?: ExtractorResult.Success(emptyList())
                }

                // Round-robin interleave for category diversity without duplicate IDs.
                val mixed = mutableListOf<VideoSummary>()
                val seenIds = mutableSetOf<String>()
                var idx = 0
                var progressed = true
                while (progressed) {
                    progressed = false
                    for (list in collected) {
                        val item = list.getOrNull(idx) ?: continue
                        progressed = true
                        val key = item.id.ifBlank { item.url }
                        if (seenIds.add(key)) {
                            mixed.add(item)
                        }
                    }
                    idx++
                }
                ExtractorResult.Success(mixed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override fun getAvailableTrendingKioskIds(): Set<String> {
        return runCatching {
            NewPipeInitializer.ensureInitialized()
            ServiceList.YouTube.kioskList.availableKiosks.toSet()
        }.getOrDefault(emptySet())
    }

    override suspend fun getTrendingKioskPage(kioskId: String): ExtractorResult<TrendingKioskPage> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val kioskList = ServiceList.YouTube.kioskList
                if (kioskId !in kioskList.availableKiosks) {
                    return@withContext ExtractorResult.Success(
                        TrendingKioskPage(kioskId = kioskId, videos = emptyList(), nextPage = null)
                    )
                }
                val country = NewPipeInitializer.preferredTrendingCountry()
                kioskList.forceContentCountry(country)
                val extractor = kioskList.getExtractorById(kioskId, null)
                extractor.fetchPage()
                val info = KioskInfo.getInfo(extractor)
                val items = info.relatedItems
                    .orEmpty()
                    .filterIsInstance<StreamInfoItem>()
                    .filter(::isWatchableNonLiveVideo)
                    .map(::mapStreamInfoItem)
                    .distinctBy { it.id.ifBlank { it.url } }
                ExtractorResult.Success(
                    TrendingKioskPage(
                        kioskId = kioskId,
                        videos = items,
                        nextPage = info.nextPage,
                        countryCode = country.countryCode
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getMoreTrendingKioskItems(
        kioskId: String,
        page: Page
    ): ExtractorResult<TrendingKioskPage> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val kioskList = ServiceList.YouTube.kioskList
                if (kioskId !in kioskList.availableKiosks) {
                    return@withContext ExtractorResult.Success(
                        TrendingKioskPage(kioskId = kioskId, videos = emptyList(), nextPage = null)
                    )
                }
                val country = NewPipeInitializer.preferredTrendingCountry()
                kioskList.forceContentCountry(country)
                val extractor = kioskList.getExtractorById(kioskId, page)
                val more = extractor.getPage(page)
                val items = more.items
                    .orEmpty()
                    .filterIsInstance<StreamInfoItem>()
                    .filter(::isWatchableNonLiveVideo)
                    .map(::mapStreamInfoItem)
                    .distinctBy { it.id.ifBlank { it.url } }
                ExtractorResult.Success(
                    TrendingKioskPage(
                        kioskId = kioskId,
                        videos = items,
                        nextPage = more.nextPage,
                        countryCode = country.countryCode
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getExploreVideos(query: String): ExtractorResult<List<VideoSummary>> =
        searchVideos(query)

    override suspend fun getVideoDetails(videoUrl: String): ExtractorResult<VideoDetails> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)

                val muxed = info.videoStreams
                    .filter { !it.content.isNullOrBlank() && it.isUrl }
                    .map { stream ->
                        val fmt = stream.format
                        VideoStreamFormat(
                            url = stream.content,
                            formatName = fmt?.name ?: "Unknown",
                            mimeType = fmt?.mimeType ?: "video/mp4",
                            resolution = stream.resolution.orEmpty().ifBlank { "${stream.height}p" },
                            isVideoOnly = false,
                            width = stream.width,
                            height = stream.height,
                            fps = stream.fps
                        )
                    }

                val videoOnly = info.videoOnlyStreams
                    .filter { !it.content.isNullOrBlank() && it.isUrl }
                    .map { stream ->
                        val fmt = stream.format
                        VideoStreamFormat(
                            url = stream.content,
                            formatName = fmt?.name ?: "Unknown",
                            mimeType = fmt?.mimeType ?: "video/mp4",
                            resolution = stream.resolution.orEmpty().ifBlank { "${stream.height}p" },
                            isVideoOnly = true,
                            width = stream.width,
                            height = stream.height,
                            fps = stream.fps
                        )
                    }

                val audio = info.audioStreams
                    .filter { !it.content.isNullOrBlank() && it.isUrl }
                    .map { stream ->
                        val fmt = stream.format
                        AudioStreamFormat(
                            url = stream.content,
                            formatName = fmt?.name ?: "Unknown",
                            mimeType = fmt?.mimeType ?: "audio/mp4",
                            averageBitrateKbps = stream.averageBitrate,
                            audioTrackType = stream.audioTrackType,
                            audioLocale = stream.audioLocale,
                            audioTrackName = stream.audioTrackName,
                            audioTrackId = stream.audioTrackId
                        )
                    }

                val isLive = info.streamType == StreamType.LIVE_STREAM ||
                    info.streamType == StreamType.AUDIO_LIVE_STREAM

                val rawDesc = info.description
                val descriptionContent = mapDescription(rawDesc)
                val descriptionText = RichTextFormatter.toPlainFormattedText(descriptionContent)

                val uploadText = info.textualUploadDate
                    ?: info.uploadDate?.offsetDateTime()?.toLocalDate()?.toString()

                val subtitles = info.subtitles
                    .orEmpty()
                    .filter { !it.content.isNullOrBlank() && it.isUrl }
                    .map { sub ->
                        val langTag = sub.languageTag.orEmpty()
                        val display = sub.displayLanguageName?.takeIf { it.isNotBlank() }
                            ?: langTag.ifBlank { "Unknown" }
                        SubtitleTrack(
                            url = sub.content,
                            languageTag = langTag,
                            displayName = display,
                            mimeType = sub.format?.mimeType ?: "text/vtt",
                            isAutoGenerated = sub.isAutoGenerated
                        )
                    }

                val relatedVideos = info.relatedItems
                    .orEmpty()
                    .filterIsInstance<StreamInfoItem>()
                    .filter { !it.url.isNullOrBlank() }
                    .map(::mapStreamInfoItem)

                val details = VideoDetails(
                    id = info.id.orEmpty().ifBlank { extractVideoId(videoUrl) },
                    url = info.url.orEmpty().ifBlank { videoUrl },
                    title = info.name.orEmpty(),
                    channelName = info.uploaderName.orEmpty(),
                    channelUrl = info.uploaderUrl,
                    channelAvatarUrl = bestImageUrl(info.uploaderAvatars),
                    thumbnailUrl = bestImageUrl(info.thumbnails),
                    description = descriptionText,
                    durationSeconds = info.duration.coerceAtLeast(0L),
                    viewCount = info.viewCount,
                    uploadDateText = uploadText,
                    isLive = isLive,
                    dashManifestUrl = info.dashMpdUrl?.takeIf { it.isNotBlank() },
                    hlsManifestUrl = info.hlsUrl?.takeIf { it.isNotBlank() },
                    muxedStreams = muxed,
                    videoOnlyStreams = videoOnly,
                    audioStreams = audio,
                    subtitles = subtitles,
                    relatedVideos = relatedVideos,
                    descriptionContent = descriptionContent,
                    category = info.category?.takeIf { it.isNotBlank() },
                    license = info.licence?.takeIf { it.isNotBlank() }
                )

                ExtractorResult.Success(details)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getComments(videoUrl: String): ExtractorResult<CommentsPage> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val commentsInfo = CommentsInfo.getInfo(ServiceList.YouTube, videoUrl)
                val mapped = commentsInfo.relatedItems
                    .orEmpty()
                    .map(::mapCommentItem)
                ExtractorResult.Success(
                    CommentsPage(
                        comments = mapped,
                        totalCount = commentsInfo.commentsCount,
                        isDisabled = commentsInfo.isCommentsDisabled,
                        nextPage = commentsInfo.nextPage
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getMoreComments(videoUrl: String, page: Page): ExtractorResult<CommentsPage> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val more = CommentsInfo.getMoreItems(ServiceList.YouTube, videoUrl, page)
                ExtractorResult.Success(
                    CommentsPage(
                        comments = more.items.orEmpty().map(::mapCommentItem),
                        totalCount = -1,
                        isDisabled = false,
                        nextPage = more.nextPage
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getCommentReplies(videoUrl: String, repliesPage: Page): ExtractorResult<CommentsPage> =
        getMoreComments(videoUrl, repliesPage)

    private fun mapDescription(description: Description?): DescriptionContent {
        if (description == null || description.content.isBlank()) {
            return DescriptionContent.EMPTY
        }
        val mappedType = when (description.type) {
            Description.Type.HTML -> DescriptionContentType.HTML
            Description.Type.MARKDOWN -> DescriptionContentType.MARKDOWN
            Description.Type.PLAIN_TEXT -> DescriptionContentType.PLAIN_TEXT
        }
        return DescriptionContent(description.content, mappedType)
    }

    private fun mapCommentItem(item: CommentsInfoItem): CommentItem {
        val commentId = item.commentId?.takeIf { it.isNotBlank() }
            ?: "${item.uploaderName.orEmpty()}_${item.textualUploadDate.orEmpty()}_${item.commentText?.content.hashCode()}"
        return CommentItem(
            id = commentId,
            authorName = item.uploaderName?.takeIf { it.isNotBlank() } ?: "Unknown",
            authorAvatarUrl = bestImageUrl(item.uploaderAvatars),
            content = mapDescription(item.commentText),
            publishedText = item.textualUploadDate?.takeIf { it.isNotBlank() },
            likeCount = item.likeCount,
            likeCountText = item.textualLikeCount?.takeIf { it.isNotBlank() },
            isHeartedByCreator = item.isHeartedByUploader,
            isPinned = item.isPinned,
            replyCount = item.replyCount.coerceAtLeast(0),
            repliesPage = item.replies
        )
    }

    private fun mapPlaylistInfoItem(item: PlaylistInfoItem): PlaylistSummary {
        return PlaylistSummary(
            id = item.url,
            url = item.url,
            name = item.name.orEmpty(),
            thumbnailUrl = bestImageUrl(item.thumbnails),
            uploaderName = item.uploaderName.orEmpty(),
            videoCount = item.streamCount
        )
    }

    private fun isWatchableNonLiveVideo(item: StreamInfoItem): Boolean {
        if (item.url.isNullOrBlank()) return false
        if (item.streamType != StreamType.VIDEO_STREAM) return false
        // Scheduled/upcoming streams often report non-positive duration.
        if (item.duration <= 0L) return false
        return true
    }

    private fun mapStreamInfoItem(item: StreamInfoItem): VideoSummary {
        val uploadTimestampMs = runCatching {
            item.uploadDate?.offsetDateTime()?.toInstant()?.toEpochMilli()
        }.getOrNull()
        return VideoSummary(
            id = extractVideoId(item.url),
            url = item.url,
            title = item.name.orEmpty(),
            channelName = item.uploaderName.orEmpty(),
            channelUrl = item.uploaderUrl,
            thumbnailUrl = bestImageUrl(item.thumbnails),
            durationSeconds = item.duration.coerceAtLeast(0L),
            viewCount = item.viewCount,
            uploadedText = item.textualUploadDate,
            isLive = item.streamType == StreamType.LIVE_STREAM ||
                item.streamType == StreamType.AUDIO_LIVE_STREAM ||
                item.streamType == StreamType.POST_LIVE_STREAM ||
                item.streamType == StreamType.POST_LIVE_AUDIO_STREAM,
            uploadTimestampMs = uploadTimestampMs
        )
    }

    companion object {
        const val KIOSK_TRENDING_MUSIC = "trending_music"
        const val KIOSK_TRENDING_GAMING = "trending_gaming"
        const val KIOSK_TRENDING_MOVIES = "trending_movies_and_shows"
        const val KIOSK_TRENDING_PODCASTS = "trending_podcasts_episodes"

        val CATEGORY_TRENDING_KIOSK_IDS = listOf(
            KIOSK_TRENDING_MUSIC,
            KIOSK_TRENDING_GAMING,
            KIOSK_TRENDING_MOVIES,
            KIOSK_TRENDING_PODCASTS
        )
    }

    private fun bestImageUrl(images: List<Image>?): String? {
        if (images.isNullOrEmpty()) return null
        return images.maxByOrNull { image ->
            val h = if (image.height > 0) image.height else 0
            val w = if (image.width > 0) image.width else 0
            w * h
        }?.url
    }

    private fun extractVideoId(url: String): String {
        val vParam = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.getOrNull(1)
        if (!vParam.isNullOrBlank()) return vParam
        val shortMatch = Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.getOrNull(1)
        return shortMatch ?: url
    }
}
