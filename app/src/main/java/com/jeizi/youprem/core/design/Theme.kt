package com.jeizi.youprem.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jeizi.youprem.R

val AmoledBlack = Color(0xFF000000)
val SecondaryBackground = Color(0xFF101014)
val FloatingSurface = Color(0xFF19191E)
val ElevatedSurface = Color(0xFF23232A)
val SheetSurface = Color(0xFF0E0E12)
val ScrimDark = Color(0xBF000000)
val SubtleDivider = Color(0x1FFFFFFF)

val SurfaceElevated = Color(0xFF0E0E0E)
val SurfaceCard = Color(0xFF141414)
val BorderSubtle = Color(0xFF262626)
val AccentRed = Color(0xFFE50914)

val PlayerLavender = Color(0xFFB8A9F0)
val AccentStrong = Color(0xFFA391EB)
val AccentLight = Color(0xFFD9D0FF)
val AccentTint = Color(0x26B8A9F0)
val PlayerLavenderGlow = Color(0x4DB8A9F0)
val PlayerCharcoalOverlay = Color(0x99121216)
val PlayerSurfaceOverlay = Color(0xF2121217)

val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFA7A7B0)
val TextMuted = Color(0xFF777782)

private val AmoledColorScheme = darkColorScheme(
    primary = AccentRed,
    onPrimary = Color.White,
    secondary = PlayerLavender,
    onSecondary = AmoledBlack,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = AmoledBlack,
    onSurface = TextPrimary,
    surfaceVariant = FloatingSurface,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = Color(0xFFFF5A5F),
    onError = Color.White
)

val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold)
)

private val BaseTypography = Typography()

private val YouPremTypography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = InterFontFamily),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = InterFontFamily),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = InterFontFamily),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = InterFontFamily),
    headlineMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.3).sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
    ),
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimary
    ),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = InterFontFamily),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        color = TextPrimary
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        color = TextSecondary
    ),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = InterFontFamily),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = TextPrimary
    ),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = InterFontFamily)
)

@Composable
fun YouPremTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmoledColorScheme,
        typography = YouPremTypography,
        content = content
    )
}
