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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FitScreen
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
import androidx.compose.material3.Surface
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

data class HeroCardSettings(
    val bannerText: String = HeroCardSettingsStore.DEFAULT_BANNER_TEXT,
    val quoteText: String = "",
    val fontKey: String = HeroQuoteFont.CLEAN.key,
    val fontSizeSp: Int = 14,
    val photoPath: String = "",
    val photoScaleMode: String = HeroPhotoScaleMode.AUTO_FIT.name
) {
    val effectiveBannerText: String get() = bannerText.ifBlank { HeroCardSettingsStore.DEFAULT_BANNER_TEXT }
    val quoteFont: HeroQuoteFont get() = HeroQuoteFont.fromKey(fontKey)
    val scaleMode: HeroPhotoScaleMode get() = HeroPhotoScaleMode.fromKey(photoScaleMode)
    val hasValidPhoto: Boolean get() = photoPath.isNotBlank() && File(photoPath).exists()
}

/**
 * Reactive persistent store for the "आज की प्रगति" hero card banner, quote, typography, and square photo.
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
        val scaleMode = prefs.getString("photo_scale_$uid", HeroPhotoScaleMode.AUTO_FIT.name) ?: HeroPhotoScaleMode.AUTO_FIT.name
        return HeroCardSettings(
            bannerText = banner,
            quoteText = quote,
            fontKey = fontKey,
            fontSizeSp = fontSizeSp,
            photoPath = photoPath,
            photoScaleMode = scaleMode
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
        scaleMode: HeroPhotoScaleMode
    ): HeroCardSettings {
        val uid = normalizedUid(userId)
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("photo_path_$uid", photoPath)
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
        val oldPath = loadInternal(appCtx, uid).photoPath
        if (oldPath.isNotBlank()) {
            runCatching {
                val f = File(oldPath)
                if (f.exists() && f.parentFile?.name == "photos") f.delete()
            }
        }
        return savePhoto(appCtx, uid, "", HeroPhotoScaleMode.AUTO_FIT)
    }
}

/**
 * Computes whether a photo file is already wide enough to fill the horizontal hero box seamlessly
 * without cutting off important subjects, or if it should render with a soft blurred ambient fill
 * behind the full auto-centered photo.
 */
fun isWideHeroPhoto(photoPath: String): Boolean {
    return runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(photoPath, opts)
        val w = opts.outWidth
        val h = opts.outHeight
        w > 0 && h > 0 && (w.toFloat() / h.toFloat()) >= 1.38f
    }.getOrDefault(false)
}

/**
 * Renders the hero card photo with smart self-adjustment:
 * - AUTO_FIT: Wide photos fill edge-to-edge smoothly; portrait/square photos automatically fit in full
 *   over a soft blurred ambient version of the same photo so nothing gets cut off or looks awkward.
 * - CROP: Edge-to-edge user-cropped fill.
 * - FIT: Complete uncropped photo centered cleanly over the theme backdrop.
 */
@Composable
fun HeroCardPhotoContent(
    photoPath: String,
    scaleMode: HeroPhotoScaleMode,
    isHindi: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val file = remember(photoPath) { File(photoPath) }
    val isWide = remember(photoPath) { isWideHeroPhoto(photoPath) }
    val scheme = MaterialTheme.colorScheme

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (scaleMode) {
            HeroPhotoScaleMode.AUTO_FIT -> {
                if (isWide) {
                    coil.compose.AsyncImage(
                        model = file,
                        contentDescription = if (isHindi) "प्रगति कार्ड फ़ोटो" else "Progress card photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Ambient soft blurred fill so portrait/square photos fill the wide box seamlessly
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
 * Interactive rounded-square photo crop & full-photo-fit dialog for the "आज की प्रगति" hero card.
 */
@Composable
fun HeroPhotoCropDialog(
    sourceUri: Uri?,
    existingFilePath: String?,
    initialMode: HeroPhotoScaleMode,
    isHindi: Boolean,
    onPickAnother: () -> Unit,
    onRemovePhoto: (() -> Unit)?,
    onSaved: (savedPath: String, scaleMode: HeroPhotoScaleMode) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loadedBitmap by remember(sourceUri, existingFilePath) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri, existingFilePath) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    var scaleMode by remember(sourceUri, existingFilePath) { mutableStateOf(initialMode) }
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
                text = if (isHindi) "फ़ोटो एडजस्ट / क्रॉप करें" else "Crop or Fit Photo",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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

                // Wide horizontal preview matching the exact hero card photo box ratio (1.9 : 1)
                val previewShape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.9f)
                        .clip(previewShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            shape = previewShape
                        )
                        .onSizeChanged { viewportSize = it }
                        .pointerInput(loadedBitmap, scaleMode) {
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
                            val bmpWide = bmp.width.toFloat() / bmp.height.toFloat() >= 1.38f
                            if (bmpWide) {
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
                        text = if (isHindi) "फ़ोटो अपने आप बॉक्स के हिसाब से सुंदर ढंग से एडजस्ट होकर फिट हो जाएगी।" else "Photo automatically adjusts and fits smoothly into the wide rounded frame.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (loadedBitmap != null) {
                    Text(
                        text = if (isHindi) "पूरी फ़ोटो बिना कटे बॉक्स में सुंदर ढंग से फिट रहेगी।" else "The full photo fits cleanly inside the rounded frame without cropping.",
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
                        val savedPath = withContext(Dispatchers.IO) {
                            if (scaleMode == HeroPhotoScaleMode.CROP) {
                                saveCroppedSquareBitmap(
                                    context = context,
                                    bitmap = bmp,
                                    zoom = zoom,
                                    offsetX = offsetX,
                                    offsetY = offsetY,
                                    viewportSize = viewportSize
                                )
                            } else {
                                saveFullFitBitmap(context, bmp)
                            }
                        }
                        isSaving = false
                        if (savedPath != null) {
                            onSaved(savedPath, scaleMode)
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

private fun saveCroppedSquareBitmap(
    context: Context,
    bitmap: Bitmap,
    zoom: Float,
    offsetX: Float,
    offsetY: Float,
    viewportSize: IntSize
): String? {
    return try {
        val outW = 1140
        val outH = 600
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

private fun saveFullFitBitmap(context: Context, bitmap: Bitmap): String? {
    return try {
        val maxEdge = 1080f
        val ratio = min(1f, min(maxEdge / bitmap.width.toFloat(), maxEdge / bitmap.height.toFloat()))
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        val finalBmp = if (ratio < 0.99f) {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            bitmap
        }
        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        val outFile = File(dir, "hero_fit_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            finalBmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        if (finalBmp !== bitmap) finalBmp.recycle()
        outFile.absolutePath
    } catch (_: Exception) {
        null
    }
}
