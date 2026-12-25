package com.jeizi.youprem.feature.personalization

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.SheetSurface
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.local.InterestPreferencesStore

/**
 * Mochy-inspired Personalization Settings hub with oversized editorial heading,
 * featured rounded card, and real 2-column management tiles.
 */
@Composable
fun PersonalizationSettingsScreen(
    interestStore: InterestPreferencesStore,
    followingStore: FollowingStore,
    onEditInterests: () -> Unit,
    onManageCreators: () -> Unit,
    onBack: () -> Unit
) {
    val prefs by interestStore.preferences.collectAsStateWithLifecycle()
    val followed by followingStore.followed.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        YouPremSettingsHeader(
            title = "Make it yours.",
            subtitle = "Shape what you discover.",
            onBack = onBack
        )

        Spacer(modifier = Modifier.height(26.dp))

        Text(
            text = "YOUR EXPERIENCE",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                letterSpacing = 1.4.sp
            ),
            color = PlayerLavender,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))

        YouPremFeatureCard(
            title = "Personalize Discover",
            subtitle = "Choose topics and fine-tune what Yipyip explores.",
            onClick = onEditInterests,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            YouPremSettingsTile(
                icon = Icons.Default.Category,
                title = "Interests",
                value = run {
                    val interestCount = prefs.selectedInterestIds.size
                    val topicCount = prefs.selectedSubtopicIds.size + prefs.totalCustomTopicsCount
                    when {
                        interestCount == 0 -> "None selected"
                        topicCount > 0 -> "$interestCount · $topicCount topics"
                        interestCount == 1 -> "1 selected"
                        else -> "$interestCount selected"
                    }
                },
                onClick = onEditInterests,
                modifier = Modifier.weight(1f)
            )
            YouPremSettingsTile(
                icon = Icons.Default.Group,
                title = "Your Creators",
                value = when (followed.size) {
                    0 -> "None followed"
                    1 -> "1 following"
                    else -> "${followed.size} following"
                },
                onClick = onManageCreators,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(26.dp))

        Text(
            text = "ACTIVITY SIGNALS",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                letterSpacing = 1.4.sp
            ),
            color = PlayerLavender,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(FloatingSurface)
                .clickable {
                    interestStore.setUseActivityForRecommendations(!prefs.useActivityForRecommendations)
                }
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Use activity for recommendations",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Suggest videos from recent watches and searches without changing your saved interests.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = prefs.useActivityForRecommendations,
                onCheckedChange = { interestStore.setUseActivityForRecommendations(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AmoledBlack,
                    checkedTrackColor = PlayerLavender,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SheetSurface
                )
            )
        }

        Spacer(modifier = Modifier.height(36.dp))
    }
}
