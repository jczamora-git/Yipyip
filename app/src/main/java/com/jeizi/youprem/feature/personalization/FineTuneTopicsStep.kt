package com.jeizi.youprem.feature.personalization

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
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
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.local.InterestPreferencesStore
import com.jeizi.youprem.data.model.InterestCatalog

/**
 * Step 2 of 3 (optional): Fine-tune subtopics and custom specific topics
 * grouped per selected interest. Skipping preserves existing selections.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FineTuneTopicsStep(
    selectedInterests: Set<String>,
    selectedSubtopics: Set<String>,
    customTopicsByInterest: Map<String, List<String>>,
    isEditMode: Boolean,
    onToggleSubtopic: (String) -> Unit,
    onAddCustomTopic: (interestId: String, topic: String) -> Unit,
    onRemoveCustomTopic: (interestId: String, topic: String) -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onContinue: () -> Unit
) {
    val availableCategories = remember(selectedInterests) {
        InterestCatalog.ALL_INTERESTS.filter { it.id in selectedInterests }
    }
    var activeCategoryId by remember(availableCategories) {
        mutableStateOf(availableCategories.firstOrNull()?.id)
    }
    val activeCategory = availableCategories.firstOrNull { it.id == activeCategoryId }
        ?: availableCategories.firstOrNull()

    var topicInput by remember(activeCategory?.id) { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    val activeCustomTopics = remember(activeCategory?.id, customTopicsByInterest) {
        activeCategory?.id?.let { customTopicsByInterest[it].orEmpty() }.orEmpty()
    }
    val atLimit = activeCustomTopics.size >= InterestPreferencesStore.MAX_CUSTOM_TOPICS_PER_INTEREST

    fun submitInput() {
        val catId = activeCategory?.id ?: return
        val trimmed = topicInput.trim().take(InterestPreferencesStore.MAX_TOPIC_LENGTH)
        if (trimmed.isEmpty() || atLimit) return
        onAddCustomTopic(catId, trimmed)
        topicInput = ""
        keyboardController?.hide()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Top Bar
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
                text = if (isEditMode) "EDIT · 02 / 03" else "STEP 02 / 03",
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
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "finetune_header") {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    Text(
                        text = "Fine-tune your world.",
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
                        text = "Tell us what you love watching.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            if (availableCategories.size > 1) {
                item(key = "finetune_category_tabs") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableCategories, key = { it.id }) { category ->
                            YouPremSelectionPill(
                                label = category.label,
                                selected = category.id == activeCategory?.id,
                                onClick = { activeCategoryId = category.id }
                            )
                        }
                    }
                }
            }

            if (activeCategory != null) {
                // A. Suggested Subtopics
                if (activeCategory.subtopics.isNotEmpty()) {
                    item(key = "finetune_subtopics_${activeCategory.id}") {
                        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                            Text(
                                text = "SUGGESTED SUBTOPICS",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.sp,
                                    letterSpacing = 1.3.sp
                                ),
                                color = PlayerLavender,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                activeCategory.subtopics.forEach { sub ->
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

                // B. Specific Topics (curated suggestions + custom input)
                item(key = "finetune_specific_${activeCategory.id}") {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Text(
                            text = "ADD SOMETHING SPECIFIC",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.sp,
                                letterSpacing = 1.3.sp
                            ),
                            color = PlayerLavender,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(FloatingSurface)
                                .padding(start = 16.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (topicInput.isEmpty()) {
                                    Text(
                                        text = "Game, anime, creator topic...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                }
                                BasicTextField(
                                    value = topicInput,
                                    onValueChange = { next ->
                                        topicInput = next.take(InterestPreferencesStore.MAX_TOPIC_LENGTH)
                                    },
                                    singleLine = true,
                                    enabled = !atLimit,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                                    cursorBrush = SolidColor(PlayerLavender),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submitInput() }),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            val canAdd = topicInput.trim().isNotEmpty() && !atLimit
                            val btnBg by animateColorAsState(
                                targetValue = if (canAdd) PlayerLavender else AccentTint,
                                animationSpec = tween(150),
                                label = "addTopicBtnBg"
                            )
                            IconButton(
                                onClick = ::submitInput,
                                enabled = canAdd,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(btnBg)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add topic",
                                    tint = if (canAdd) AmoledBlack else TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (atLimit) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Up to ${InterestPreferencesStore.MAX_CUSTOM_TOPICS_PER_INTEREST} custom topics per interest.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }

                        if (activeCategory.suggestedTopics.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Popular ideas",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                activeCategory.suggestedTopics.forEach { idea ->
                                    val isAdded = activeCustomTopics.any {
                                        it.equals(idea, ignoreCase = true)
                                    }
                                    YouPremSelectionPill(
                                        label = idea,
                                        selected = isAdded,
                                        onClick = {
                                            if (isAdded) {
                                                val match = activeCustomTopics.firstOrNull {
                                                    it.equals(idea, ignoreCase = true)
                                                } ?: idea
                                                onRemoveCustomTopic(activeCategory.id, match)
                                            } else if (!atLimit) {
                                                onAddCustomTopic(activeCategory.id, idea)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // C. Selected Topic Chips
                if (activeCustomTopics.isNotEmpty()) {
                    item(key = "finetune_selected_${activeCategory.id}") {
                        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                            Text(
                                text = "SELECTED FOR ${activeCategory.label.uppercase()}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.sp,
                                    letterSpacing = 1.3.sp
                                ),
                                color = TextSecondary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                activeCustomTopics.forEach { topic ->
                                    RemovableTopicChip(
                                        label = topic,
                                        onRemove = { onRemoveCustomTopic(activeCategory.id, topic) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky bottom Continue + Skip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AmoledBlack)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            YouPremPrimaryButton(
                text = "Continue",
                onClick = onContinue
            )
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TextButton(onClick = onSkip) {
                    Text(text = "Skip", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun RemovableTopicChip(
    label: String,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(AccentTint)
            .border(1.dp, PlayerLavender.copy(alpha = 0.55f), RoundedCornerShape(50))
            .clickable(onClick = onRemove)
            .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
            color = PlayerLavender,
            fontWeight = FontWeight.SemiBold
        )
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Remove $label",
            tint = PlayerLavender,
            modifier = Modifier.size(15.dp)
        )
    }
}
