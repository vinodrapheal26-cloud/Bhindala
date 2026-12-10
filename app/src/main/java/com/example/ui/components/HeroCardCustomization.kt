package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import androidx.annotation.FontRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class HeroQuoteFont(
    val key: String,
    val labelEn: String,
    val labelHi: String,
    @FontRes val fontRes: Int
) {
    CLEAN("clean", "Clean", "सामान्य", R.font.noto_sans_devanagari),
    KALAM("kalam", "Handwritten", "हस्तलिखित", R.font.kalam),
    ROZHA("rozha", "Royal", "शाही", R.font.rozha_one),
    PLAYFAIR("playfair", "Editorial", "क्लासिक", R.font.playfair_display),
    OUTFIT("outfit", "Modern", "आधुनिक", R.font.outfit),
    PACIFICO("pacifico", "Cursive", "कर्सिव", R.font.pacifico);

    fun toFontFamily(): FontFamily = FontFamily(Font(fontRes))

    companion object {
        fun fromKey(key: String?): HeroQuoteFont =
            entries.firstOrNull { it.key == key } ?: CLEAN
    }
}

fun Color.bestContrastOn(): Color =
    if (this.luminance() > 0.45f) Color(0xFF1A1614) else Color.White

enum class HeroPhotoScaleMode {
    AUTO_FIT,
    CROP,
    FIT;

    companion object {
        fun fromKey(raw: String?): HeroPhotoScaleMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO_FIT
    }
}

enum class HeroPhotoAspectRatio(
    val key: String,
    val labelEn: String,
    val labelHi: String,
    val ratio: Float?,
    val outWidth: Int,
    val outHeight: Int,
    val iconW: Int,
    val iconH: Int
) {
    AUTO("auto", "Auto", "ऑटो", null, 1140, 640, 14, 10),
    WIDE_16_9("16_9", "16:9", "16:9", 16f / 9f, 1280, 720, 16, 9),
    CLASSIC_4_3("4_3", "4:3", "4:3", 4f / 3f, 1200, 900, 14, 11),
    SQUARE_1_1("1_1", "1:1", "1:1", 1f, 960, 960, 12, 12),
    PORTRAIT_3_4("3_4", "3:4", "3:4", 3f / 4f, 900, 1200, 10, 14),
    BANNER_21_9("21_9", "21:9", "21:9", 21f / 9f, 1260, 540, 18, 8);

    companion object {
        fun fromKey(raw: String?): HeroPhotoAspectRatio =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: AUTO
    }
}

data class HeroCardSettings(
    val bannerText: String = HeroCardSettingsStore.DEFAULT_BANNER_TEXT,
    val quoteText: String = "",
    val fontKey: String = HeroQuoteFont.CLEAN.key,
    val fontSizeSp: Int = 14,
    val photoPath: String = "",
    val originalPhotoPath: String = "",
    val photoScaleMode: String = HeroPhotoScaleMode.AUTO_FIT.name,
    val photoAspectRatio: String = HeroPhotoAspectRatio.AUTO.key
) {
    val effectiveBannerText: String get() = bannerText.ifBlank { HeroCardSettingsStore.DEFAULT_BANNER_TEXT }
    val quoteFont: HeroQuoteFont get() = HeroQuoteFont.fromKey(fontKey)
    val scaleMode: HeroPhotoScaleMode get() = HeroPhotoScaleMode.fromKey(photoScaleMode)
    val aspectRatioOption: HeroPhotoAspectRatio get() = HeroPhotoAspectRatio.fromKey(photoAspectRatio)
    val hasValidPhoto: Boolean get() = photoPath.isNotBlank() && File(photoPath).exists()
    val effectiveOriginalPhotoPath: String
        get() = when {
            originalPhotoPath.isNotBlank() && File(originalPhotoPath).exists() -> originalPhotoPath
            hasValidPhoto -> photoPath
            else -> ""
        }
    val displayPhotoPath: String
        get() = when {
            scaleMode == HeroPhotoScaleMode.CROP && hasValidPhoto -> photoPath
            effectiveOriginalPhotoPath.isNotBlank() -> effectiveOriginalPhotoPath
            else -> photoPath
        }
}

/**
 * Reactive persistent store for the "आज की प्रगति" hero card banner, quote, typography, photo, and aspect ratio.
 * Also applies hidden box-fit safeguards so text always fits cleanly inside the compact progress card.
 */
object HeroCardSettingsStore {
    private const val PREFS_NAME = "bhindla_hero_card_prefs"
    const val DEFAULT_BANNER_TEXT = "हमारे माई श्यामा जू को राज 🌸🌸"
    const val HIDDEN_MAX_BANNER_CHARS = 48
    const val MIN_FONT_SIZE_SP = 11
    const val MAX_FONT_SIZE_SP = 18
    // Hidden box-fit safeguard: keeps quote concise enough to fit cleanly inside the "आज की प्रगति" card.
    const val HIDDEN_MAX_QUOTE_CHARS = 120

    private val flows = mutableMapOf<String, MutableStateFlow<HeroCardSettings>>()

    private fun normalizedUid(userId: String): String = userId.ifBlank { "default" }

    fun sanitizeBannerForPill(raw: String): String {
        val normalized = raw
            .replace("\r\n", " ")
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replace(Regex("[ \t]+"), " ")
            .trim()
        return if (normalized.length > HIDDEN_MAX_BANNER_CHARS) {
            normalized.take(HIDDEN_MAX_BANNER_CHARS).trimEnd()
        } else {
            normalized
        }
    }

    fun sanitizeQuoteForBox(raw: String): String {
        val normalized = raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("[ \t]+"), " ")
            .replace(Regex("\n{2,}"), "\n")
            .trim()
        return if (normalized.length > HIDDEN_MAX_QUOTE_CHARS) {
            normalized.take(HIDDEN_MAX_QUOTE_CHARS).trimEnd()
        } else {
            normalized
        }
    }

    /**
     * Hidden smart font-size clamp: keeps the user's chosen text size while quietly preventing
     * very long quotes at large font sizes from overflowing the "आज की प्रगति" card.
     */
    fun effectiveDisplayFontSizeSp(settings: HeroCardSettings): Int {
        val chosen = settings.fontSizeSp.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP)
        val len = settings.quoteText.length
        return when {
            len > 75 -> chosen.coerceAtMost(12)
            len > 48 -> chosen.coerceAtMost(14)
            else -> chosen.coerceAtMost(16)
        }
    }

    fun observe(context: Context, userId: String): StateFlow<HeroCardSettings> {
        val uid = normalizedUid(userId)
        synchronized(flows) {
            return flows.getOrPut(uid) {
                MutableStateFlow(loadInternal(context.applicationContext, uid))
            }.asStateFlow()
        }
    }

    fun load(context: Context, userId: String): HeroCardSettings {
        return observe(context, userId).value
    }

    private fun loadInternal(context: Context, uid: String): HeroCardSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedBanner = prefs.getString("banner_$uid", null)
        val banner = if (savedBanner != null) {
            sanitizeBannerForPill(savedBanner).ifBlank { DEFAULT_BANNER_TEXT }
        } else {
            DEFAULT_BANNER_TEXT
        }
        val savedQuote = prefs.getString("quote_$uid", null)
        // Seamless one-time migration from legacy DailyQuoteStore if present
        val quote = if (savedQuote != null) {
            sanitizeQuoteForBox(savedQuote)
        } else {
            sanitizeQuoteForBox(DailyQuoteStore.load(context, uid))
        }
        val fontKey = prefs.getString("font_$uid", HeroQuoteFont.CLEAN.key) ?: HeroQuoteFont.CLEAN.key
        val fontSizeSp = prefs.getInt("font_size_$uid", 14).coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP)
        val photoPath = prefs.getString("photo_path_$uid", "").orEmpty()
        val originalPhotoPath = prefs.getString("photo_orig_path_$uid", "").orEmpty()
        val scaleMode = prefs.getString("photo_scale_$uid", HeroPhotoScaleMode.AUTO_FIT.name) ?: HeroPhotoScaleMode.AUTO_FIT.name
        val aspectRatio = prefs.getString("photo_ratio_$uid", HeroPhotoAspectRatio.AUTO.key) ?: HeroPhotoAspectRatio.AUTO.key
        return HeroCardSettings(
            bannerText = banner,
            quoteText = quote,
            fontKey = fontKey,
            fontSizeSp = fontSizeSp,
            photoPath = photoPath,
            originalPhotoPath = originalPhotoPath,
            photoScaleMode = scaleMode,
            photoAspectRatio = aspectRatio
        )
    }

    fun saveQuoteStyle(
        context: Context,
        userId: String,
        quoteText: String,
        fontKey: String,
        fontSizeSp: Int,
        bannerText: String? = null
    ): HeroCardSettings {
        val uid = normalizedUid(userId)
        val appCtx = context.applicationContext
        val cleanQuote = sanitizeQuoteForBox(quoteText)
        val safeFont = HeroQuoteFont.fromKey(fontKey).key
        val safeSize = fontSizeSp.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP)

        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putString("quote_$uid", cleanQuote)
            .putString("font_$uid", safeFont)
            .putInt("font_size_$uid", safeSize)
        if (bannerText != null) {
            val cleanBanner = sanitizeBannerForPill(bannerText).ifBlank { DEFAULT_BANNER_TEXT }
            editor.putString("banner_$uid", cleanBanner)
        }
        editor.apply()
        DailyQuoteStore.save(appCtx, uid, cleanQuote)

        val current = loadInternal(appCtx, uid)
        synchronized(flows) {
            flows.getOrPut(uid) { MutableStateFlow(current) }.value = current
        }
        return current
    }

    fun savePhoto(
        context: Context,
        userId: String,
        photoPath: String,
        scaleMode: HeroPhotoScaleMode,
        aspectRatio: HeroPhotoAspectRatio? = null,
        originalPhotoPath: String? = null
    ): HeroCardSettings {
        val uid = normalizedUid(userId)
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putString("photo_path_$uid", photoPath)
            .putString("photo_scale_$uid", scaleMode.name)
        if (aspectRatio != null) {
            editor.putString("photo_ratio_$uid", aspectRatio.key)
        }
        if (originalPhotoPath != null) {
            editor.putString("photo_orig_path_$uid", originalPhotoPath)
        }
        editor.apply()

        val current = loadInternal(appCtx, uid)
        synchronized(flows) {
            flows.getOrPut(uid) { MutableStateFlow(current) }.value = current
        }
        return current
    }

    fun savePhotoRatio(
        context: Context,
        userId: String,
        aspectRatio: HeroPhotoAspectRatio
    ): HeroCardSettings {
        val uid = normalizedUid(userId)
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("photo_ratio_$uid", aspectRatio.key)
            .apply()

        val current = loadInternal(appCtx, uid)
        synchronized(flows) {
            flows.getOrPut(uid) { MutableStateFlow(current) }.value = current
        }
        return current
    }

    fun savePhotoScaleMode(
        context: Context,
        userId: String,
        scaleMode: HeroPhotoScaleMode
    ): HeroCardSettings {
        val uid = normalizedUid(userId)
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("photo_scale_$uid", scaleMode.name)
            .apply()

        val current = loadInternal(appCtx, uid)
        synchronized(flows) {
            flows.getOrPut(uid) { MutableStateFlow(current) }.value = current
        }
        return current
    }

    fun clearPhoto(context: Context, userId: String): HeroCardSettings {
        val uid = normalizedUid(userId)
        val appCtx = context.applicationContext
        val prev = loadInternal(appCtx, uid)
        listOf(prev.photoPath, prev.originalPhotoPath)
            .filter { it.isNotBlank() }
            .distinct()
            .forEach { path ->
                runCatching {
                    val f = File(path)
                    if (f.exists() && f.parentFile?.name == "photos") f.delete()
                }
            }
        return savePhoto(
            context = appCtx,
            userId = uid,
            photoPath = "",
            scaleMode = HeroPhotoScaleMode.AUTO_FIT,
            originalPhotoPath = ""
        )
    }
}

/**
 * Reads the natural aspect ratio (width / height) of a local image file, accounting for EXIF rotation.
 */
fun readPhotoNaturalRatio(photoPath: String): Float? {
    if (photoPath.isBlank()) return null
    return runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(photoPath, opts)
        val w = opts.outWidth
        val h = opts.outHeight
        if (w <= 0 || h <= 0) return@runCatching null
        val rot = runCatching {
            exifToDegrees(ExifInterface(photoPath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL))
        }.getOrDefault(0)
        if (rot == 90 || rot == 270) h.toFloat() / w.toFloat() else w.toFloat() / h.toFloat()
    }.getOrNull()
}

/**
 * Resolves the active container aspect ratio for the hero photo frame:
 * - Explicit ratio options (16:9, 4:3, 1:1, 3:4, 21:9) return their exact geometric ratio.
 * - AUTO inspects the selected photo's natural aspect ratio (clamped smoothly between 3:4 and 21:9)
 *   so vertical, square, and horizontal photos each get a well-matched container automatically.
 */
fun resolveHeroPhotoAspectRatio(
    option: HeroPhotoAspectRatio,
    photoPath: String,
    fallbackRatio: Float = 16f / 9f
): Float {
    option.ratio?.let { return it }
    val natural = readPhotoNaturalRatio(photoPath)
    return natural?.coerceIn(0.75f, 2.33f) ?: fallbackRatio
}

/**
 * Renders the hero card photo with smart self-adjustment relative to the container's chosen ratio:
 * - AUTO_FIT: If the photo's natural ratio matches the frame closely, fills edge-to-edge smoothly;
 *   otherwise shows the full uncropped photo over a soft blurred ambient backdrop of the same photo.
 * - CROP: Edge-to-edge cropped fill.
 * - FIT: Complete uncropped photo centered cleanly over the theme backdrop.
 */
@Composable
fun HeroCardPhotoContent(
    photoPath: String,
    scaleMode: HeroPhotoScaleMode,
    containerRatio: Float = 16f / 9f,
    isHindi: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val file = remember(photoPath) { File(photoPath) }
    val naturalRatio = remember(photoPath) { readPhotoNaturalRatio(photoPath) }
    val matchesContainerClosely = remember(naturalRatio, containerRatio) {
        if (naturalRatio == null || containerRatio <= 0f) true
        else abs(naturalRatio - containerRatio) / containerRatio <= 0.24f
    }
    val scheme = MaterialTheme.colorScheme

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (scaleMode) {
            HeroPhotoScaleMode.AUTO_FIT -> {
                if (matchesContainerClosely) {
                    coil.compose.AsyncImage(
                        model = file,
                        contentDescription = if (isHindi) "प्रगति कार्ड फ़ोटो" else "Progress card photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Ambient soft blurred fill so photos with a different ratio fill the box seamlessly
                    coil.compose.AsyncImage(
                        model = file,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = if (isDark) 0.42f else 0.36f,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(16.dp)
                    )
                    coil.compose.AsyncImage(
                        model = file,
                        contentDescription = if (isHindi) "प्रगति कार्ड फ़ोटो" else "Progress card photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 2.dp, horizontal = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
            }
            HeroPhotoScaleMode.FIT -> {
                coil.compose.AsyncImage(
                    model = file,
                    contentDescription = if (isHindi) "प्रगति कार्ड फ़ोटो" else "Progress card photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            }
            HeroPhotoScaleMode.CROP -> {
                coil.compose.AsyncImage(
                    model = file,
                    contentDescription = if (isHindi) "प्रगति कार्ड फ़ोटो" else "Progress card photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        // Soft theme-matched glass sheen so photo blends smoothly into any mood color
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            scheme.surface.copy(alpha = if (isDark) 0.05f else 0.06f),
                            Color.Transparent,
                            scheme.primaryContainer.copy(alpha = 0.14f)
                        )
                    )
                )
        )
    }
}

/**
 * Display-only ratio-aware hero photo frame used both inside the Dashboard "आज की प्रगति" card
 * and inside the Settings live preview card. Sizes itself cleanly to the selected aspect ratio
 * while keeping card height well-proportioned across all screen widths.
 */
@Composable
fun HeroPhotoFrameBox(
    settings: HeroCardSettings,
    isHindi: Boolean,
    isDark: Boolean,
    primaryAccent: Color,
    accentTextColor: Color,
    maxFrameHeight: Dp = 152.dp,
    minFrameHeight: Dp = 76.dp,
    emptyHintText: String? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val displayPath = settings.displayPhotoPath
    val hasPhoto = displayPath.isNotBlank() && File(displayPath).exists()
    val effectiveRatio = remember(settings.photoAspectRatio, displayPath) {
        resolveHeroPhotoAspectRatio(settings.aspectRatioOption, displayPath)
    }
    val photoBoxShape = RoundedCornerShape(18.dp)

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val availW = maxWidth
        val rawHeight = availW / effectiveRatio
        val finalHeight = rawHeight.coerceIn(minFrameHeight, maxFrameHeight)
        val finalWidth = (finalHeight * effectiveRatio).coerceAtMost(availW)

        Box(
            modifier = Modifier
                .width(finalWidth)
                .height(finalHeight)
                .clip(photoBoxShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            scheme.surface.copy(alpha = if (isDark) 0.46f else 0.68f),
                            scheme.secondaryContainer.copy(alpha = if (isDark) 0.42f else 0.56f)
                        )
                    )
                )
                .border(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            scheme.onSurface.copy(alpha = if (isDark) 0.22f else 0.14f),
                            primaryAccent.copy(alpha = if (isDark) 0.48f else 0.36f)
                        )
                    ),
                    shape = photoBoxShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (hasPhoto) {
                HeroCardPhotoContent(
                    photoPath = displayPath,
                    scaleMode = settings.scaleMode,
                    containerRatio = effectiveRatio,
                    isHindi = isHindi,
                    isDark = isDark
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(primaryAccent.copy(alpha = if (isDark) 0.24f else 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Photo,
                            contentDescription = if (isHindi) "प्रगति कार्ड फ़ोटो" else "Progress card photo",
                            tint = accentTextColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = emptyHintText ?: if (isHindi) "सेटिंग्स से फ़ोटो जोड़ें" else "Add photo in Settings",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

/**
 * Interactive ratio-aware photo crop & auto-fit dialog managed from Settings.
 */
@Composable
fun HeroPhotoCropDialog(
    sourceUri: Uri?,
    existingFilePath: String?,
    initialMode: HeroPhotoScaleMode,
    initialAspectRatio: HeroPhotoAspectRatio,
    isHindi: Boolean,
    onPickAnother: () -> Unit,
    onRemovePhoto: (() -> Unit)?,
    onSaved: (savedPath: String, originalPath: String, scaleMode: HeroPhotoScaleMode, aspectRatio: HeroPhotoAspectRatio) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loadedBitmap by remember(sourceUri, existingFilePath) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri, existingFilePath) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    var scaleMode by remember(sourceUri, existingFilePath) { mutableStateOf(initialMode) }
    var aspectRatioOption by remember(sourceUri, existingFilePath) { mutableStateOf(initialAspectRatio) }
    var zoom by remember(sourceUri, existingFilePath) { mutableFloatStateOf(1f) }
    var offsetX by remember(sourceUri, existingFilePath) { mutableFloatStateOf(0f) }
    var offsetY by remember(sourceUri, existingFilePath) { mutableFloatStateOf(0f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(sourceUri, existingFilePath) {
        isLoading = true
        loadedBitmap = withContext(Dispatchers.IO) {
            when {
                sourceUri != null -> decodeOrientedBitmapFromUri(context, sourceUri, maxDim = 1440)
                !existingFilePath.isNullOrBlank() && File(existingFilePath).exists() ->
                    decodeOrientedBitmapFromFile(existingFilePath, maxDim = 1440)
                else -> null
            }
        }
        isLoading = false
    }

    val effectivePreviewRatio = remember(aspectRatioOption, loadedBitmap) {
        aspectRatioOption.ratio ?: loadedBitmap?.let { bmp ->
            (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.75f, 2.33f)
        } ?: (16f / 9f)
    }

    fun clampOffsets(bmp: Bitmap, z: Float, dx: Float, dy: Float, vp: IntSize): Pair<Float, Float> {
        if (vp.width <= 0 || vp.height <= 0) return 0f to 0f
        val vpW = vp.width.toFloat()
        val vpH = vp.height.toFloat()
        val baseScale = max(vpW / bmp.width.toFloat(), vpH / bmp.height.toFloat())
        val drawnW = bmp.width * baseScale * z
        val drawnH = bmp.height * baseScale * z
        val maxDx = ((drawnW - vpW) / 2f).coerceAtLeast(0f)
        val maxDy = ((drawnH - vpH) / 2f).coerceAtLeast(0f)
        return dx.coerceIn(-maxDx, maxDx) to dy.coerceIn(-maxDy, maxDy)
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = if (isHindi) "फ़ोटो रेशियो व फिट सेट करें" else "Photo Ratio & Fit",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Aspect ratio selector row inside dialog so user can tune ratio live for this photo
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(HeroPhotoAspectRatio.entries) { option ->
                        val selected = aspectRatioOption == option
                        FilterChip(
                            selected = selected,
                            onClick = {
                                aspectRatioOption = option
                                zoom = 1f
                                offsetX = 0f
                                offsetY = 0f
                            },
                            label = {
                                Text(
                                    text = if (isHindi) option.labelHi else option.labelEn,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(width = option.iconW.dp, height = option.iconH.dp)
                                        .border(
                                            width = 1.4.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            shape = RoundedCornerShape(2.5.dp)
                                        )
                                )
                            },
                            modifier = Modifier.testTag("dialog_photo_ratio_${option.key}")
                        )
                    }
                }

                // Scale mode chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = scaleMode == HeroPhotoScaleMode.AUTO_FIT,
                        onClick = {
                            scaleMode = HeroPhotoScaleMode.AUTO_FIT
                            zoom = 1f
                            offsetX = 0f
                            offsetY = 0f
                        },
                        label = {
                            Text(
                                text = if (isHindi) "ऑटो फिट" else "Auto Fit",
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_photo_mode_auto_fit")
                    )
                    FilterChip(
                        selected = scaleMode == HeroPhotoScaleMode.CROP,
                        onClick = { scaleMode = HeroPhotoScaleMode.CROP },
                        label = {
                            Text(
                                text = if (isHindi) "क्रॉप" else "Crop",
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_photo_mode_crop")
                    )
                    FilterChip(
                        selected = scaleMode == HeroPhotoScaleMode.FIT,
                        onClick = {
                            scaleMode = HeroPhotoScaleMode.FIT
                            zoom = 1f
                            offsetX = 0f
                            offsetY = 0f
                        },
                        label = {
                            Text(
                                text = if (isHindi) "फुल फिट" else "Full Fit",
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.FitScreen, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_photo_mode_fit")
                    )
                }

                // Live ratio-matched preview frame bounded cleanly inside dialog height
                val previewShape = RoundedCornerShape(18.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 210.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(effectivePreviewRatio)
                            .clip(previewShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                            .border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                shape = previewShape
                            )
                            .onSizeChanged { viewportSize = it }
                            .pointerInput(loadedBitmap, scaleMode, effectivePreviewRatio) {
                                val bmp = loadedBitmap ?: return@pointerInput
                                if (scaleMode != HeroPhotoScaleMode.CROP) return@pointerInput
                                detectTransformGestures { _, pan, gestureZoom, _ ->
                                    val newZoom = (zoom * gestureZoom).coerceIn(1f, 3.2f)
                                    val (cx, cy) = clampOffsets(
                                        bmp = bmp,
                                        z = newZoom,
                                        dx = offsetX + pan.x,
                                        dy = offsetY + pan.y,
                                        vp = viewportSize
                                    )
                                    zoom = newZoom
                                    offsetX = cx
                                    offsetY = cy
                                }
                            }
                            .drawWithContent {
                                drawContent()
                                if (scaleMode == HeroPhotoScaleMode.CROP && loadedBitmap != null) {
                                    val gridColor = Color.White.copy(alpha = 0.35f)
                                    val thirdW = size.width / 3f
                                    val thirdH = size.height / 3f
                                    drawLine(gridColor, Offset(thirdW, 0f), Offset(thirdW, size.height), strokeWidth = 1.5f)
                                    drawLine(gridColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), strokeWidth = 1.5f)
                                    drawLine(gridColor, Offset(0f, thirdH), Offset(size.width, thirdH), strokeWidth = 1.5f)
                                    drawLine(gridColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), strokeWidth = 1.5f)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = loadedBitmap
                        when {
                            isLoading -> CircularProgressIndicator(modifier = Modifier.size(32.dp))
                            bmp == null -> Text(
                                text = if (isHindi) "फ़ोटो लोड नहीं हो सकी" else "Could not load photo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            scaleMode == HeroPhotoScaleMode.AUTO_FIT -> {
                                val bmpRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                                val closeMatch = abs(bmpRatio - effectivePreviewRatio) / effectivePreviewRatio <= 0.24f
                                if (closeMatch) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = if (isHindi) "ऑटो फिट प्रीव्यू" else "Auto fit preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        alpha = 0.38f,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .blur(16.dp)
                                    )
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = if (isHindi) "ऑटो फिट प्रीव्यू" else "Auto fit preview",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(vertical = 3.dp, horizontal = 4.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                }
                            }
                            scaleMode == HeroPhotoScaleMode.CROP -> {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = if (isHindi) "क्रॉप प्रीव्यू" else "Crop preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = zoom
                                            scaleY = zoom
                                            translationX = offsetX
                                            translationY = offsetY
                                        }
                                )
                            }
                            else -> {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = if (isHindi) "पूरी फ़ोटो प्रीव्यू" else "Full photo preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                            }
                        }
                    }
                }

                if (scaleMode == HeroPhotoScaleMode.CROP && loadedBitmap != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.ZoomIn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isHindi) "ज़ूम व खिसकाकर सेट करें" else "Drag & zoom to position",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = String.format(Locale.US, "%.1fx", zoom),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = zoom,
                            onValueChange = { nextZoom ->
                                val bmp = loadedBitmap ?: return@Slider
                                val (cx, cy) = clampOffsets(bmp, nextZoom, offsetX, offsetY, viewportSize)
                                zoom = nextZoom
                                offsetX = cx
                                offsetY = cy
                            },
                            valueRange = 1f..3.2f,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else if (scaleMode == HeroPhotoScaleMode.AUTO_FIT && loadedBitmap != null) {
                    Text(
                        text = if (isHindi) "फ़ोटो अपने चुने गए रेशियो में अपने आप सुंदर ढंग से फिट हो जाएगी।" else "Photo automatically adjusts to fit cleanly inside the chosen ratio.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (loadedBitmap != null) {
                    Text(
                        text = if (isHindi) "पूरी फ़ोटो बिना कटे चुने गए रेशियो बॉक्स में फिट रहेगी।" else "The full photo fits cleanly inside the frame without cropping.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPickAnother,
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_photo_pick_another_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isHindi) "बदलें" else "Change", maxLines = 1)
                    }
                    if (onRemovePhoto != null) {
                        OutlinedButton(
                            onClick = onRemovePhoto,
                            enabled = !isSaving,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hero_photo_remove_btn")
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isHindi) "हटाएं" else "Remove",
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = loadedBitmap != null && !isSaving,
                onClick = {
                    val bmp = loadedBitmap ?: return@Button
                    isSaving = true
                    scope.launch {
                        val resultPair = withContext(Dispatchers.IO) {
                            // Always keep an uncropped high-quality original so switching ratios later in Settings works seamlessly
                            val preservedOriginal = if (sourceUri != null || existingFilePath.isNullOrBlank()) {
                                saveFullFitBitmap(context, bmp, prefix = "hero_orig")
                            } else {
                                existingFilePath
                            }
                            val savedPath = if (scaleMode == HeroPhotoScaleMode.CROP) {
                                saveCroppedHeroBitmap(
                                    context = context,
                                    bitmap = bmp,
                                    targetRatio = effectivePreviewRatio,
                                    zoom = zoom,
                                    offsetX = offsetX,
                                    offsetY = offsetY,
                                    viewportSize = viewportSize
                                )
                            } else {
                                preservedOriginal ?: saveFullFitBitmap(context, bmp, prefix = "hero_fit")
                            }
                            savedPath to (preservedOriginal ?: savedPath.orEmpty())
                        }
                        isSaving = false
                        val savedPath = resultPair.first
                        if (savedPath != null) {
                            onSaved(savedPath, resultPair.second, scaleMode, aspectRatioOption)
                        } else {
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("hero_photo_save_btn")
            ) {
                Text(if (isSaving) (if (isHindi) "सेव..." else "Saving...") else (if (isHindi) "सेव करें" else "Save Photo"))
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}

private fun decodeOrientedBitmapFromUri(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDim)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val rotation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                exifToDegrees(ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL))
            } ?: 0
        }.getOrDefault(0)

        rotateBitmapIfNeeded(decoded, rotation)
    } catch (_: Exception) {
        null
    }
}

private fun decodeOrientedBitmapFromFile(path: String, maxDim: Int): Bitmap? {
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, boundsOpts)
        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDim)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(path, decodeOpts) ?: return null
        val rotation = runCatching {
            exifToDegrees(ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL))
        }.getOrDefault(0)
        rotateBitmapIfNeeded(decoded, rotation)
    } catch (_: Exception) {
        null
    }
}

private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
    var sample = 1
    if (width <= 0 || height <= 0) return 1
    while (width / sample > maxDim * 2 || height / sample > maxDim * 2) {
        sample *= 2
    }
    return sample
}

private fun exifToDegrees(orientation: Int): Int = when (orientation) {
    ExifInterface.ORIENTATION_ROTATE_90 -> 90
    ExifInterface.ORIENTATION_ROTATE_180 -> 180
    ExifInterface.ORIENTATION_ROTATE_270 -> 270
    else -> 0
}

private fun rotateBitmapIfNeeded(bitmap: Bitmap, degrees: Int): Bitmap {
    if (degrees == 0) return bitmap
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return try {
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        rotated
    } catch (_: Exception) {
        bitmap
    }
}

private fun saveCroppedHeroBitmap(
    context: Context,
    bitmap: Bitmap,
    targetRatio: Float,
    zoom: Float,
    offsetX: Float,
    offsetY: Float,
    viewportSize: IntSize
): String? {
    return try {
        val safeRatio = targetRatio.coerceIn(0.6f, 2.5f)
        val maxEdge = 1200f
        val outW: Int
        val outH: Int
        if (safeRatio >= 1f) {
            outW = maxEdge.roundToInt()
            outH = (maxEdge / safeRatio).roundToInt().coerceAtLeast(300)
        } else {
            outH = maxEdge.roundToInt()
            outW = (maxEdge * safeRatio).roundToInt().coerceAtLeast(300)
        }
        val vpW = if (viewportSize.width > 0) viewportSize.width.toFloat() else outW.toFloat()
        val vpH = if (viewportSize.height > 0) viewportSize.height.toFloat() else outH.toFloat()

        // Match ContentScale.Crop + graphicsLayer(scale = zoom, translation = offset)
        val baseScale = max(vpW / bitmap.width.toFloat(), vpH / bitmap.height.toFloat())
        val effectiveScale = baseScale * zoom.coerceAtLeast(1f)
        val drawnW = bitmap.width * effectiveScale
        val drawnH = bitmap.height * effectiveScale

        val imgLeftInVp = (vpW - drawnW) / 2f + offsetX
        val imgTopInVp = (vpH - drawnH) / 2f + offsetY

        val bmpW = bitmap.width.coerceAtLeast(1)
        val bmpH = bitmap.height.coerceAtLeast(1)
        val srcLeft = ((-imgLeftInVp) / effectiveScale).coerceIn(0f, (bmpW - 1).coerceAtLeast(0).toFloat())
        val srcTop = ((-imgTopInVp) / effectiveScale).coerceIn(0f, (bmpH - 1).coerceAtLeast(0).toFloat())
        val srcRight = ((vpW - imgLeftInVp) / effectiveScale).coerceIn((srcLeft + 1f).coerceAtMost(bmpW.toFloat()), bmpW.toFloat())
        val srcBottom = ((vpH - imgTopInVp) / effectiveScale).coerceIn((srcTop + 1f).coerceAtMost(bmpH.toFloat()), bmpH.toFloat())

        val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val srcRect = android.graphics.Rect(
            srcLeft.roundToInt().coerceIn(0, (bmpW - 1).coerceAtLeast(0)),
            srcTop.roundToInt().coerceIn(0, (bmpH - 1).coerceAtLeast(0)),
            srcRight.roundToInt().coerceIn(1, bmpW),
            srcBottom.roundToInt().coerceIn(1, bmpH)
        )
        val dstRect = RectF(0f, 0f, outW.toFloat(), outH.toFloat())
        canvas.drawBitmap(bitmap, srcRect, dstRect, paint)

        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        val outFile = File(dir, "hero_crop_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            outBitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        outBitmap.recycle()
        outFile.absolutePath
    } catch (_: Exception) {
        null
    }
}

private fun saveFullFitBitmap(context: Context, bitmap: Bitmap, prefix: String = "hero_fit"): String? {
    return try {
        val maxEdge = 1280f
        val ratio = min(1f, min(maxEdge / bitmap.width.toFloat(), maxEdge / bitmap.height.toFloat()))
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        val finalBmp = if (ratio < 0.99f) {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            bitmap
        }
        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            finalBmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        if (finalBmp !== bitmap) finalBmp.recycle()
        outFile.absolutePath
    } catch (_: Exception) {
        null
    }
}
