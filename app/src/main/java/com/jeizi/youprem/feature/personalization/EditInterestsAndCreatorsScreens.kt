package com.jeizi.youprem.feature.personalization

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.SheetSurface
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.local.InterestPreferencesStore
import com.jeizi.youprem.data.model.InterestCatalog

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditInterestsScreen(
    interestStore: InterestPreferencesStore,
    onBack: () -> Unit
) {
    val prefs by interestStore.preferences.collectAsStateWithLifecycle()
    var showResetDialog by remember { mutableStateOf(false) }

    val selectedCategories = remember(prefs.selectedInterestIds) {
        InterestCatalog.ALL_INTERESTS.filter { it.id in prefs.selectedInterestIds && it.subtopics.isNotEmpty() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        YouPremSettingsHeader(
            title = "Your interests.",
            subtitle = "Change what YouPrem explores for you.",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val rows = InterestCatalog.ALL_INTERESTS.chunked(2)
            items(rows.size, key = { "edit_row_$it" }) { rowIndex ->
                val pair = rows[rowIndex]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { category ->
                        val isSelected = category.id in prefs.selectedInterestIds
                        YouPremCategoryTile(
                            category = category,
                            selected = isSelected,
                            onClick = {
                                val nextInterests = if (isSelected) {
                                    prefs.selectedInterestIds - category.id
                                } else {
                                    prefs.selectedInterestIds + category.id
                                }
                                val nextSubs = if (isSelected) {
                                    prefs.selectedSubtopicIds - category.subtopics.map { it.id }.toSet()
                                } else {
                                    prefs.selectedSubtopicIds
                                }
                                interestStore.saveSelections(nextInterests, nextSubs)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }

            if (selectedCategories.isNotEmpty()) {
                item(key = "edit_subs_header") {
                    Text(
                        text = "Subtopics",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                }

                items(selectedCategories, key = { "edit_subs_${it.id}" }) { category ->
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        Text(
                            text = category.label.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.sp,
                                letterSpacing = 1.2.sp
                            ),
                            color = PlayerLavender,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            category.subtopics.forEach { sub ->
                                val isSubSelected = sub.id in prefs.selectedSubtopicIds
                                YouPremSelectionPill(
                                    label = sub.label,
                                    selected = isSubSelected,
                                    onClick = {
                                        val nextSubs = if (isSubSelected) {
                                            prefs.selectedSubtopicIds - sub.id
                                        } else {
                                            prefs.selectedSubtopicIds + sub.id
                                        }
                                        interestStore.saveSelections(prefs.selectedInterestIds, nextSubs)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (prefs.selectedInterestIds.isNotEmpty()) {
                item(key = "reset_btn") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp, bottom = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(onClick = { showResetDialog = true }) {
                            Text("Reset interests", color = TextSecondary)
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = SheetSurface,
            title = { Text("Reset interests?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "This clears your selected interests and subtopics. Followed creators will not be removed.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        interestStore.resetInterests()
                        showResetDialog = false
                    }
                ) {
                    Text("Reset", color = PlayerLavender, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
fun ManageCreatorsScreen(
    followingStore: FollowingStore,
    creatorViewModel: CreatorDiscoveryViewModel,
    onOpenChannel: (String) -> Unit,
    onBack: () -> Unit
) {
    val followed by followingStore.followed.collectAsStateWithLifecycle()
    val followedUrls by followingStore.followedUrls.collectAsStateWithLifecycle()
    val discoveryState by creatorViewModel.uiState.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current

    var sortByName by remember { mutableStateOf(false) }
    val sortedFollowed = remember(followed, sortByName) {
        if (sortByName) followed.sortedBy { it.name.lowercase() } else followed
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        YouPremSettingsHeader(
            title = "Your creators.",
            subtitle = "Choose the voices you want in your feed.",
            onBack = onBack
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(50.dp)
                .clip(RoundedCornerShape(50))
                .background(FloatingSurface)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (discoveryState.searchQuery.isEmpty()) {
                    Text(
                        text = "Search more YouTube creators...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
                BasicTextField(
                    value = discoveryState.searchQuery,
                    onValueChange = creatorViewModel::onQueryChanged,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                    cursorBrush = SolidColor(PlayerLavender),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboardController?.hide()
                            creatorViewModel.submitSearch()
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (discoveryState.searchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { creatorViewModel.onQueryChanged("") },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Clear search",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (discoveryState.searchQuery.isNotBlank()) {
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    discoveryState.isSearching -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = PlayerLavender, strokeWidth = 2.5.dp)
                        }
                    }
                    discoveryState.errorMessage != null && discoveryState.creators.isEmpty() -> {
                        YouPremEmptyState(
                            icon = Icons.Default.Search,
                            title = "Search failed",
                            subtitle = discoveryState.errorMessage.orEmpty(),
                            actionLabel = "Retry",
                            onAction = creatorViewModel::retry
                        )
                    }
                    discoveryState.creators.isEmpty() -> {
                        YouPremEmptyState(
                            icon = Icons.Default.Search,
                            title = "No channels found",
                            subtitle = "Press search on the keyboard to look up channels."
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 10.dp)
                        ) {
                            items(discoveryState.creators, key = { "manage_search_${it.url}" }) { creator ->
                                YouPremCreatorRow(
                                    creator = creator,
                                    isFollowing = creator.url in followedUrls,
                                    onToggleFollow = { creatorViewModel.toggleFollow(creator) },
                                    onClick = { onOpenChannel(creator.url) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (followed.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    YouPremSelectionPill(
                        label = "Recently followed",
                        selected = !sortByName,
                        onClick = { sortByName = false }
                    )
                    YouPremSelectionPill(
                        label = "A–Z",
                        selected = sortByName,
                        onClick = { sortByName = true }
                    )
                }
            }

            if (sortedFollowed.isEmpty()) {
                YouPremEmptyState(
                    icon = Icons.Default.Search,
                    title = "No followed creators yet",
                    subtitle = "Search above for real YouTube creators to follow locally."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    items(sortedFollowed, key = { "manage_followed_${it.url}" }) { creator ->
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
}
