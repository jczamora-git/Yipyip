package com.jeizi.youprem.feature.personalization

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.local.InterestPreferencesStore
import com.jeizi.youprem.data.model.FollowedCreator
import com.jeizi.youprem.data.model.InterestCatalog

private enum class OnboardingStep {
    WELCOME,
    INTERESTS,
    CREATORS,
    COMPLETE
}

@Composable
fun PersonalizationOnboardingScreen(
    interestStore: InterestPreferencesStore,
    followingStore: FollowingStore,
    creatorViewModel: CreatorDiscoveryViewModel,
    onSkip: () -> Unit,
    onComplete: () -> Unit,
    onOpenChannel: (String) -> Unit
) {
    val savedPrefs by interestStore.preferences.collectAsStateWithLifecycle()
    val followedCreators by followingStore.followed.collectAsStateWithLifecycle()
    val followedUrls by followingStore.followedUrls.collectAsStateWithLifecycle()

    var currentStep by rememberSaveable { mutableStateOf(OnboardingStep.WELCOME) }
    var selectedInterests by remember { mutableStateOf(savedPrefs.selectedInterestIds) }
    var selectedSubtopics by remember { mutableStateOf(savedPrefs.selectedSubtopicIds) }

    BackHandler {
        when (currentStep) {
            OnboardingStep.WELCOME -> onSkip()
            OnboardingStep.INTERESTS -> currentStep = OnboardingStep.WELCOME
            OnboardingStep.CREATORS -> currentStep = OnboardingStep.INTERESTS
            OnboardingStep.COMPLETE -> onComplete()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                val enterOffset = if (forward) 1 else -1
                (slideInHorizontally(tween(240)) { it * enterOffset / 5 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(200)) { -it * enterOffset / 5 } + fadeOut(tween(160)))
            },
            label = "onboardingStep"
        ) { step ->
            when (step) {
                OnboardingStep.WELCOME -> OnboardingWelcomeStep(
                    onStart = { currentStep = OnboardingStep.INTERESTS },
                    onSkip = {
                        interestStore.markSkipped()
                        onSkip()
                    }
                )

                OnboardingStep.INTERESTS -> OnboardingInterestsStep(
                    selectedInterests = selectedInterests,
                    selectedSubtopics = selectedSubtopics,
                    onToggleInterest = { id ->
                        selectedInterests = if (id in selectedInterests) {
                            val removedSubs = InterestCatalog.byId(id)?.subtopics?.map { it.id }?.toSet().orEmpty()
                            selectedSubtopics = selectedSubtopics - removedSubs
                            selectedInterests - id
                        } else {
                            selectedInterests + id
                        }
                    },
                    onToggleSubtopic = { subId ->
                        selectedSubtopics = if (subId in selectedSubtopics) {
                            selectedSubtopics - subId
                        } else {
                            selectedSubtopics + subId
                        }
                    },
                    onBack = { currentStep = OnboardingStep.WELCOME },
                    onSkip = {
                        interestStore.markSkipped()
                        onSkip()
                    },
                    onContinue = {
                        interestStore.saveSelections(selectedInterests, selectedSubtopics)
                        currentStep = OnboardingStep.CREATORS
                    }
                )

                OnboardingStep.CREATORS -> OnboardingCreatorsStep(
                    selectedInterestIds = selectedInterests,
                    followedCreators = followedCreators,
                    followedUrls = followedUrls,
                    viewModel = creatorViewModel,
                    onBack = { currentStep = OnboardingStep.INTERESTS },
                    onOpenChannel = onOpenChannel,
                    onFinish = {
                        interestStore.markCompleted(selectedInterests, selectedSubtopics)
                        currentStep = OnboardingStep.COMPLETE
                    }
                )

                OnboardingStep.COMPLETE -> OnboardingCompleteStep(
                    selectedInterestIds = selectedInterests,
                    followedCount = followedCreators.size,
                    onExplore = onComplete
                )
            }
        }
    }
}

@Composable
private fun OnboardingWelcomeStep(
    onStart: () -> Unit,
    onSkip: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "YouPrem",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 22.sp,
                    letterSpacing = (-0.5).sp
                ),
                color = TextPrimary,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(PlayerLavender)
            )
        }

        Spacer(modifier = Modifier.height(52.dp))

        Text(
            text = "YOUR YOUPREM EXPERIENCE",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                letterSpacing = 1.6.sp
            ),
            color = PlayerLavender,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = buildAnnotatedString {
                append("Your world.\nYour ")
                withStyle(SpanStyle(color = PlayerLavender)) { append("videos.") }
            },
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 42.sp,
                lineHeight = 46.sp,
                letterSpacing = (-1.2).sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Tell us what you love watching.\nWe'll help you discover more of it.",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.5.sp, lineHeight = 23.sp),
            color = TextSecondary
        )

        Spacer(modifier = Modifier.weight(1f))

        // Abstract overlapping media tiles (Technology, Gaming, Entertainment)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            contentAlignment = Alignment.Center
        ) {
            AbstractWelcomeTile(
                icon = Icons.Default.Memory,
                label = "Tech",
                containerColor = FloatingSurface,
                modifier = Modifier
                    .offset(x = (-82).dp, y = 12.dp)
                    .rotate(-8f)
            )
            AbstractWelcomeTile(
                icon = Icons.Default.TheaterComedy,
                label = "Shows",
                containerColor = ElevatedSurface,
                modifier = Modifier
                    .offset(x = 82.dp, y = 14.dp)
                    .rotate(8f)
            )
            AbstractWelcomeTile(
                icon = Icons.Default.SportsEsports,
                label = "Gaming",
                containerColor = Color(0xFF231F32),
                accentTint = true,
                modifier = Modifier.offset(y = (-6).dp)
            )
        }

        Spacer(modifier = Modifier.weight(0.6f))

        YouPremPrimaryButton(
            text = "Make it mine",
            onClick = onStart
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            TextButton(onClick = onSkip) {
                Text(
                    text = "Maybe later",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun AbstractWelcomeTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: Color,
    accentTint: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .size(116.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(containerColor)
            .border(
                width = if (accentTint) 1.dp else 0.dp,
                color = if (accentTint) PlayerLavender.copy(alpha = 0.45f) else Color.Transparent,
                shape = RoundedCornerShape(26.dp)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (accentTint) PlayerLavender else TextPrimary,
            modifier = Modifier.size(30.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (accentTint) PlayerLavender else TextSecondary,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingInterestsStep(
    selectedInterests: Set<String>,
    selectedSubtopics: Set<String>,
    onToggleInterest: (String) -> Unit,
    onToggleSubtopic: (String) -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onContinue: () -> Unit
) {
    val selectedCategories = remember(selectedInterests) {
        InterestCatalog.ALL_INTERESTS.filter { it.id in selectedInterests && it.subtopics.isNotEmpty() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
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
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "STEP 01 / 02",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp
                ),
                color = PlayerLavender,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text(
                        text = "What are you into?",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 34.sp,
                            lineHeight = 38.sp,
                            letterSpacing = (-0.9).sp
                        ),
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Pick the things you never get tired of watching.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            val rows = InterestCatalog.ALL_INTERESTS.chunked(2)
            items(rows.size, key = { "row_$it" }) { rowIndex ->
                val pair = rows[rowIndex]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { category ->
                        YouPremCategoryTile(
                            category = category,
                            selected = category.id in selectedInterests,
                            onClick = { onToggleInterest(category.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            if (selectedCategories.isNotEmpty()) {
                item(key = "subtopics_header") {
                    Column(modifier = Modifier.padding(top = 14.dp)) {
                        Text(
                            text = "Fine-tune topics (optional)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Pick specific subtopics inside your selected interests.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                items(selectedCategories, key = { "subs_${it.id}" }) { category ->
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
                                YouPremSelectionPill(
                                    label = sub.label,
                                    selected = sub.id in selectedSubtopics,
                                    onClick = { onToggleSubtopic(sub.id) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AmoledBlack)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            val count = selectedInterests.size
            YouPremPrimaryButton(
                text = if (count > 0) "Continue ($count)" else "Continue",
                enabled = count > 0,
                onClick = onContinue
            )
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TextButton(onClick = onSkip) {
                    Text("Skip for now", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun OnboardingCreatorsStep(
    selectedInterestIds: Set<String>,
    followedCreators: List<FollowedCreator>,
    followedUrls: Set<String>,
    viewModel: CreatorDiscoveryViewModel,
    onBack: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onFinish: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current
    val availableTabs = remember(selectedInterestIds) {
        val chosen = InterestCatalog.ALL_INTERESTS.filter { it.id in selectedInterestIds }
        chosen.ifEmpty { InterestCatalog.ALL_INTERESTS.take(2) }
    }

    LaunchedEffect(availableTabs) {
        if (state.activeCategoryId == null || availableTabs.none { it.id == state.activeCategoryId }) {
            availableTabs.firstOrNull()?.let { viewModel.loadSuggestionsForInterest(it.id) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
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
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "STEP 02 / 02",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp
                ),
                color = PlayerLavender,
                fontWeight = FontWeight.Bold
            )
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Text(
                text = "Find your people.",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    letterSpacing = (-0.9).sp
                ),
                color = TextPrimary,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Follow creators locally. No YouTube account required.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Creator search field
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
                    if (state.searchQuery.isEmpty()) {
                        Text(
                            text = "Search YouTube creators...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                    BasicTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onQueryChanged,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                        cursorBrush = SolidColor(PlayerLavender),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                viewModel.submitSearch()
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            viewModel.onQueryChanged("")
                            state.activeCategoryId?.let(viewModel::loadSuggestionsForInterest)
                        },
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

            if (availableTabs.size > 1 && state.searchQuery.isBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableTabs, key = { it.id }) { tab ->
                        YouPremSelectionPill(
                            label = tab.label,
                            selected = state.activeCategoryId == tab.id,
                            onClick = { viewModel.loadSuggestionsForInterest(tab.id) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                state.isLoadingSuggestions || state.isSearching -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PlayerLavender, strokeWidth = 2.5.dp)
                    }
                }

                state.errorMessage != null && state.creators.isEmpty() -> {
                    YouPremEmptyState(
                        icon = Icons.Default.Search,
                        title = "Couldn't load creators",
                        subtitle = state.errorMessage.orEmpty(),
                        actionLabel = "Retry",
                        onAction = viewModel::retry
                    )
                }

                state.creators.isEmpty() -> {
                    YouPremEmptyState(
                        icon = Icons.Default.Search,
                        title = "No channels found",
                        subtitle = "Try searching for a creator name above."
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        items(state.creators, key = { "creator_${it.url}" }) { creator ->
                            YouPremCreatorRow(
                                creator = creator,
                                isFollowing = creator.url in followedUrls,
                                onToggleFollow = { viewModel.toggleFollow(creator) },
                                onClick = { onOpenChannel(creator.url) }
                            )
                        }
                    }
                }
            }
        }

        // Bottom summary + finish actions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AmoledBlack)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            if (followedCreators.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your creators",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                        followedCreators.take(5).forEach { creator ->
                            if (!creator.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = creator.avatarUrl,
                                    contentDescription = creator.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, AmoledBlack, CircleShape)
                                        .background(FloatingSurface)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, AmoledBlack, CircleShape)
                                        .background(AccentTint),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = creator.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = PlayerLavender,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    if (followedCreators.size > 5) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "+${followedCreators.size - 5}",
                            style = MaterialTheme.typography.labelMedium,
                            color = PlayerLavender,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            YouPremPrimaryButton(
                text = "Finish setup",
                onClick = onFinish
            )
            if (followedCreators.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TextButton(onClick = onFinish) {
                        Text("Skip creators", color = TextSecondary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingCompleteStep(
    selectedInterestIds: Set<String>,
    followedCount: Int,
    onExplore: () -> Unit
) {
    val labels = remember(selectedInterestIds) {
        InterestCatalog.ALL_INTERESTS.filter { it.id in selectedInterestIds }.map { it.label }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(AccentTint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = PlayerLavender,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "You're all set.",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 36.sp,
                letterSpacing = (-1.0).sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Your YouPrem experience starts with what you love.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        if (labels.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                labels.forEach { label ->
                    YouPremSelectionPill(label = label, selected = true, onClick = {})
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = when (followedCount) {
                0 -> "You can follow creators anytime from Following."
                1 -> "Following 1 creator locally."
                else -> "Following $followedCount creators locally."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.weight(1f))
        YouPremPrimaryButton(
            text = "Explore YouPrem",
            onClick = onExplore
        )
    }
}
