package com.jeizi.youprem.feature.following

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.feature.personalization.YouPremCreatorRow
import com.jeizi.youprem.feature.personalization.YouPremEmptyState

/**
 * Displays locally followed creators with direct access to public channel pages
 * and creator management. Zero fabricated channels or fake account syncing.
 */
@Composable
fun FollowingScreen(
    followingStore: FollowingStore,
    onOpenChannel: (String) -> Unit,
    onDiscoverCreators: () -> Unit,
    onManageCreators: () -> Unit,
    modifier: Modifier = Modifier
) {
    val followed by followingStore.followed.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Your Creators",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 30.sp,
                        letterSpacing = (-0.6).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "The people behind your favorite videos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            if (followed.isNotEmpty()) {
                Text(
                    text = "Manage",
                    style = MaterialTheme.typography.labelMedium,
                    color = PlayerLavender,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onManageCreators)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        if (followed.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 112.dp),
                contentAlignment = Alignment.Center
            ) {
                YouPremEmptyState(
                    icon = Icons.Outlined.Group,
                    title = "You haven't followed anyone yet.",
                    subtitle = "Find creators you love and they'll show up here.",
                    actionLabel = "Discover creators",
                    onAction = onDiscoverCreators
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 116.dp)
            ) {
                items(followed, key = { "followed_${it.url}" }) { creator ->
                    val summary = creator.toCreatorSummary()
                    YouPremCreatorRow(
                        creator = summary,
                        isFollowing = true,
                        onToggleFollow = { followingStore.toggleFollow(summary) },
                        onClick = { onOpenChannel(creator.url) }
                    )
                }
            }
        }
    }
}
