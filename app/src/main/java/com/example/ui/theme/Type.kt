package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppFontOption
import com.example.data.model.AppLanguage

private fun singleStaticFamily(resId: Int): FontFamily = FontFamily(
    Font(resId, FontWeight.Normal),
    Font(resId, FontWeight.Medium),
    Font(resId, FontWeight.SemiBold),
    Font(resId, FontWeight.Bold)
)

// Arabic + Latin bundled Google Fonts (8 families, initialized lazily on demand)
val IbmPlexArabicFontFamily by lazy { singleStaticFamily(R.font.ibm_plex_sans_arabic) }
val CairoFontFamily by lazy { singleStaticFamily(R.font.cairo) }
val AmiriFontFamily by lazy { singleStaticFamily(R.font.amiri) }
val TajawalFontFamily by lazy { singleStaticFamily(R.font.tajawal) }
val AlmaraiFontFamily by lazy { singleStaticFamily(R.font.almarai) }
val NotoKufiArabicFontFamily by lazy { singleStaticFamily(R.font.noto_kufi_arabic) }
val ReadexProFontFamily by lazy { singleStaticFamily(R.font.readex_pro) }
val ChangaFontFamily by lazy { singleStaticFamily(R.font.changa) }

// Latin Display, Serif, Modern & Monospace bundled Google Fonts (6 families, initialized lazily)
val PlayfairDisplayFontFamily by lazy { singleStaticFamily(R.font.playfair_display) }
val MerriweatherFontFamily by lazy { singleStaticFamily(R.font.merriweather) }
val NotoSerifFontFamily by lazy { singleStaticFamily(R.font.noto_serif) }
val OutfitFontFamily by lazy { singleStaticFamily(R.font.outfit) }
val SpaceGroteskFontFamily by lazy { singleStaticFamily(R.font.space_grotesk) }
val JetBrainsMonoFontFamily by lazy { singleStaticFamily(R.font.jetbrains_mono) }

// Authentic Coptic bundled Google Font (1 family, initialized lazily)
val CopticFontFamily by lazy { singleStaticFamily(R.font.noto_sans_coptic) }

/**
 * Returns the exact typeface for preview swatches so users see each font authentically.
 */
fun resolveDirectFontFamily(option: AppFontOption): FontFamily = when (option) {
    AppFontOption.IBM_PLEX_ARABIC -> IbmPlexArabicFontFamily
    AppFontOption.CAIRO -> CairoFontFamily
    AppFontOption.AMIRI -> AmiriFontFamily
    AppFontOption.TAJAWAL -> TajawalFontFamily
    AppFontOption.ALMARAI -> AlmaraiFontFamily
    AppFontOption.NOTO_KUFI_ARABIC -> NotoKufiArabicFontFamily
    AppFontOption.READEX_PRO -> ReadexProFontFamily
    AppFontOption.CHANGA -> ChangaFontFamily
    AppFontOption.PLAYFAIR_DISPLAY -> PlayfairDisplayFontFamily
    AppFontOption.MERRIWEATHER -> MerriweatherFontFamily
    AppFontOption.NOTO_SERIF -> NotoSerifFontFamily
    AppFontOption.OUTFIT -> OutfitFontFamily
    AppFontOption.SPACE_GROTESK -> SpaceGroteskFontFamily
    AppFontOption.JETBRAINS_MONO -> JetBrainsMonoFontFamily
    AppFontOption.NOTO_SANS_COPTIC -> CopticFontFamily
}

/**
 * Resolves the active font while guaranteeing Coptic glyphs render sharply when Coptic UI is active.
 */
fun resolveFontFamily(option: AppFontOption, language: AppLanguage): FontFamily {
    if (language == AppLanguage.COP) return CopticFontFamily
    return resolveDirectFontFamily(option)
}

fun buildScaledTypography(
    fontOption: AppFontOption,
    language: AppLanguage,
    fontScale: Float = 1.0f
): Typography {
    val s = fontScale.coerceIn(0.85f, 1.40f)
    val bodyFamily = resolveFontFamily(fontOption, language)
    val headingFamily = when {
        language == AppLanguage.COP -> CopticFontFamily
        fontOption == AppFontOption.IBM_PLEX_ARABIC -> CairoFontFamily
        else -> bodyFamily
    }
    return buildTypography(headingFamily, bodyFamily, s)
}

private fun buildTypography(
    heading: FontFamily,
    body: FontFamily,
    scale: Float = 1.0f
) = Typography(
    displaySmall = TextStyle(
        fontFamily = heading,
        fontWeight = FontWeight.Bold,
        fontSize = (28f * scale).sp,
        lineHeight = (36f * scale).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = heading,
        fontWeight = FontWeight.Bold,
        fontSize = (23f * scale).sp,
        lineHeight = (31f * scale).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = heading,
        fontWeight = FontWeight.SemiBold,
        fontSize = (19f * scale).sp,
        lineHeight = (27f * scale).sp
    ),
    titleLarge = TextStyle(
        fontFamily = heading,
        fontWeight = FontWeight.Bold,
        fontSize = (18f * scale).sp,
        lineHeight = (25f * scale).sp
    ),
    titleMedium = TextStyle(
        fontFamily = heading,
        fontWeight = FontWeight.SemiBold,
        fontSize = (15.5f * scale).sp,
        lineHeight = (22f * scale).sp
    ),
    titleSmall = TextStyle(
        fontFamily = heading,
        fontWeight = FontWeight.Medium,
        fontSize = (13.5f * scale).sp,
        lineHeight = (20f * scale).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = body,
        fontWeight = FontWeight.Normal,
        fontSize = (15.5f * scale).sp,
        lineHeight = (25f * scale).sp
    ),
    bodyMedium = TextStyle(
        fontFamily = body,
        fontWeight = FontWeight.Normal,
        fontSize = (14f * scale).sp,
        lineHeight = (22f * scale).sp
    ),
    bodySmall = TextStyle(
        fontFamily = body,
        fontWeight = FontWeight.Normal,
        fontSize = (12f * scale).sp,
        lineHeight = (18f * scale).sp
    ),
    labelLarge = TextStyle(
        fontFamily = heading,
        fontWeight = FontWeight.SemiBold,
        fontSize = (14f * scale).sp,
        lineHeight = (19f * scale).sp
    ),
    labelMedium = TextStyle(
        fontFamily = body,
        fontWeight = FontWeight.Medium,
        fontSize = (12f * scale).sp,
        lineHeight = (16f * scale).sp
    ),
    labelSmall = TextStyle(
        fontFamily = body,
        fontWeight = FontWeight.Medium,
        fontSize = (11f * scale).sp,
        lineHeight = (15f * scale).sp
    )
)

val MulakhisTypography = buildTypography(CairoFontFamily, IbmPlexArabicFontFamily, 1.0f)

val CopticTypography = buildTypography(CopticFontFamily, CopticFontFamily, 1.0f)
