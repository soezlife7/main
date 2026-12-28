package io.github.soezlife7.schedulelist.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.soezlife7.schedulelist.R

/** 고른 시안의 색. 앱과 위젯이 함께 쓴다. */
data class Palette(
    val background: Color,
    val surface: Color,
    /** 글자, 누른 탭, 큰 단추 */
    val ink: Color,
    val onInk: Color,
    val muted: Color,
    /** 탭 바탕과 고른 일정 */
    val track: Color,
    val widgetTrack: Color,
    val divider: Color,
    val outline: Color,
    val late: Color,
    val onLate: Color,
    val saturday: Color,
    val toast: Color,
    val onToast: Color,
)

val LightPalette = Palette(
    background = Color(0xFFF4F4F1),
    surface = Color(0xFFFFFFFF),
    ink = Color(0xFF17181C),
    onInk = Color(0xFFFFFFFF),
    muted = Color(0xFF5C5D63),
    track = Color(0xFFE4E4DE),
    widgetTrack = Color(0xFFF4F4F1),
    divider = Color(0xFFE2E2DD),
    outline = Color(0xFFC9C9C3),
    late = Color(0xFFC3251A),
    onLate = Color(0xFFFFFFFF),
    saturday = Color(0xFF1D4FC4),
    toast = Color(0xFF3A3B42),
    onToast = Color(0xFFFFFFFF),
)

/** 시안에는 어두운 화면이 없어 밝은 색을 뒤집어 정했다. */
val DarkPalette = Palette(
    background = Color(0xFF121316),
    surface = Color(0xFF1C1D21),
    ink = Color(0xFFF1F1EE),
    onInk = Color(0xFF17181C),
    muted = Color(0xFFB4B5BB),
    track = Color(0xFF2B2C31),
    widgetTrack = Color(0xFF2B2C31),
    divider = Color(0xFF3A3B41),
    outline = Color(0xFF4C4D54),
    late = Color(0xFFFFB4A9),
    onLate = Color(0xFF690005),
    saturday = Color(0xFFAFC6FF),
    toast = Color(0xFF3A3B42),
    onToast = Color(0xFFFFFFFF),
)

private val LocalPalette = staticCompositionLocalOf { LightPalette }

val palette: Palette
    @Composable get() = LocalPalette.current

/** 시안의 글꼴인 IBM Plex Sans KR. 파일을 바꿔 담아서 라이선스에 따라 다른 이름을 쓴다. */
private val ScheduleSans = FontFamily(
    Font(R.font.schedule_sans_regular, FontWeight.Normal),
    Font(R.font.schedule_sans_medium, FontWeight.Medium),
    Font(R.font.schedule_sans_semibold, FontWeight.SemiBold),
    Font(R.font.schedule_sans_bold, FontWeight.Bold),
)

private val ScheduleTypography = Typography().run {
    fun TextStyle.withFont() = copy(fontFamily = ScheduleSans, letterSpacing = 0.sp)
    Typography(
        displayLarge = displayLarge.withFont(),
        displayMedium = displayMedium.withFont(),
        displaySmall = displaySmall.withFont(),
        headlineLarge = headlineLarge.withFont(),
        headlineMedium = headlineMedium.withFont(),
        headlineSmall = headlineSmall.withFont(),
        titleLarge = titleLarge.withFont(),
        titleMedium = titleMedium.withFont(),
        titleSmall = titleSmall.withFont(),
        bodyLarge = bodyLarge.withFont(),
        bodyMedium = bodyMedium.withFont(),
        bodySmall = bodySmall.withFont(),
        labelLarge = labelLarge.withFont(),
        labelMedium = labelMedium.withFont(),
        labelSmall = labelSmall.withFont(),
    )
}

@Composable
fun ScheduleListTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) DarkPalette else LightPalette
    // 날짜 고르기 창처럼 직접 그리지 않는 부분에 쓰인다.
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = colors.ink,
        onPrimary = colors.onInk,
        secondaryContainer = colors.track,
        onSecondaryContainer = colors.ink,
        background = colors.background,
        onBackground = colors.ink,
        surface = colors.surface,
        onSurface = colors.ink,
        surfaceContainerHigh = colors.surface,
        onSurfaceVariant = colors.muted,
        outline = colors.outline,
        outlineVariant = colors.divider,
        error = colors.late,
        onError = colors.onLate,
    )
    CompositionLocalProvider(LocalPalette provides colors) {
        MaterialTheme(colorScheme = scheme, typography = ScheduleTypography, content = content)
    }
}
