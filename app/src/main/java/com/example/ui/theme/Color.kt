package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Bhindla Brand Palette (Matching the Pastel Lavender / Purple / Pink / Sky / Mint Aesthetic)
val BhindlaPurple = Color(0xFF6B3FA0)
val BhindlaDeepPurple = Color(0xFF4B287A)
val BhindlaLavender = Color(0xFFEDE4FF)
val BhindlaLavenderSoft = Color(0xFFF7F2FF)
val BhindlaPastelPink = Color(0xFFFFD8E8)
val BhindlaRoseAccent = Color(0xFFE94B8B)
val BhindlaLightBlue = Color(0xFFD9EEFF)
val BhindlaSkyAccent = Color(0xFF2B8CE6)
val BhindlaSoftGreen = Color(0xFFDDF7D6)
val BhindlaMintAccent = Color(0xFF22A06B)
val BhindlaWarmCream = Color(0xFFFFF4DC)
val BhindlaAmberAccent = Color(0xFFD97706)
val BhindlaPeachCard = Color(0xFFFFE5CC)
val BhindlaYellowCard = Color(0xFFFFF3C4)
val BhindlaLilacCard = Color(0xFFF0E4FF)

// High-Contrast Guaranteed Ink Tokens
val LightInk = Color(0xFF1B1429)
val LightInkSecondary = Color(0xFF4C4363)
val DarkInk = Color(0xFFF6F4FC)
val DarkInkSecondary = Color(0xFFCBC4DB)

// Period Tracker Calendar Semantic Highlight Tokens (Red = Period, Pink = Ovulation, Yellow = Estimated)
val PeriodDayRed = Color(0xFFDC2626)              // Vivid crimson red (4.83:1 vs white)
val PeriodDayRedSoft = Color(0xFFFEE2E2)          // Soft red badge background
val OvulationDayPink = Color(0xFFF472B6)          // Bright unmistakable pink (6.78:1 vs LightInk)
val OvulationPeakPink = Color(0xFFDB2777)         // Deep pink accent border for peak ovulation day
val EstimatedDayYellow = Color(0xFFFACC15)        // Vivid warm yellow (12.5:1 vs LightInk)
val EstimatedDayYellowBorder = Color(0xFFCA8A04)  // Crisp amber-yellow ring for visibility on light surfaces
val EstimatedDayYellowSoft = Color(0xFFFEF9C3)    // Soft warm yellow card surface for estimated summary

// Complete Per-Mood Dynamic Theme Palette (Guarantees >= 4.5:1 text contrast on EVERY mood)
data class EmotionPalette(
    val primary: Color,            // Deep saturated color for light mode buttons/accents (white text >= 4.5:1)
    val primaryDark: Color,        // Luminous pastel color for dark mode buttons/accents (dark text >= 8:1)
    val containerLight: Color,     // Soft pastel container / tile fill
    val containerDark: Color,      // Deep tinted container for dark mode
    val bgTopLight: Color,         // Top of screen mood gradient (light)
    val bgMidLight: Color,         // Middle of screen mood gradient (light)
    val bgBottomLight: Color,      // Bottom of screen mood gradient (light)
    val bgTopDark: Color,          // Top of screen mood gradient (dark)
    val bgBottomDark: Color,       // Bottom of screen mood gradient (dark)
    val surfaceLight: Color,       // Card surface (light)
    val surfaceDark: Color,        // Card surface (dark)
    val surfaceVariantLight: Color,
    val surfaceVariantDark: Color,
    val outlineLight: Color,
    val outlineDark: Color,
    val leafTintLight: Color,      // Subtle decorative botanical leaf accent
    val leafTintDark: Color,
    val onPrimary: Color = Color.White
)

fun emotionPaletteFor(emotionKey: String): EmotionPalette = when (emotionKey.uppercase()) {
    "HAPPY" -> EmotionPalette(
        primary = Color(0xFF4B5563),          // Rich charcoal grey (7.56:1 vs white)
        primaryDark = Color(0xFFD1D5DB),
        containerLight = Color(0xFFD1D5DB),
        containerDark = Color(0xFF374151),
        bgTopLight = Color(0xFFBFC4CC),       // Clean Unmistakable Grey (moved from Naraj!)
        bgMidLight = Color(0xFFDCE0E5),
        bgBottomLight = Color(0xFFB3B8C2),
        bgTopDark = Color(0xFF1F2227),
        bgBottomDark = Color(0xFF14161A),
        surfaceLight = Color(0xFFF3F4F6),
        surfaceDark = Color(0xFF282C33),
        surfaceVariantLight = Color(0xFFE5E7EB),
        surfaceVariantDark = Color(0xFF363B45),
        outlineLight = Color(0xFF6B7280),
        outlineDark = Color(0xFF6B7280),
        leafTintLight = Color(0xFF4B5563),
        leafTintDark = Color(0xFF9CA3AF)
    )
    "SAD" -> EmotionPalette(
        primary = Color(0xFF1D4ED8),          // Deep serene cobalt blue (6.7:1 vs white)
        primaryDark = Color(0xFF93C5FD),
        containerLight = Color(0xFFBFDBFE),
        containerDark = Color(0xFF1D3B70),
        bgTopLight = Color(0xFF8CC5FF),       // Vivid Sky / Ocean Blue!
        bgMidLight = Color(0xFFC7E2FF),
        bgBottomLight = Color(0xFF7AB8FF),
        bgTopDark = Color(0xFF0E2042),
        bgBottomDark = Color(0xFF09142B),
        surfaceLight = Color(0xFFF0F7FF),
        surfaceDark = Color(0xFF142B54),
        surfaceVariantLight = Color(0xFFD4E8FF),
        surfaceVariantDark = Color(0xFF1F3B6E),
        outlineLight = Color(0xFF3B82F6),
        outlineDark = Color(0xFF4873B8),
        leafTintLight = Color(0xFF2563EB),
        leafTintDark = Color(0xFF60A5FA)
    )
    "ANGRY" -> EmotionPalette(
        primary = Color(0xFFB91C1C),          // Bold crimson red (6.47:1 vs white)
        primaryDark = Color(0xFFFCA5A5),
        containerLight = Color(0xFFFECACA),
        containerDark = Color(0xFF631919),
        bgTopLight = Color(0xFFFF8A8A),       // Vivid Crimson Red!
        bgMidLight = Color(0xFFFFC2C2),
        bgBottomLight = Color(0xFFFF7A7A),
        bgTopDark = Color(0xFF380E0E),
        bgBottomDark = Color(0xFF240808),
        surfaceLight = Color(0xFFFFF0F0),
        surfaceDark = Color(0xFF451414),
        surfaceVariantLight = Color(0xFFFFD4D4),
        surfaceVariantDark = Color(0xFF5C1C1C),
        outlineLight = Color(0xFFEF4444),
        outlineDark = Color(0xFF993838),
        leafTintLight = Color(0xFFDC2626),
        leafTintDark = Color(0xFFF87171)
    )
    "NARAJ", "NORMAL" -> EmotionPalette(
        primary = Color(0xFFC23B2B),          // Rich coral-terracotta (5.4:1 vs white)
        primaryDark = Color(0xFFFFA08E),
        containerLight = Color(0xFFFFCFC6),
        containerDark = Color(0xFF5E2018),
        bgTopLight = Color(0xFFFF8F7A),       // Vivid Coral!
        bgMidLight = Color(0xFFFFC8BD),
        bgBottomLight = Color(0xFFFF7E67),
        bgTopDark = Color(0xFF36140F),
        bgBottomDark = Color(0xFF230C08),
        surfaceLight = Color(0xFFFFF3F0),
        surfaceDark = Color(0xFF421A13),
        surfaceVariantLight = Color(0xFFFFDDD6),
        surfaceVariantDark = Color(0xFF57241B),
        outlineLight = Color(0xFFFF6B57),
        outlineDark = Color(0xFF9C4134),
        leafTintLight = Color(0xFFE04D3A),
        leafTintDark = Color(0xFFFF8A75)
    )
    "STRESSED" -> EmotionPalette(
        primary = Color(0xFFC2410C),          // Deep warm orange-terracotta (5.18:1 vs white)
        primaryDark = Color(0xFFFDBA74),
        containerLight = Color(0xFFFED7AA),
        containerDark = Color(0xFF612E12),
        bgTopLight = Color(0xFFFFB26B),       // Vivid Warm Orange!
        bgMidLight = Color(0xFFFFDBB5),
        bgBottomLight = Color(0xFFFFA552),
        bgTopDark = Color(0xFF361909),
        bgBottomDark = Color(0xFF241005),
        surfaceLight = Color(0xFFFFF5EB),
        surfaceDark = Color(0xFF45210E),
        surfaceVariantLight = Color(0xFFFFE2C4),
        surfaceVariantDark = Color(0xFF592D14),
        outlineLight = Color(0xFFF97316),
        outlineDark = Color(0xFF945128),
        leafTintLight = Color(0xFFEA580C),
        leafTintDark = Color(0xFFFB923C)
    )
    "TIRED" -> EmotionPalette(
        primary = Color(0xFF6D28D9),          // Twilight calm violet (7.12:1 vs white)
        primaryDark = Color(0xFFC4B5FD),
        containerLight = Color(0xFFDDD6FE),
        containerDark = Color(0xFF3E2670),
        bgTopLight = Color(0xFFBFA8FF),       // Vivid Twilight Purple!
        bgMidLight = Color(0xFFDFD2FF),
        bgBottomLight = Color(0xFFB094FF),
        bgTopDark = Color(0xFF21143D),
        bgBottomDark = Color(0xFF150C29),
        surfaceLight = Color(0xFFF6F2FF),
        surfaceDark = Color(0xFF2B1B4F),
        surfaceVariantLight = Color(0xFFE5DBFF),
        surfaceVariantDark = Color(0xFF3A2666),
        outlineLight = Color(0xFF8B5CF6),
        outlineDark = Color(0xFF694EA8),
        leafTintLight = Color(0xFF7C3AED),
        leafTintDark = Color(0xFFA78BFA)
    )
    "EXCITED" -> EmotionPalette(
        primary = Color(0xFFBE185D),          // Vivid magenta pink (6.13:1 vs white)
        primaryDark = Color(0xFFF9A8D4),
        containerLight = Color(0xFFFBCFE8),
        containerDark = Color(0xFF661E49),
        bgTopLight = Color(0xFFFF9BD2),       // Vivid Vibrant Pink!
        bgMidLight = Color(0xFFFFCEE9),
        bgBottomLight = Color(0xFFFF87C8),
        bgTopDark = Color(0xFF381028),
        bgBottomDark = Color(0xFF24091A),
        surfaceLight = Color(0xFFFFF0F8),
        surfaceDark = Color(0xFF471633),
        surfaceVariantLight = Color(0xFFFFD8ED),
        surfaceVariantDark = Color(0xFF5E1F44),
        outlineLight = Color(0xFFEC4899),
        outlineDark = Color(0xFF9E3B74),
        leafTintLight = Color(0xFFDB2777),
        leafTintDark = Color(0xFFF472B6)
    )
    "LONELY" -> EmotionPalette(
        primary = Color(0xFF4338CA),          // Deep indigo periwinkle (8.21:1 vs white)
        primaryDark = Color(0xFFA5B4FC),
        containerLight = Color(0xFFC7D2FE),
        containerDark = Color(0xFF282E73),
        bgTopLight = Color(0xFF9EAFFF),       // Vivid Periwinkle Indigo!
        bgMidLight = Color(0xFFD1DBFF),
        bgBottomLight = Color(0xFF8C9FFF),
        bgTopDark = Color(0xFF141840),
        bgBottomDark = Color(0xFF0C0F2B),
        surfaceLight = Color(0xFFF2F4FF),
        surfaceDark = Color(0xFF1C2152),
        surfaceVariantLight = Color(0xFFDCE2FF),
        surfaceVariantDark = Color(0xFF282F6E),
        outlineLight = Color(0xFF6366F1),
        outlineDark = Color(0xFF5159A8),
        leafTintLight = Color(0xFF4F46E5),
        leafTintDark = Color(0xFF818CF8)
    )
    "LOVED" -> EmotionPalette(
        primary = Color(0xFFBE123C),          // Deep ruby rose (6.32:1 vs white)
        primaryDark = Color(0xFFFDA4AF),
        containerLight = Color(0xFFFECDD3),
        containerDark = Color(0xFF661C30),
        bgTopLight = Color(0xFFFF99A8),       // Vivid Romantic Rose!
        bgMidLight = Color(0xFFFFCDD5),
        bgBottomLight = Color(0xFFFF8598),
        bgTopDark = Color(0xFF38101A),
        bgBottomDark = Color(0xFF240910),
        surfaceLight = Color(0xFFFFF0F3),
        surfaceDark = Color(0xFF471522),
        surfaceVariantLight = Color(0xFFFFD6DD),
        surfaceVariantDark = Color(0xFF5E1D2E),
        outlineLight = Color(0xFFF43F5E),
        outlineDark = Color(0xFF9E3852),
        leafTintLight = Color(0xFFE11D48),
        leafTintDark = Color(0xFFFB7185)
    )
    "RELAXED" -> EmotionPalette(
        primary = Color(0xFF047857),          // Rich soothing emerald green (5.48:1 vs white)
        primaryDark = Color(0xFF6EE7B7),
        containerLight = Color(0xFFA7F3D0),
        containerDark = Color(0xFF17523E),
        bgTopLight = Color(0xFF7CE8B2),       // Vivid Mint Green!
        bgMidLight = Color(0xFFC2F7DC),
        bgBottomLight = Color(0xFF67E0A3),
        bgTopDark = Color(0xFF0B2E22),
        bgBottomDark = Color(0xFF071E16),
        surfaceLight = Color(0xFFEFFDF5),
        surfaceDark = Color(0xFF113B2C),
        surfaceVariantLight = Color(0xFFCCF5E0),
        surfaceVariantDark = Color(0xFF194F3C),
        outlineLight = Color(0xFF10B981),
        outlineDark = Color(0xFF348569),
        leafTintLight = Color(0xFF059669),
        leafTintDark = Color(0xFF34D399)
    )
    else -> EmotionPalette(
        // DEFAULT: Signature Bhindla Soft Lavender & Royal Purple (matches mockup!)
        primary = BhindlaPurple,              // #6B3FA0 (6.95:1 vs white)
        primaryDark = Color(0xFFC4B5FD),
        containerLight = BhindlaLavender,
        containerDark = Color(0xFF33205C),
        bgTopLight = Color(0xFFE9D8FF),
        bgMidLight = Color(0xFFF8F3FF),
        bgBottomLight = Color(0xFFE2D0FF),
        bgTopDark = Color(0xFF161026),
        bgBottomDark = Color(0xFF0F0B1B),
        surfaceLight = Color(0xFFFFFFFF),
        surfaceDark = Color(0xFF201933),
        surfaceVariantLight = Color(0xFFF1E8FF),
        surfaceVariantDark = Color(0xFF2D2447),
        outlineLight = Color(0xFFD4C2F2),
        outlineDark = Color(0xFF4E3F75),
        leafTintLight = Color(0xFF7E57C2),
        leafTintDark = Color(0xFFB39DDB)
    )
}
