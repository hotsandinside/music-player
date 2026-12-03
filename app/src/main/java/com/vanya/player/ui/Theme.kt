package com.vanya.player.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

// ---------- Экспрессив: динамические цвета Android, запасные палитры ----------

private val ExpressiveDark = darkColorScheme(
    primary = Color(0xFFCFBCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondaryContainer = Color(0xFF4A4458),
    tertiary = Color(0xFFFFB0C8),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD8E4),
    background = Color(0xFF141218),
    surface = Color(0xFF141218),
)

private val ExpressiveLight = lightColorScheme(
    primary = Color(0xFF6750A4),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    tertiary = Color(0xFF7D5260),
    tertiaryContainer = Color(0xFFFFD8E4),
    onTertiaryContainer = Color(0xFF31111D),
    background = Color(0xFFFDF7FF),
    surface = Color(0xFFFDF7FF),
)

// ---------- Слоновая кость: бумага и чернила ----------

private val IvoryLight = lightColorScheme(
    primary = Color(0xFF8C3B22),
    onPrimary = Color(0xFFFBF6EC),
    primaryContainer = Color(0xFFF1DACD),
    onPrimaryContainer = Color(0xFF3B1409),
    secondary = Color(0xFF5E564B),
    onSecondary = Color(0xFFFBF6EC),
    secondaryContainer = Color(0xFFEBE2D0),
    onSecondaryContainer = Color(0xFF2A241D),
    tertiary = Color(0xFF4F6B4A),
    tertiaryContainer = Color(0xFFDDE8D6),
    onTertiaryContainer = Color(0xFF17271A),
    background = Color(0xFFF7F2E8),
    onBackground = Color(0xFF1C1915),
    surface = Color(0xFFF7F2E8),
    onSurface = Color(0xFF1C1915),
    surfaceVariant = Color(0xFFEDE5D5),
    onSurfaceVariant = Color(0xFF6B6257),
    surfaceContainerLowest = Color(0xFFFFFDF8),
    surfaceContainerLow = Color(0xFFF3EDE1),
    surfaceContainer = Color(0xFFEFE8DA),
    surfaceContainerHigh = Color(0xFFE9E1D0),
    surfaceContainerHighest = Color(0xFFE3DAC6),
    outline = Color(0xFF9A8F82),
    outlineVariant = Color(0xFFD9D0BE),
    error = Color(0xFF9F3B2E),
)

private val IvoryDark = darkColorScheme(
    primary = Color(0xFFE0A082),
    onPrimary = Color(0xFF3B1409),
    primaryContainer = Color(0xFF5A2A18),
    onPrimaryContainer = Color(0xFFF7DCCF),
    secondary = Color(0xFFCDC3B4),
    onSecondary = Color(0xFF2A241D),
    secondaryContainer = Color(0xFF3A342B),
    onSecondaryContainer = Color(0xFFEBE2D0),
    tertiary = Color(0xFFB4C9AC),
    tertiaryContainer = Color(0xFF344A31),
    onTertiaryContainer = Color(0xFFDDE8D6),
    background = Color(0xFF15120F),
    onBackground = Color(0xFFEDE4D3),
    surface = Color(0xFF15120F),
    onSurface = Color(0xFFEDE4D3),
    surfaceVariant = Color(0xFF2A241D),
    onSurfaceVariant = Color(0xFFA89D8E),
    surfaceContainerLowest = Color(0xFF0F0D0A),
    surfaceContainerLow = Color(0xFF1B1813),
    surfaceContainer = Color(0xFF201C16),
    surfaceContainerHigh = Color(0xFF28231C),
    surfaceContainerHighest = Color(0xFF322C24),
    outline = Color(0xFF7B7064),
    outlineVariant = Color(0xFF3A342B),
    error = Color(0xFFF2B8A8),
)

// ---------- Стекло: всегда тёмное, панели — белая дымка ----------

private fun glassScheme(accent: Color): ColorScheme {
    val ink = Color(0xFF0A0A10)
    val white = Color.White
    return darkColorScheme(
        primary = accent,
        onPrimary = ink,
        primaryContainer = white.copy(alpha = 0.16f),
        onPrimaryContainer = white,
        secondary = white.copy(alpha = 0.85f),
        onSecondary = ink,
        secondaryContainer = white.copy(alpha = 0.16f),
        onSecondaryContainer = white,
        tertiary = accent,
        tertiaryContainer = white.copy(alpha = 0.18f),
        onTertiaryContainer = white,
        background = ink,
        onBackground = white,
        surface = ink,
        onSurface = white,
        surfaceVariant = white.copy(alpha = 0.10f),
        onSurfaceVariant = white.copy(alpha = 0.72f),
        surfaceContainerLowest = ink,
        surfaceContainerLow = Color(0xFF15151C),
        surfaceContainer = white.copy(alpha = 0.08f),
        surfaceContainerHigh = Color(0xFF1E1E27),
        surfaceContainerHighest = white.copy(alpha = 0.14f),
        inverseSurface = Color(0xFFECECF4),
        inverseOnSurface = ink,
        outline = white.copy(alpha = 0.22f),
        outlineVariant = white.copy(alpha = 0.12f),
        scrim = Color.Black,
        error = Color(0xFFFFB4AB),
    )
}

// ---------- Типографика ----------

private fun Typography.withFonts(display: FontFamily, body: FontFamily, displayWeight: FontWeight, titleWeight: FontWeight, tracking: Float): Typography = copy(
    displayLarge = displayLarge.copy(fontFamily = display, fontWeight = displayWeight, letterSpacing = tracking.sp),
    displayMedium = displayMedium.copy(fontFamily = display, fontWeight = displayWeight, letterSpacing = tracking.sp),
    displaySmall = displaySmall.copy(fontFamily = display, fontWeight = displayWeight, letterSpacing = tracking.sp),
    headlineLarge = headlineLarge.copy(fontFamily = display, fontWeight = displayWeight, letterSpacing = tracking.sp),
    headlineMedium = headlineMedium.copy(fontFamily = display, fontWeight = displayWeight, letterSpacing = tracking.sp),
    headlineSmall = headlineSmall.copy(fontFamily = display, fontWeight = displayWeight, letterSpacing = (tracking / 2).sp),
    titleLarge = titleLarge.copy(fontFamily = display, fontWeight = titleWeight, letterSpacing = (tracking / 2).sp),
    titleMedium = titleMedium.copy(fontFamily = body, fontWeight = FontWeight.SemiBold),
    titleSmall = titleSmall.copy(fontFamily = body, fontWeight = FontWeight.SemiBold),
    bodyLarge = bodyLarge.copy(fontFamily = body),
    bodyMedium = bodyMedium.copy(fontFamily = body),
    bodySmall = bodySmall.copy(fontFamily = body),
    labelLarge = labelLarge.copy(fontFamily = body, fontWeight = FontWeight.SemiBold),
    labelMedium = labelMedium.copy(fontFamily = body, fontWeight = FontWeight.SemiBold),
    labelSmall = labelSmall.copy(fontFamily = body, fontWeight = FontWeight.Medium),
)

private fun typographyFor(id: LookId): Typography {
    val base = Typography()
    return when (id) {
        LookId.IVORY -> base.withFonts(Playfair, Manrope, FontWeight.Normal, FontWeight.SemiBold, -0.4f)
        LookId.GLASS -> base.withFonts(Manrope, Manrope, FontWeight.ExtraBold, FontWeight.Bold, -1.0f)
        LookId.EXPRESSIVE -> base.withFonts(Unbounded, Manrope, FontWeight.Bold, FontWeight.Medium, -0.6f)
    }
}

/** Стиль большого заголовка экрана — у каждой темы свой размер. */
@Composable
fun screenTitleStyle(): TextStyle = when (LocalLook.current.id) {
    LookId.IVORY -> MaterialTheme.typography.displaySmall
    LookId.GLASS -> MaterialTheme.typography.headlineLarge
    LookId.EXPRESSIVE -> MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val lookId by LookState.current
    val look = remember(lookId) { Look.of(lookId) }
    val systemDark = isSystemInDarkTheme()
    val dark = look.glass || systemDark
    val context = LocalContext.current
    val dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val scheme = when (lookId) {
        LookId.IVORY -> if (systemDark) IvoryDark else IvoryLight
        LookId.GLASS -> glassScheme(
            if (dynamic) dynamicDarkColorScheme(context).primary else Color(0xFFCDD6FF),
        )
        LookId.EXPRESSIVE -> when {
            dynamic -> if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            systemDark -> ExpressiveDark
            else -> ExpressiveLight
        }
    }
    val typography = remember(lookId) { typographyFor(lookId) }
    val shapes = remember(lookId) {
        Shapes(
            extraSmall = RoundedCornerShape(look.chipCorner.coerceAtMost(12.dp)),
            small = RoundedCornerShape(look.chipCorner.coerceAtMost(16.dp)),
            medium = RoundedCornerShape(look.cardCorner.coerceAtMost(24.dp)),
            large = RoundedCornerShape(look.cardCorner),
            extraLarge = RoundedCornerShape(look.cardCorner + 4.dp),
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(LocalLook provides look) {
        MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes, content = content)
    }
}
