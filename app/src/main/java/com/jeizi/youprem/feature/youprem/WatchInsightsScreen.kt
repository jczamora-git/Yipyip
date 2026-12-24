package com.jeizi.youprem.feature.youprem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.local.InterestPreferencesStore
import com.jeizi.youprem.data.local.WatchHistoryEntry
import com.jeizi.youprem.data.local.WatchHistoryStore
import com.jeizi.youprem.feature.personalization.YouPremEmptyState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class CreatorWatchStat(
    val channelName: String,
    val videoCount: Int
)

data class WatchInsightsUiState(
    val videosWatched: Int = 0,
    val completedVideos: Int = 0,
    val topCreators: List<CreatorWatchStat> = emptyList(),
    val selectedInterestCount: Int = 0
) {
    val hasData: Boolean get() = videosWatched > 0
}

class WatchInsightsViewModel(
    watchHistoryStore: WatchHistoryStore,
    interestStore: InterestPreferencesStore?
) : ViewModel() {

    private val prefsFlow = interestStore?.preferences
        ?: kotlinx.coroutines.flow.MutableStateFlow(com.jeizi.youprem.data.local.InterestPreferences())

    val uiState: StateFlow<WatchInsightsUiState> = combine(
        watchHistoryStore.entries,
        prefsFlow
    ) { entries, prefs ->
        buildInsights(entries, prefs.selectedInterestIds.size)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = buildInsights(
            watchHistoryStore.entries.value,
            interestStore?.preferences?.value?.selectedInterestIds?.size ?: 0
        )
    )

    private fun buildInsights(
        entries: List<WatchHistoryEntry>,
        interestCount: Int
    ): WatchInsightsUiState {
        val completedCount = entries.count { it.completed }
        val topCreators = entries
            .filter { it.channelName.isNotBlank() }
            .groupingBy { it.channelName.trim() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { CreatorWatchStat(it.key, it.value) }

        return WatchInsightsUiState(
            videosWatched = entries.size,
            completedVideos = completedCount,
            topCreators = topCreators,
            selectedInterestCount = interestCount
        )
    }

    class Factory(
        private val watchHistoryStore: WatchHistoryStore,
        private val interestStore: InterestPreferencesStore?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WatchInsightsViewModel(watchHistoryStore, interestStore) as T
        }
    }
}

@Composable
fun WatchInsightsScreen(
    viewModel: WatchInsightsViewModel,
    onBack: () -> Unit,
    bottomPadding: Dp = 36.dp
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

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
                    .size(42.dp)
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

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Text(
                text = "Your Watch Insights.",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 32.sp,
                    letterSpacing = (-0.8).sp
                ),
                color = TextPrimary,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "A closer look at what you enjoy.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (!state.hasData) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomPadding),
                contentAlignment = Alignment.Center
            ) {
                YouPremEmptyState(
                    icon = Icons.Outlined.BarChart,
                    title = "Your insights will grow as you watch.",
                    subtitle = "Real viewing stats appear here from your local history."
                )
            }
        } else {
            val maxCreatorCount = state.topCreators.maxOfOrNull { it.videoCount }?.coerceAtLeast(1) ?: 1

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    bottom = bottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item(key = "insights_metrics") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InsightMetricCard(
                            label = "Videos Watched",
                            value = state.videosWatched.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        InsightMetricCard(
                            label = "Completed Videos",
                            value = state.completedVideos.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (state.topCreators.isNotEmpty()) {
                    item(key = "insights_creators_heading") {
                        Text(
                            text = "Your favorite creators",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    items(state.topCreators, key = { "insight_creator_${it.channelName}" }) { stat ->
                        val fraction = (stat.videoCount.toFloat() / maxCreatorCount.toFloat()).coerceIn(0f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(FloatingSurface)
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(AccentTint),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stat.channelName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PlayerLavender,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stat.channelName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (stat.videoCount == 1) "1 video" else "${stat.videoCount} videos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.08f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(PlayerLavender)
                                )
                            }
                        }
                    }
                }

                item(key = "insights_note") {
                    Text(
                        text = "Counts are computed strictly from your local watch history. Total watch hours and topic percentages are deferred until reliable per-session tracking is available.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = TextMuted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(FloatingSurface)
            .padding(18.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 34.sp,
                letterSpacing = (-0.8).sp
            ),
            color = PlayerLavender,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}
