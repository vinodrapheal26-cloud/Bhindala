package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val BhindlaShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp)
)

@Immutable
data class BhindlaMoodColors(
    val emotionKey: String,
    val isDark: Boolean,
    val gradientTop: Color,
    val gradientMid: Color,
    val gradientBottom: Color,
    val accentDeep: Color,
    val accentSoft: Color,
    val cardGlass: Color,
    val leafTint: Color
)

val LocalBhindlaMoodColors = staticCompositionLocalOf {
    BhindlaMoodColors(
        emotionKey = "DEFAULT",
        isDark = false,
        gradientTop = Color(0xFFE9D8FF),
        gradientMid = Color(0xFFF8F3FF),
        gradientBottom = Color(0xFFE2D0FF),
        accentDeep = BhindlaPurple,
        accentSoft = BhindlaLavender,
        cardGlass = Color(0xF5FFFFFF),
        leafTint = Color(0xFF7E57C2)
    )
}

val LocalBhindlaMoodOptions = staticCompositionLocalOf<List<MoodOption>> {
    defaultMoodOptions()
}

@Composable
fun BhindlaTheme(
    themeMode: String = "system",
    activeEmotion: String = "DEFAULT",
    overrideMoodHex: String? = null,
    moodOptions: List<MoodOption> = defaultMoodOptions(),
    language: String = "en",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    val emotionPalette = if (!overrideMoodHex.isNullOrBlank()) {
        paletteFromHex(overrideMoodHex)
    } else {
        resolveEmotionPalette(activeEmotion, moodOptions)
    }
    val animSpec = tween<Color>(durationMillis = 420)

    val animatedPrimary by animateColorAsState(
        targetValue = if (darkTheme) emotionPalette.primaryDark else emotionPalette.primary,
        animationSpec = animSpec,
        label = "primaryColor"
    )
    val animatedPrimaryContainer by animateColorAsState(
        targetValue = if (darkTheme) emotionPalette.containerDark else emotionPalette.containerLight,
        animationSpec = animSpec,
        label = "primaryContainerColor"
    )
    val animatedBgTop by animateColorAsState(
        targetValue = if (darkTheme) emotionPalette.bgTopDark else emotionPalette.bgTopLight,
        animationSpec = animSpec,
        label = "bgTopColor"
    )
    val animatedBgMid by animateColorAsState(
        targetValue = if (darkTheme) emotionPalette.bgTopDark else emotionPalette.bgMidLight,
        animationSpec = animSpec,
        label = "bgMidColor"
    )
    val animatedBgBottom by animateColorAsState(
        targetValue = if (darkTheme) emotionPalette.bgBottomDark else emotionPalette.bgBottomLight,
        animationSpec = animSpec,
        label = "bgBottomColor"
    )
    val animatedSurface by animateColorAsState(
        targetValue = if (darkTheme) emotionPalette.surfaceDark else emotionPalette.surfaceLight,
        animationSpec = animSpec,
        label = "surfaceColor"
    )
    val animatedSurfaceVariant by animateColorAsState(
        targetValue = if (darkTheme) emotionPalette.surfaceVariantDark else emotionPalette.surfaceVariantLight,
        animationSpec = animSpec,
        label = "surfaceVariantColor"
    )
    val animatedOutline by animateColorAsState(
        targetValue = if (darkTheme) emotionPalette.outlineDark else emotionPalette.outlineLight,
        animationSpec = animSpec,
        label = "outlineColor"
    )
    val animatedLeafTint by animateColorAsState(
        targetValue = if (darkTheme) emotionPalette.leafTintDark else emotionPalette.leafTintLight,
        animationSpec = animSpec,
        label = "leafTintColor"
    )

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = animatedPrimary,
            onPrimary = Color(0xFF140F1C),
            primaryContainer = animatedPrimaryContainer,
            onPrimaryContainer = DarkInk,
            secondary = BhindlaPastelPink,
            onSecondary = Color(0xFF3E1025),
            secondaryContainer = Color(0xFF47203A),
            onSecondaryContainer = Color(0xFFFFD8E9),
            tertiary = BhindlaSoftGreen,
            onTertiary = Color(0xFF0A3826),
            tertiaryContainer = Color(0xFF173D30),
            onTertiaryContainer = Color(0xFFD5F7E6),
            background = animatedBgMid,
            onBackground = DarkInk,
            surface = animatedSurface,
            onSurface = DarkInk,
            surfaceVariant = animatedSurfaceVariant,
            onSurfaceVariant = DarkInkSecondary,
            outline = animatedOutline,
            error = Color(0xFFFF8A80),
            onError = Color(0xFF4A0A0A)
        )
    } else {
        lightColorScheme(
            primary = animatedPrimary,
            onPrimary = emotionPalette.onPrimary,
            primaryContainer = animatedPrimaryContainer,
            onPrimaryContainer = LightInk,
            secondary = BhindlaRoseAccent,
            onSecondary = Color.White,
            secondaryContainer = BhindlaPastelPink,
            onSecondaryContainer = Color(0xFF4A102A),
            tertiary = BhindlaMintAccent,
            onTertiary = Color.White,
            tertiaryContainer = BhindlaSoftGreen,
            onTertiaryContainer = Color(0xFF0A3B27),
            background = animatedBgMid,
            onBackground = LightInk,
            surface = animatedSurface,
            onSurface = LightInk,
            surfaceVariant = animatedSurfaceVariant,
            onSurfaceVariant = LightInkSecondary,
            outline = animatedOutline,
            error = Color(0xFFC81E1E),
            onError = Color.White
        )
    }

    val moodColors = BhindlaMoodColors(
        emotionKey = activeEmotion.uppercase(),
        isDark = darkTheme,
        gradientTop = animatedBgTop,
        gradientMid = animatedBgMid,
        gradientBottom = animatedBgBottom,
        accentDeep = animatedPrimary,
        accentSoft = animatedPrimaryContainer,
        cardGlass = animatedSurface.copy(alpha = if (darkTheme) 0.94f else 0.93f),
        leafTint = animatedLeafTint
    )

    CompositionLocalProvider(
        LocalBhindlaMoodColors provides moodColors,
        LocalBhindlaMoodOptions provides moodOptions
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = bhindlaTypography(isHindi = language == "hi"),
            shapes = BhindlaShapes,
            content = content
        )
    }
}
