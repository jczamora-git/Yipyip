package com.jeizi.youprem.data.model

import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler

data class SubtopicOption(
    val id: String,
    val label: String
)

data class InterestCategory(
    val id: String,
    val label: String,
    val creatorSearchQueries: List<String>,
    val subtopics: List<SubtopicOption> = emptyList(),
    val suggestedTopics: List<String> = emptyList()
)

object InterestCatalog {
    val ALL_INTERESTS: List<InterestCategory> = listOf(
        InterestCategory(
            id = "technology",
            label = "Technology",
            creatorSearchQueries = listOf("technology reviews", "smartphone reviewers", "PC hardware creators"),
            subtopics = listOf(
                SubtopicOption("tech_smartphones", "Smartphones & Gadgets"),
                SubtopicOption("tech_pc_hardware", "PC Hardware"),
                SubtopicOption("tech_laptops", "Laptop Reviews"),
                SubtopicOption("tech_software_ai", "Software & AI"),
                SubtopicOption("tech_programming", "Programming"),
                SubtopicOption("tech_cybersecurity", "Cybersecurity"),
                SubtopicOption("tech_android_custom", "Android Customization"),
                SubtopicOption("tech_linux", "Linux & Open Source"),
                SubtopicOption("tech_consumer", "Consumer Electronics"),
                SubtopicOption("tech_news", "Tech News"),
                SubtopicOption("tech_cameras", "Camera Technology"),
                SubtopicOption("tech_reviews", "Tech Reviews")
            ),
            suggestedTopics = listOf(
                "Android", "Windows", "Linux", "NVIDIA GPUs", "Samsung Galaxy", "iPhone", "AI Tools"
            )
        ),
        InterestCategory(
            id = "gaming",
            label = "Gaming",
            creatorSearchQueries = listOf("gaming reviews", "gameplay walkthrough", "PC gaming channels"),
            subtopics = listOf(
                SubtopicOption("gaming_gameplay", "Gameplay"),
                SubtopicOption("gaming_reviews", "Game Reviews"),
                SubtopicOption("gaming_pc", "PC Gaming"),
                SubtopicOption("gaming_mobile", "Mobile Gaming"),
                SubtopicOption("gaming_console", "Console Gaming"),
                SubtopicOption("gaming_esports", "Esports"),
                SubtopicOption("gaming_news", "Gaming News"),
                SubtopicOption("gaming_guides", "Game Guides"),
                SubtopicOption("gaming_updates", "Game Updates"),
                SubtopicOption("gaming_fps", "Competitive FPS"),
                SubtopicOption("gaming_rpg", "RPG & Open World"),
                SubtopicOption("gaming_strategy", "Strategy Games"),
                SubtopicOption("gaming_dev", "Game Development")
            ),
            suggestedTopics = listOf(
                "Blood Strike", "Mobile Legends", "Genshin Impact", "Minecraft",
                "Valorant", "Roblox", "Wuthering Waves", "Honkai: Star Rail"
            )
        ),
        InterestCategory(
            id = "music",
            label = "Music",
            creatorSearchQueries = listOf("music live sessions", "indie music channel"),
            subtopics = listOf(
                SubtopicOption("music_pop", "Pop"),
                SubtopicOption("music_opm", "OPM"),
                SubtopicOption("music_hiphop", "Hip-Hop"),
                SubtopicOption("music_rnb", "R&B"),
                SubtopicOption("music_rock", "Rock"),
                SubtopicOption("music_kpop", "K-Pop"),
                SubtopicOption("music_jpop", "J-Pop"),
                SubtopicOption("music_indie", "Indie Music"),
                SubtopicOption("music_reviews", "Music Reviews"),
                SubtopicOption("music_live", "Live Performances"),
                SubtopicOption("music_acoustic", "Acoustic"),
                SubtopicOption("music_production", "Music Production")
            ),
            suggestedTopics = listOf(
                "FL Studio", "Ableton Live", "Lo-Fi Beats", "Guitar Covers", "Album Reviews"
            )
        ),
        InterestCategory(
            id = "anime",
            label = "Anime",
            creatorSearchQueries = listOf("anime reviews", "anime discussion channel"),
            subtopics = listOf(
                SubtopicOption("anime_reviews", "Anime Reviews"),
                SubtopicOption("anime_recaps", "Anime Recaps"),
                SubtopicOption("anime_edits", "Anime Analysis"),
                SubtopicOption("anime_news", "Seasonal Anime"),
                SubtopicOption("anime_manga", "Manga"),
                SubtopicOption("anime_manhwa", "Manhwa"),
                SubtopicOption("anime_ln", "Light Novels"),
                SubtopicOption("anime_updates", "Anime News"),
                SubtopicOption("anime_powerscaling", "Power Scaling"),
                SubtopicOption("anime_theories", "Anime Theories"),
                SubtopicOption("anime_recommendations", "Anime Recommendations")
            ),
            suggestedTopics = listOf(
                "One Piece", "Naruto", "Attack on Titan", "Solo Leveling", "Demon Slayer", "Jujutsu Kaisen"
            )
        ),
        InterestCategory(
            id = "education",
            label = "Education",
            creatorSearchQueries = listOf("educational videos", "explainer channel"),
            subtopics = listOf(
                SubtopicOption("edu_programming", "Programming Tutorials"),
                SubtopicOption("edu_science", "Science"),
                SubtopicOption("edu_math", "Mathematics"),
                SubtopicOption("edu_languages", "Language Learning"),
                SubtopicOption("edu_history", "History"),
                SubtopicOption("edu_design", "Design"),
                SubtopicOption("edu_study", "Study Tips"),
                SubtopicOption("edu_edtech", "Educational Technology"),
                SubtopicOption("edu_tutorials", "Academic Tutorials")
            ),
            suggestedTopics = listOf(
                "Kotlin", "Python", "UI/UX Design", "Japanese", "World History"
            )
        ),
        InterestCategory(
            id = "entertainment",
            label = "Entertainment",
            creatorSearchQueries = listOf("comedy entertainment channel", "pop culture commentary"),
            subtopics = listOf(
                SubtopicOption("ent_vlogs", "Vlogs"),
                SubtopicOption("ent_comedy", "Comedy"),
                SubtopicOption("ent_reactions", "Reactions"),
                SubtopicOption("ent_commentary", "Commentary"),
                SubtopicOption("ent_celebrity", "Celebrity News"),
                SubtopicOption("ent_lifestyle", "Lifestyle"),
                SubtopicOption("ent_podcasts", "Podcasts"),
                SubtopicOption("ent_challenges", "Challenges")
            ),
            suggestedTopics = listOf(
                "Daily Vlogs", "Stand-up Comedy", "Movie Reactions", "Pop Culture"
            )
        ),
        InterestCategory(
            id = "science",
            label = "Science",
            creatorSearchQueries = listOf("science explained", "physics engineering channel"),
            subtopics = listOf(
                SubtopicOption("sci_space", "Space"),
                SubtopicOption("sci_engineering", "Engineering"),
                SubtopicOption("sci_nature", "Nature")
            ),
            suggestedTopics = listOf(
                "Astrophysics", "SpaceX", "Robotics", "Quantum Physics"
            )
        ),
        InterestCategory(
            id = "podcasts",
            label = "Podcasts",
            creatorSearchQueries = listOf("video podcast", "interview podcast channel"),
            subtopics = listOf(
                SubtopicOption("pod_tech", "Tech Talk"),
                SubtopicOption("pod_culture", "Culture"),
                SubtopicOption("pod_interviews", "Interviews")
            ),
            suggestedTopics = listOf(
                "Tech Podcasts", "Long-form Interviews", "Startup Stories"
            )
        ),
        InterestCategory(
            id = "movies",
            label = "Movies",
            creatorSearchQueries = listOf("movie reviews", "film essay channel"),
            subtopics = listOf(
                SubtopicOption("mov_reviews", "Movie Reviews"),
                SubtopicOption("mov_recaps", "Movie Recaps"),
                SubtopicOption("mov_essays", "Film Analysis"),
                SubtopicOption("mov_trailers", "Trailers"),
                SubtopicOption("mov_recommendations", "Movie Recommendations"),
                SubtopicOption("mov_filmmaking", "Film Making")
            ),
            suggestedTopics = listOf(
                "Sci-Fi Films", "Horror Movies", "Cinematography", "Box Office"
            )
        ),
        InterestCategory(
            id = "sports",
            label = "Sports",
            creatorSearchQueries = listOf("sports highlights", "sports analysis channel"),
            subtopics = listOf(
                SubtopicOption("sports_basketball", "Basketball"),
                SubtopicOption("sports_football", "Football"),
                SubtopicOption("sports_volleyball", "Volleyball"),
                SubtopicOption("sports_badminton", "Badminton"),
                SubtopicOption("sports_esports", "Esports"),
                SubtopicOption("sports_news", "Sports News"),
                SubtopicOption("sports_highlights", "Match Highlights"),
                SubtopicOption("sports_analysis", "Athlete Analysis"),
                SubtopicOption("sports_fitness", "Fitness")
            ),
            suggestedTopics = listOf(
                "NBA", "PBA", "UEFA Champions League", "F1", "UFC"
            )
        )
    )

    fun byId(id: String): InterestCategory? = ALL_INTERESTS.firstOrNull { it.id == id }
}

data class CreatorSummary(
    val id: String,
    val url: String,
    val name: String,
    val avatarUrl: String?,
    val subscriberCount: Long,
    val description: String?
)

enum class ChannelSectionType(val label: String) {
    VIDEOS("Videos"),
    SHORTS("Shorts"),
    LIVE("Live"),
    PLAYLISTS("Playlists"),
    ABOUT("About")
}

data class ChannelSection(
    val key: String,
    val displayName: String,
    val type: ChannelSectionType,
    val contentFilter: String? = null,
    val linkHandler: ListLinkHandler? = null
)

data class PlaylistSummary(
    val id: String,
    val url: String,
    val name: String,
    val thumbnailUrl: String?,
    val uploaderName: String,
    val videoCount: Long
)

data class PlaylistDetails(
    val id: String,
    val url: String,
    val name: String,
    val thumbnailUrl: String?,
    val uploaderName: String,
    val uploaderUrl: String?,
    val uploaderAvatarUrl: String?,
    val description: String?,
    val streamCount: Long,
    val videos: List<VideoSummary>,
    val nextPage: Page? = null
)

data class ChannelTabPage(
    val section: ChannelSection,
    val videos: List<VideoSummary> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val nextPage: Page? = null
) {
    val hasMore: Boolean get() = nextPage != null
}

data class ChannelDetails(
    val id: String,
    val url: String,
    val name: String,
    val avatarUrl: String?,
    val bannerUrl: String?,
    val subscriberCount: Long,
    val description: String?,
    val videos: List<VideoSummary>,
    val sections: List<ChannelSection> = emptyList(),
    val donationLinks: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val nextVideosPage: Page? = null
)

data class FollowedCreator(
    val id: String,
    val url: String,
    val name: String,
    val avatarUrl: String?,
    val subscriberCount: Long,
    val description: String?,
    val followedAtMs: Long
) {
    fun toCreatorSummary(): CreatorSummary = CreatorSummary(
        id = id,
        url = url,
        name = name,
        avatarUrl = avatarUrl,
        subscriberCount = subscriberCount,
        description = description
    )
}
