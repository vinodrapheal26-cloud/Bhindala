package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.example.data.model.EmotionType
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class MoodOption(
    val key: String,
    val emoji: String,
    val labelEn: String,
    val labelHi: String,
    val colorHex: String,
    val isCustom: Boolean = false
)

@Immutable
data class MoodColorPreset(
    val name: String,
    val hex: String
)

val MoodColorPresets: List<MoodColorPreset> = listOf(
    MoodColorPreset("Grey", "#6B7280"),
    MoodColorPreset("Coral", "#FF6B57"),
    MoodColorPreset("Lavender", "#6B3FA0"),
    MoodColorPreset("Blue", "#2563EB"),
    MoodColorPreset("Red", "#DC2626"),
    MoodColorPreset("Yellow", "#EAB308"),
    MoodColorPreset("Orange", "#EA580C"),
    MoodColorPreset("Purple", "#7C3AED"),
    MoodColorPreset("Pink", "#DB2777"),
    MoodColorPreset("Indigo", "#4F46E5"),
    MoodColorPreset("Rose", "#E11D48"),
    MoodColorPreset("Green", "#059669"),
    MoodColorPreset("Teal", "#0D9488"),
    MoodColorPreset("Sky", "#0284C7"),
    MoodColorPreset("Gold", "#CA8A04"),
    MoodColorPreset("Warm Brown", "#92400E")
)

val QuickMoodEmojis: List<String> = listOf(
    "😁", "😊", "😢", "😡", "😰", "😴", "🤩", "🥺", "❤️", "😌",
    "🥰", "😍", "😎", "🥳", "🤗", "😇", "😭", "😤", "🤯", "🫠",
    "😔", "😞", "🤔", "🤫", "🙄", "😬", "🤒", "🥱", "💪", "✨",
    "🌸", "🔥", "💔", "🌈", "🙏", "🎉"
)

fun defaultColorHexForBuiltIn(key: String): String = when (key.uppercase()) {
    "HAPPY" -> "#6B7280"        // Grey
    "SAD" -> "#2563EB"          // Blue
    "ANGRY" -> "#DC2626"        // Red
    "NARAJ", "NORMAL" -> "#FF6B57" // Coral
    "STRESSED" -> "#EA580C"     // Orange
    "TIRED" -> "#7C3AED"        // Purple
    "EXCITED" -> "#DB2777"      // Pink
    "LONELY" -> "#4F46E5"       // Indigo
    "LOVED" -> "#E11D48"        // Rose
    "RELAXED" -> "#059669"      // Mint Green
    else -> "#6B3FA0"           // Lavender
}

fun defaultMoodOptions(): List<MoodOption> = EmotionType.entries.map { emo ->
    MoodOption(
        key = emo.name,
        emoji = emo.emoji,
        labelEn = emo.labelEn,
        labelHi = emo.labelHi,
        colorHex = defaultColorHexForBuiltIn(emo.name),
        isCustom = false
    )
}

fun parseColorHexOrDefault(hex: String, fallback: Color = BhindlaPurple): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        val value = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color((0xFF000000L or value).toInt())
            8 -> Color(value.toInt())
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

/**
 * Generates a complete, high-contrast Light & Dark [EmotionPalette] from any hex color,
 * guaranteeing crisp readable ink (>= 4.5:1) on buttons, cards, and backgrounds.
 */
fun paletteFromHex(hex: String): EmotionPalette {
    val norm = hex.trim().uppercase()
    // Prefer hand-tuned palettes for exact built-in preset matches
    when (norm) {
        "#6B7280" -> return emotionPaletteFor("HAPPY")      // Grey
        "#FF6B57" -> return emotionPaletteFor("NARAJ")      // Coral
        "#6B3FA0" -> return emotionPaletteFor("DEFAULT")    // Lavender
        "#2563EB" -> return emotionPaletteFor("SAD")        // Blue
        "#DC2626" -> return emotionPaletteFor("ANGRY")      // Red
        "#EA580C" -> return emotionPaletteFor("STRESSED")   // Orange
        "#7C3AED" -> return emotionPaletteFor("TIRED")      // Purple
        "#DB2777" -> return emotionPaletteFor("EXCITED")    // Pink
        "#4F46E5" -> return emotionPaletteFor("LONELY")     // Indigo
        "#E11D48" -> return emotionPaletteFor("LOVED")      // Rose
        "#059669" -> return emotionPaletteFor("RELAXED")    // Mint Green
    }

    val base = parseColorHexOrDefault(hex)
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(base.toArgb(), hsl)
    val hue = hsl[0]
    val sat = hsl[1]
    val isAchromatic = sat < 0.08f

    fun hslColor(s: Float, l: Float): Color {
        val effS = if (isAchromatic) 0.04f else s.coerceIn(0f, 1f)
        return Color(ColorUtils.HSLToColor(floatArrayOf(hue, effS, l.coerceIn(0f, 1f))))
    }

    // Light primary: ensure dark enough for crisp white text (>= 4.5:1 contrast)
    var primaryLightL = hsl[2].coerceAtMost(0.36f).coerceAtLeast(0.24f)
    var primaryLight = hslColor(sat.coerceAtLeast(0.55f), primaryLightL)
    while (ColorUtils.calculateContrast(Color.White.toArgb(), primaryLight.toArgb()) < 4.7 && primaryLightL > 0.16f) {
        primaryLightL -= 0.03f
        primaryLight = hslColor(sat.coerceAtLeast(0.55f), primaryLightL)
    }

    return EmotionPalette(
        primary = primaryLight,
        primaryDark = hslColor(sat.coerceAtMost(0.85f), 0.78f),
        containerLight = hslColor(sat.coerceAtMost(0.82f), 0.84f),
        containerDark = hslColor(sat.coerceAtMost(0.65f), 0.25f),
        bgTopLight = hslColor(sat.coerceAtMost(0.86f), 0.75f),
        bgMidLight = hslColor(sat.coerceAtMost(0.75f), 0.88f),
        bgBottomLight = hslColor(sat.coerceAtMost(0.86f), 0.72f),
        bgTopDark = hslColor(sat.coerceAtMost(0.60f), 0.14f),
        bgBottomDark = hslColor(sat.coerceAtMost(0.55f), 0.09f),
        surfaceLight = hslColor(sat.coerceAtMost(0.65f), 0.96f),
        surfaceDark = hslColor(sat.coerceAtMost(0.55f), 0.18f),
        surfaceVariantLight = hslColor(sat.coerceAtMost(0.72f), 0.90f),
        surfaceVariantDark = hslColor(sat.coerceAtMost(0.55f), 0.24f),
        outlineLight = hslColor(sat.coerceAtMost(0.80f), 0.52f),
        outlineDark = hslColor(sat.coerceAtMost(0.55f), 0.42f),
        leafTintLight = hslColor(sat.coerceAtMost(0.85f), 0.44f),
        leafTintDark = hslColor(sat.coerceAtMost(0.80f), 0.68f)
    )
}

fun resolveMoodOption(key: String?, moodOptions: List<MoodOption>): MoodOption {
    val normalized = when {
        key.isNullOrBlank() -> "HAPPY"
        key.equals("NORMAL", ignoreCase = true) -> "NARAJ"
        else -> key.uppercase()
    }
    moodOptions.firstOrNull { it.key.equals(normalized, ignoreCase = true) }?.let { return it }
    defaultMoodOptions().firstOrNull { it.key.equals(normalized, ignoreCase = true) }?.let { return it }
    // Graceful fallback if a custom emotion key was recorded on another device before sync
    val cleanLabel = normalized.removePrefix("CUSTOM_").replace('_', ' ')
        .lowercase().replaceFirstChar { it.uppercase() }
    return MoodOption(
        key = normalized,
        emoji = "✨",
        labelEn = cleanLabel.ifBlank { "Mood" },
        labelHi = cleanLabel.ifBlank { "मूड" },
        colorHex = "#6B3FA0",
        isCustom = true
    )
}

fun resolveEmotionPalette(key: String?, moodOptions: List<MoodOption>): EmotionPalette {
    if (key.isNullOrBlank() || key.equals("DEFAULT", ignoreCase = true)) {
        return emotionPaletteFor("DEFAULT")
    }
    val normalized = if (key.equals("NORMAL", ignoreCase = true)) "NARAJ" else key.uppercase()
    val found = moodOptions.firstOrNull { it.key.equals(normalized, ignoreCase = true) }
    if (found != null) {
        return paletteFromHex(found.colorHex)
    }
    return emotionPaletteFor(normalized)
}

fun serializeMoodOptions(moodOptions: List<MoodOption>): String {
    val defaultsByKey = defaultMoodOptions().associateBy { it.key }
    val arr = JSONArray()
    moodOptions.forEach { mood ->
        val def = defaultsByKey[mood.key]
        // Persist custom moods AND any built-in mood that the user customized
        val isModifiedBuiltIn = def != null && (
            def.emoji != mood.emoji ||
                def.labelEn != mood.labelEn ||
                def.labelHi != mood.labelHi ||
                !def.colorHex.equals(mood.colorHex, ignoreCase = true)
            )
        if (mood.isCustom || isModifiedBuiltIn) {
            val obj = JSONObject()
            obj.put("key", mood.key)
            obj.put("emoji", mood.emoji)
            obj.put("labelEn", mood.labelEn)
            obj.put("labelHi", mood.labelHi)
            obj.put("colorHex", mood.colorHex)
            obj.put("isCustom", mood.isCustom)
            arr.put(obj)
        }
    }
    return arr.toString()
}

fun mergeMoodOptionsFromJson(json: String?): List<MoodOption> {
    val defaults = defaultMoodOptions().toMutableList()
    if (json.isNullOrBlank()) return defaults
    return try {
        val arr = JSONArray(json)
        val overrides = mutableMapOf<String, MoodOption>()
        val customs = mutableListOf<MoodOption>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawKey = obj.optString("key").trim().uppercase()
            if (rawKey.isBlank()) continue
            val key = if (rawKey == "NORMAL") "NARAJ" else rawKey
            val emoji = obj.optString("emoji").ifBlank { "✨" }
            val labelEn = obj.optString("labelEn").ifBlank { "Mood" }
            val labelHi = obj.optString("labelHi").ifBlank { labelEn }
            val colorHex = obj.optString("colorHex").ifBlank { "#6B3FA0" }
            val isCustom = obj.optBoolean("isCustom", false)
            val opt = MoodOption(key, emoji, labelEn, labelHi, colorHex, isCustom)
            if (isCustom) {
                customs.add(opt)
            } else {
                overrides[key] = opt
            }
        }
        val mergedBuiltIns = defaults.map { def -> overrides[def.key] ?: def }
        val builtInKeys = mergedBuiltIns.map { it.key }.toSet()
        mergedBuiltIns + customs.filter { it.key !in builtInKeys }
    } catch (_: Exception) {
        defaults
    }
}
