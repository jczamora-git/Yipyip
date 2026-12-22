package com.jeizi.youprem.data.repository

import com.jeizi.youprem.core.design.RichTextFormatter
import com.jeizi.youprem.data.extractor.NewPipeInitializer
import com.jeizi.youprem.data.model.AudioStreamFormat
import com.jeizi.youprem.data.model.ChannelDetails
import com.jeizi.youprem.data.model.CommentItem
import com.jeizi.youprem.data.model.CommentsPage
import com.jeizi.youprem.data.model.CreatorSummary
import com.jeizi.youprem.data.model.DescriptionContent
import com.jeizi.youprem.data.model.DescriptionContentType
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.SubtitleTrack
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
import org.schabi.newpipe.extractor.stream.Description
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

interface ExtractorRepository {
    suspend fun searchVideos(query: String): ExtractorResult<List<VideoSummary>>
    suspend fun searchChannels(query: String): ExtractorResult<List<CreatorSummary>>
    suspend fun getChannelDetails(channelUrl: String): ExtractorResult<ChannelDetails>
    suspend fun getTrendingVideos(): ExtractorResult<List<VideoSummary>>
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
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val trimmedQuery = query.trim()
                if (trimmedQuery.isEmpty()) {
                    return@withContext ExtractorResult.Success(emptyList())
                }

                val youtube = ServiceList.YouTube
                val searchExtractor = youtube.getSearchExtractor(
                    trimmedQuery,
                    listOf("videos"),
                    ""
                )
                searchExtractor.fetchPage()

                val items = searchExtractor.initialPage.items
                    .filterIsInstance<StreamInfoItem>()
                    .map(::mapStreamInfoItem)

                ExtractorResult.Success(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun searchChannels(query: String): ExtractorResult<List<CreatorSummary>> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val trimmedQuery = query.trim()
                if (trimmedQuery.isEmpty()) {
                    return@withContext ExtractorResult.Success(emptyList())
                }
                val searchExtractor = ServiceList.YouTube.getSearchExtractor(
                    trimmedQuery,
                    listOf("channels"),
                    ""
                )
                searchExtractor.fetchPage()
                val items = searchExtractor.initialPage.items
                    .filterIsInstance<ChannelInfoItem>()
                    .filter { !it.url.isNullOrBlank() }
                    .map { item ->
                        CreatorSummary(
                            id = item.url,
                            url = item.url,
                            name = item.name.orEmpty(),
                            avatarUrl = bestImageUrl(item.thumbnails),
                            subscriberCount = item.subscriberCount,
                            description = item.description?.takeIf { it.isNotBlank() }
                        )
                    }
                    .distinctBy { it.url }
                ExtractorResult.Success(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(ExtractorErrorMapper.map(e))
            }
        }

    override suspend fun getChannelDetails(channelUrl: String): ExtractorResult<ChannelDetails> =
        withContext(ioDispatcher) {
            try {
                NewPipeInitializer.ensureInitialized()
                val info = ChannelInfo.getInfo(ServiceList.YouTube, channelUrl)
                val videosTab = info.tabs.firstOrNull { tab ->
                    tab.contentFilters.any { it.equals("videos", ignoreCase = true) }
                } ?: info.tabs.firstOrNull()

                val videos = if (videosTab != null) {
                    runCatching {
                        val tabInfo = ChannelTabInfo.getInfo(ServiceList.YouTube, videosTab)
                        tabInfo.relatedItems
                            .orEmpty()
                            .filterIsInstance<StreamInfoItem>()
                            .filter { !it.url.isNullOrBlank() }
                            .map(::mapStreamInfoItem)
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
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
                        videos = videos
                    )
                )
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
                val kioskList = ServiceList.YouTube.kioskList
                val extractor = kioskList.defaultKioskExtractor
                extractor.fetchPage()
                val info = KioskInfo.getInfo(extractor)
                val items = info.relatedItems
                    .orEmpty()
                    .filterIsInstance<StreamInfoItem>()
                    .filter { !it.url.isNullOrBlank() }
                    .map(::mapStreamInfoItem)
                ExtractorResult.Success(items)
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

    private fun mapStreamInfoItem(item: StreamInfoItem): VideoSummary {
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
            isLive = item.streamType == StreamType.LIVE_STREAM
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
