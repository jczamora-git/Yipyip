package com.jeizi.youprem.feature.youprem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary

private data class ExploreTopic(
    val id: String,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val steps: List<Pair<String, String>>
)

private val EXPLORE_TOPICS = listOf(
    ExploreTopic(
        id = "getting_started",
        icon = Icons.Outlined.Explore,
        title = "Getting Started",
        subtitle = "Navigate Discover and video shelves",
        steps = listOf(
            "Main navigation" to "Use the floating dock at the bottom: Discover, Search, Library, and Yipyip.",
            "Discover" to "Browse the featured hero carousel, interest filter chips, and personalized video shelves.",
            "Trending Now" to "Tap the Trending Now heading or chevron to browse category-specific trending videos.",
            "Pull to refresh" to "Swipe down on Discover or Trending to fetch fresh videos."
        )
    ),
    ExploreTopic(
        id = "searching",
        icon = Icons.Outlined.Search,
        title = "Searching",
        subtitle = "Find videos and creators quickly",
        steps = listOf(
            "Step 1" to "Open Search from the bottom dock and type a video title, topic, or creator name.",
            "Step 2" to "Tap any video result to open it in the Watch Page.",
            "Step 3" to "Open creator profiles directly from channel results or a video's creator row.",
            "Recent activity" to "Recent searches and recently watched videos appear when Search is empty."
        )
    ),
    ExploreTopic(
        id = "saving",
        icon = Icons.Outlined.BookmarkBorder,
        title = "Saving Videos",
        subtitle = "Keep videos in Watch Later or playlists",
        steps = listOf(
            "Step 1" to "Open any video on the Watch Page.",
            "Step 2" to "Tap Save.",
            "Step 3" to "Select Watch Later or any custom playlist (videos can belong to multiple playlists).",
            "Step 4" to "Confirm your selection, then find saved videos inside Library."
        )
    ),
    ExploreTopic(
        id = "playlists",
        icon = Icons.Outlined.PlaylistPlay,
        title = "Managing Playlists",
        subtitle = "Create, rename, and organize collections",
        steps = listOf(
            "Create" to "Open Library → Your Playlists to create a new local playlist.",
            "Rename / Delete" to "Open a custom playlist to rename it or remove it without affecting other lists.",
            "Add / Remove" to "Use the Save action on a video to add or remove it from any playlist."
        )
    ),
    ExploreTopic(
        id = "creators",
        icon = Icons.Outlined.Group,
        title = "Your Creators",
        subtitle = "Follow channels locally without an account",
        steps = listOf(
            "Open profiles" to "Tap any creator avatar or name on the Watch Page, Search, or Following.",
            "Follow / Unfollow" to "Tap Follow inside a creator profile to track their uploads locally.",
            "Latest uploads" to "Browse chronological monthly video shelves on their profile or visit Library → Your Creators."
        )
    ),
    ExploreTopic(
        id = "library",
        icon = Icons.Outlined.LibraryMusic,
        title = "Your Library",
        subtitle = "Everything you saved or watched",
        steps = listOf(
            "Your Creators" to "Horizontal shelf of followed creators with new-upload indicators.",
            "Your Playlists" to "Includes Watch Later and any custom playlists you created.",
            "Recently Saved" to "Quick horizontal access to your newest saved videos.",
            "Watch History" to "Local playback history so you can resume where you left off."
        )
    ),
    ExploreTopic(
        id = "preferences",
        icon = Icons.Outlined.Tune,
        title = "Editing Preferences",
        subtitle = "Update interests, topics, and creators",
        steps = listOf(
            "Step 1" to "Open the Yipyip Hub (fourth icon in the bottom dock).",
            "Step 2" to "Tap \"Personalize your Yipyip\".",
            "Step 3" to "Refine your interests (Step 1), optional subtopics & custom topics (Step 2), and creators (Step 3).",
            "Step 4" to "Tap Save Changes to refresh your personalized Discover feed."
        )
    ),
    ExploreTopic(
        id = "mini_player",
        icon = Icons.Outlined.PictureInPictureAlt,
        title = "Mini Cinema Strip",
        subtitle = "Keep watching while browsing Yipyip",
        steps = listOf(
            "Minimize" to "Press Back from the Watch Page to continue live 16:9 playback above the dock.",
            "Control" to "Use the compact Play/Pause and Close buttons right on the strip.",
            "Restore" to "Tap the strip anytime to return to the Watch Page at the exact same timestamp."
        )
    ),
    ExploreTopic(
        id = "background_playback",
        icon = Icons.Outlined.Headphones,
        title = "Background Playback",
        subtitle = "Continue listening outside Yipyip",
        steps = listOf(
            "Enable / Disable" to "Use the Background Playback switch in App Settings → Playback.",
            "Leaving Yipyip" to "When enabled in standalone builds, audio continues when you press Home or lock your screen.",
            "Preview note" to "System media notifications depend on full foreground service support in an installed standalone APK."
        )
    )
)

/**
 * On-demand offline guide explaining how to navigate and use Yipyip.
 */
@Composable
fun ExploreYipyipScreen(
    onReplayIntro: () -> Unit = {},
    onBack: () -> Unit,
    bottomPadding: Dp = 36.dp
) {
    var expandedId by remember { mutableStateOf("getting_started") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(FloatingSurface)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Explore Yipyip",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 34.sp,
                        letterSpacing = (-0.9).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Discover what you can do and how everything works.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            items(EXPLORE_TOPICS, key = { it.id }) { topic ->
                ExpandableGuideCard(
                    icon = topic.icon,
                    title = topic.title,
                    subtitle = topic.subtitle,
                    expanded = expandedId == topic.id,
                    onToggle = {
                        expandedId = if (expandedId == topic.id) "" else topic.id
                    }
                ) {
                    topic.steps.forEach { (stepTitle, stepDesc) ->
                        GuideBulletRow(stepTitle, stepDesc)
                    }
                }
            }

            item(key = "replay_app_intro") {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                        .background(FloatingSurface)
                        .clickable(onClick = onReplayIntro)
                        .padding(horizontal = 18.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Replay,
                        contentDescription = "Replay App Introduction",
                        tint = com.jeizi.youprem.core.design.PlayerLavender,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.padding(start = 14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Replay App Introduction",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Take another look at what Yipyip offers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}
