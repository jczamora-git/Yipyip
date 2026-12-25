package com.jeizi.youprem.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val YipyipSheetContainerColor = Color(0xFF101014)
private val YipyipSheetScrimColor = Color.Black.copy(alpha = 0.65f)
private val YipyipSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val YipyipCardShape = RoundedCornerShape(18.dp)

/**
 * Shared Yipyip modal bottom-sheet scaffold unifying surface color, corners, drag handle,
 * responsive max height, internal scrolling, safe-area insets, and content spacing across
 * About Yipyip, Yipyip Version, and Update Available sheets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YipyipInfoSheetScaffold(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = YipyipSheetContainerColor,
        scrimColor = YipyipSheetScrimColor,
        shape = YipyipSheetShape,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = Color.White.copy(alpha = 0.24f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun YipyipSheetHeader(
    title: String,
    subtitle: String? = null,
    subtitleColor: Color = TextSecondary,
    badgeText: String? = null,
    icon: @Composable () -> Unit = {
        YipyipLogo(
            color = PlayerLavender,
            contentDescription = "Yipyip",
            modifier = Modifier.size(48.dp)
        )
    }
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        icon()
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 24.sp,
                letterSpacing = (-0.5).sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 19.sp
                ),
                color = subtitleColor,
                fontWeight = if (subtitleColor == PlayerLavender) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center
            )
        }
        if (!badgeText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = PlayerLavender,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(AccentTint)
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
fun YipyipSheetCard(
    modifier: Modifier = Modifier,
    horizontalPadding: Int = 18,
    verticalPadding: Int = 14,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(YipyipCardShape)
            .background(FloatingSurface)
            .padding(horizontal = horizontalPadding.dp, vertical = verticalPadding.dp),
        content = content
    )
}

@Composable
fun YipyipSheetPrimaryButton(
    label: String,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = PlayerLavender,
            contentColor = AmoledBlack,
            disabledContainerColor = PlayerLavender.copy(alpha = 0.45f),
            disabledContentColor = AmoledBlack.copy(alpha = 0.7f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = AmoledBlack,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun YipyipSheetSecondaryButton(
    label: String = "Done",
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = ElevatedSurface,
            contentColor = TextPrimary
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            fontWeight = FontWeight.SemiBold
        )
    }
}
