package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.AppFontOption
import com.example.data.model.AppLanguage
import com.example.data.model.ReadingTheme
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor

private val ColorTokenHighest = Color(0xFF25304A)

object LuxuryTokens {
    val goldCtaBrush: Brush
        @Composable get() {
            val colors = MaterialTheme.colorScheme
            return remember(colors.primary, colors.secondary) {
                Brush.linearGradient(
                    colors = listOf(
                        colors.primary,
                        colors.primary.copy(alpha = 0.86f),
                        colors.secondary.copy(alpha = 0.65f)
                    )
                )
            }
        }

    val subtleBorderBrush: Brush
        @Composable get() {
            val colors = MaterialTheme.colorScheme
            return remember(colors.primary, colors.outlineVariant, colors.secondary) {
                Brush.linearGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = 0.42f),
                        colors.outlineVariant.copy(alpha = 0.65f),
                        colors.secondary.copy(alpha = 0.25f)
                    )
                )
            }
        }

    val ambientBackdropBrush: Brush
        @Composable get() {
            val colors = MaterialTheme.colorScheme
            return remember(colors.primary, colors.background, colors.secondary) {
                Brush.verticalGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = 0.06f),
                        colors.background,
                        colors.secondary.copy(alpha = 0.04f)
                    )
                )
            }
        }
}

private val MulakhisDarkScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = AmberOnPrimary,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberOnContainer,
    secondary = TealSecondary,
    onSecondary = TealOnSecondary,
    secondaryContainer = TealContainer,
    onSecondaryContainer = TealOnContainer,
    tertiary = CoralTertiary,
    onTertiary = ObsidianCanvas,
    tertiaryContainer = CoralContainer,
    onTertiaryContainer = CoralOnContainer,
    background = ObsidianCanvas,
    onBackground = InkPrimary,
    surface = MidnightSurface,
    onSurface = InkPrimary,
    surfaceVariant = ElevatedCard,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = ElevatedCard,
    surfaceContainerHigh = ElevatedCardHigh,
    surfaceContainerHighest = ColorTokenHighest,
    outline = SubtleOutline,
    outlineVariant = SubtleOutlineVariant,
    error = CoralTertiary,
    onError = ObsidianCanvas,
    errorContainer = CoralContainer,
    onErrorContainer = CoralOnContainer
)

private val MulakhisAmoledScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = AmberOnPrimary,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberOnContainer,
    secondary = TealSecondary,
    onSecondary = TealOnSecondary,
    secondaryContainer = TealContainer,
    onSecondaryContainer = TealOnContainer,
    tertiary = CoralTertiary,
    onTertiary = AmoledCanvas,
    tertiaryContainer = CoralContainer,
    onTertiaryContainer = CoralOnContainer,
    background = AmoledCanvas,
    onBackground = AmoledInkPrimary,
    surface = AmoledSurface,
    onSurface = AmoledInkPrimary,
    surfaceVariant = AmoledCard,
    onSurfaceVariant = AmoledInkSecondary,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = AmoledCanvas,
    surfaceContainerLow = AmoledSurface,
    surfaceContainer = AmoledCard,
    surfaceContainerHigh = AmoledCardHigh,
    surfaceContainerHighest = AmoledCardHighest,
    outline = AmoledOutline,
    outlineVariant = AmoledOutlineVariant,
    error = CoralTertiary,
    onError = AmoledCanvas,
    errorContainer = CoralContainer,
    onErrorContainer = CoralOnContainer
)

private val MulakhisSepiaScheme = lightColorScheme(
    primary = SepiaPrimary,
    onPrimary = Color(0xFFFFFAF0),
    primaryContainer = SepiaPrimaryContainer,
    onPrimaryContainer = SepiaInkPrimary,
    secondary = SepiaSecondary,
    onSecondary = Color(0xFFF3FAF7),
    secondaryContainer = SepiaSecondaryContainer,
    onSecondaryContainer = Color(0xFF0E392F),
    tertiary = SepiaError,
    onTertiary = Color.White,
    tertiaryContainer = SepiaErrorContainer,
    onTertiaryContainer = Color(0xFF5D1D14),
    background = SepiaCanvas,
    onBackground = SepiaInkPrimary,
    surface = SepiaSurface,
    onSurface = SepiaInkPrimary,
    surfaceVariant = SepiaCardHigh,
    onSurfaceVariant = SepiaInkSecondary,
    surfaceContainerLowest = SepiaCard,
    surfaceContainerLow = SepiaSurface,
    surfaceContainer = SepiaCard,
    surfaceContainerHigh = SepiaCardHigh,
    surfaceContainerHighest = SepiaCardHighest,
    outline = SepiaOutline,
    outlineVariant = SepiaOutlineVariant,
    error = SepiaError,
    onError = Color.White,
    errorContainer = SepiaErrorContainer,
    onErrorContainer = Color(0xFF5D1D14)
)

private val MulakhisLightScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = Color(0xFF472800),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = Color(0xFF063D2F),
    tertiary = LightError,
    onTertiary = Color.White,
    tertiaryContainer = LightErrorContainer,
    onTertiaryContainer = Color(0xFF60140A),
    background = LightCanvas,
    onBackground = LightInkPrimary,
    surface = LightSurface,
    onSurface = LightInkPrimary,
    surfaceVariant = LightCardHigh,
    onSurfaceVariant = LightInkSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = Color(0xFFF9FAFC),
    surfaceContainer = LightCard,
    surfaceContainerHigh = LightCardHigh,
    surfaceContainerHighest = LightCardHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF60140A)
)

val MulakhisShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MulakhisTheme(
    language: AppLanguage = AppLanguage.AR,
    readingTheme: ReadingTheme = ReadingTheme.DARK,
    fontOption: AppFontOption = AppFontOption.IBM_PLEX_ARABIC,
    appFontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val direction = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val strings = remember(language) { stringsFor(language) }
    val activeTypography = remember(language, fontOption, appFontScale) {
        buildScaledTypography(fontOption = fontOption, language = language, fontScale = appFontScale)
    }
    val colorScheme = when (readingTheme) {
        ReadingTheme.DARK -> MulakhisDarkScheme
        ReadingTheme.AMOLED -> MulakhisAmoledScheme
        ReadingTheme.SEPIA -> MulakhisSepiaScheme
        ReadingTheme.LIGHT -> MulakhisLightScheme
    }
    CompositionLocalProvider(
        LocalLayoutDirection provides direction,
        LocalAppLanguage provides language,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = activeTypography,
            shapes = MulakhisShapes,
            content = content
        )
    }
}
