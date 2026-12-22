package com.jeizi.youprem.data.model

data class SubtopicOption(
    val id: String,
    val label: String
)

data class InterestCategory(
    val id: String,
    val label: String,
    val creatorSearchQueries: List<String>,
    val subtopics: List<SubtopicOption> = emptyList()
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
                SubtopicOption("tech_software_ai", "Software & AI"),
                SubtopicOption("tech_programming", "Programming"),
                SubtopicOption("tech_cybersecurity", "Cybersecurity"),
                SubtopicOption("tech_reviews", "Tech Reviews")
            )
        ),
        InterestCategory(
            id = "gaming",
            label = "Gaming",
            creatorSearchQueries = listOf("gaming creators", "gaming reviews", "PC gaming channels"),
            subtopics = listOf(
                SubtopicOption("gaming_gameplay", "Gameplay"),
                SubtopicOption("gaming_reviews", "Game Reviews"),
                SubtopicOption("gaming_pc", "PC Gaming"),
                SubtopicOption("gaming_mobile", "Mobile Gaming"),
                SubtopicOption("gaming_esports", "Esports"),
                SubtopicOption("gaming_news", "Gaming News")
            )
        ),
        InterestCategory(
            id = "music",
            label = "Music",
            creatorSearchQueries = listOf("music live sessions", "indie music channel"),
            subtopics = listOf(
                SubtopicOption("music_live", "Live Sessions"),
                SubtopicOption("music_opm", "OPM"),
                SubtopicOption("music_acoustic", "Acoustic"),
                SubtopicOption("music_production", "Music Production")
            )
        ),
        InterestCategory(
            id = "anime",
            label = "Anime",
            creatorSearchQueries = listOf("anime reviews", "anime discussion channel"),
            subtopics = listOf(
                SubtopicOption("anime_reviews", "Reviews"),
                SubtopicOption("anime_edits", "Analysis"),
                SubtopicOption("anime_news", "Seasonal News")
            )
        ),
        InterestCategory(
            id = "education",
            label = "Education",
            creatorSearchQueries = listOf("educational videos", "explainer channel"),
            subtopics = listOf(
                SubtopicOption("edu_history", "History"),
                SubtopicOption("edu_design", "Design"),
                SubtopicOption("edu_tutorials", "Tutorials")
            )
        ),
        InterestCategory(
            id = "entertainment",
            label = "Entertainment",
            creatorSearchQueries = listOf("comedy entertainment channel", "pop culture commentary"),
            subtopics = listOf(
                SubtopicOption("ent_comedy", "Comedy"),
                SubtopicOption("ent_commentary", "Commentary"),
                SubtopicOption("ent_vlogs", "Vlogs")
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
            )
        ),
        InterestCategory(
            id = "movies",
            label = "Movies",
            creatorSearchQueries = listOf("movie reviews", "film essay channel"),
            subtopics = listOf(
                SubtopicOption("mov_reviews", "Reviews"),
                SubtopicOption("mov_essays", "Video Essays"),
                SubtopicOption("mov_trailers", "Trailers")
            )
        ),
        InterestCategory(
            id = "sports",
            label = "Sports",
            creatorSearchQueries = listOf("sports highlights", "sports analysis channel"),
            subtopics = listOf(
                SubtopicOption("sports_basketball", "Basketball"),
                SubtopicOption("sports_football", "Football"),
                SubtopicOption("sports_fitness", "Fitness")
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

data class ChannelDetails(
    val id: String,
    val url: String,
    val name: String,
    val avatarUrl: String?,
    val bannerUrl: String?,
    val subscriberCount: Long,
    val description: String?,
    val videos: List<VideoSummary>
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
