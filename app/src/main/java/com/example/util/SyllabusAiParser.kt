package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.data.model.SyllabusSubUnit
import com.example.data.model.SyllabusUnit
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class ParsedSyllabusDraft(
    val subjectName: String,
    val paperCode: String,
    val units: List<SyllabusUnit>,
    val sourceType: String // PHOTO or PDF
)

/**
 * Digitalizes college syllabus Photos and PDFs into multiple separate
 * Subject -> Unit -> Sub-unit checklists using Firebase AI Logic
 * (`gemini-4-hydrogen` with automatic split-timeout failover to `gemini-3.5-flash-lite`).
 */
object SyllabusAiParser {
    private const val TAG = "SyllabusAiParser"
    private const val MAX_PDF_BYTES = 18 * 1024 * 1024 // 18 MB safe inline limit
    private const val MAX_IMAGE_DIM = 1440
    private const val MAX_PDF_RENDER_DIM = 1280
    private const val MAX_PDF_PAGES_RENDERED = 15
    private const val PDF_PAGES_PER_BATCH = 4
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private val syllabusResponseSchema: Schema = Schema.obj(
        properties = mapOf(
            "subjects" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "subjectName" to Schema.string("Official subject or paper title"),
                        "paperCode" to Schema.string("Paper or course code if printed, else empty string"),
                        "units" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "title" to Schema.string("Unit / Module / Chapter heading, e.g. Unit 1: Electrostatics"),
                                    "subUnits" to Schema.array(
                                        items = Schema.string("Individual topic or sub-unit checklist item under this unit")
                                    )
                                )
                            )
                        )
                    ),
                    optionalProperties = listOf("paperCode")
                ),
                description = "All distinct subjects or papers found in the syllabus document, kept separate"
            )
        )
    )

    private val extractionPrompt = """
        You are a college syllabus digitizer.
        Carefully read EVERY page of the attached syllabus image(s) or PDF (English, Hindi, or Hinglish).
        A single PDF or set of images may contain MULTIPLE SEPARATE SUBJECTS / PAPERS (e.g., Paper I, Paper II, B.Sc/B.A/B.Tech semester subjects).
        Extract ALL distinct subjects separately inside the "subjects" array:
        - subjectName: the exact Subject or Paper Name (do NOT merge different subjects together).
        - paperCode: course/paper code if printed (else "").
        - units: every Unit / Module / Section belonging to THAT specific subject, in order:
          - title: concise Unit heading (e.g., "Unit 1: Thermodynamics").
          - subUnits: split comma-separated or bullet-listed topics into clean, bite-sized study topics so a student can tick them off one by one.
        Keep original Hindi or English wording accurately. Skip exam instructions, marks tables, or unrelated cover pages. Do NOT invent subjects or chapters.
        Return ONLY valid JSON matching the schema.
    """.trimIndent()

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = syllabusResponseSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency low safely.
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun parseFromPhotoUri(
        context: Context,
        imageUri: Uri,
        onProgressText: (String) -> Unit = {}
    ): Result<List<ParsedSyllabusDraft>> = parseFromPhotoUris(context, listOf(imageUri), onProgressText)

    suspend fun parseFromPhotoUris(
        context: Context,
        imageUris: List<Uri>,
        onProgressText: (String) -> Unit = {}
    ): Result<List<ParsedSyllabusDraft>> = withContext(Dispatchers.IO) {
        if (imageUris.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please select at least one syllabus photo."))
        }
        val bitmaps = mutableListOf<Bitmap>()
        try {
            onProgressText(
                if (imageUris.size == 1) "Preparing syllabus image..."
                else "Preparing ${imageUris.size} syllabus images..."
            )
            for (uri in imageUris.take(8)) {
                currentCoroutineContext().ensureActive()
                val bmp = decodeOrientedScaledBitmap(context, uri, MAX_IMAGE_DIM)
                if (bmp != null) {
                    bitmaps.add(bmp)
                }
            }
            if (bitmaps.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Could not read the selected image(s). Please choose clear JPG or PNG photos.")
                )
            }

            onProgressText("Detecting subjects, units & topics from photo...")
            val jsonText = streamWithFailover(onProgressText = onProgressText) {
                content {
                    bitmaps.forEach { image(it) }
                    text(extractionPrompt)
                }
            }
            val drafts = parseStructuredJsonList(jsonText, sourceType = "PHOTO")
            if (drafts.isEmpty()) {
                Result.failure(IllegalStateException("No subjects or units were detected. Please upload a clearer syllabus photo."))
            } else {
                Result.success(drafts)
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Photo syllabus scan timed out", e)
                Result.failure(IllegalStateException("Scanning timed out. Please check your internet and try fewer/clearer pages."))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Photo syllabus scan failed", e)
            Result.failure(Exception(formatUserFacingError(e, isPdf = false), e))
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    suspend fun parseFromPdfUri(
        context: Context,
        pdfUri: Uri,
        onProgressText: (String) -> Unit = {}
    ): Result<List<ParsedSyllabusDraft>> = withContext(Dispatchers.IO) {
        try {
            onProgressText("Reading syllabus PDF...")
            val pdfBytes = readUriBytesLimited(context, pdfUri, MAX_PDF_BYTES)

            // 1. Primary path: send PDF bytes inline when within 18 MB limit
            if (pdfBytes != null && pdfBytes.isNotEmpty()) {
                try {
                    onProgressText("Scanning PDF for all subjects & units...")
                    val jsonText = streamWithFailover(onProgressText = onProgressText) {
                        content {
                            inlineData(pdfBytes, "application/pdf")
                            text(extractionPrompt)
                        }
                    }
                    val parsed = parseStructuredJsonList(jsonText, sourceType = "PDF")
                    if (parsed.isNotEmpty()) {
                        return@withContext Result.success(parsed)
                    }
                    Log.w(TAG, "Inline PDF returned empty drafts; trying page-by-page PdfRenderer fallback")
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    Log.w(TAG, "Inline PDF timed out; retrying with rendered PDF pages", e)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (isAppCheckOrAuthError(e)) {
                        throw e
                    }
                    Log.w(TAG, "Inline PDF scan failed (${e.message}); trying PdfRenderer page fallback", e)
                }
            }

            // 2. Fallback path: render PDF pages as crisp white-backed bitmaps in small batches
            onProgressText("Rendering PDF pages for deep scan...")
            val pageDrafts = scanPdfViaPageRenderer(context, pdfUri, onProgressText)
            if (pageDrafts.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Could not detect any subjects or units in this PDF. Please check that the PDF is clear and readable.")
                )
            }
            Result.success(pageDrafts)
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "PDF syllabus scan timed out", e)
                Result.failure(IllegalStateException("PDF scanning timed out. Please try a smaller PDF or upload clear photos."))
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "PDF syllabus scan failed", e)
            Result.failure(Exception(formatUserFacingError(e, isPdf = true), e))
        }
    }

    private suspend fun scanPdfViaPageRenderer(
        context: Context,
        pdfUri: Uri,
        onProgressText: (String) -> Unit
    ): List<ParsedSyllabusDraft> {
        val pfd = context.contentResolver.openFileDescriptor(pdfUri, "r")
            ?: throw IllegalArgumentException("Could not open the selected PDF file.")
        val allDrafts = mutableListOf<ParsedSyllabusDraft>()
        pfd.use { descriptor ->
            val renderer = PdfRenderer(descriptor)
            renderer.use { pdf ->
                val pageCount = pdf.pageCount.coerceAtMost(MAX_PDF_PAGES_RENDERED)
                if (pageCount <= 0) {
                    throw IllegalArgumentException("The selected PDF has no pages.")
                }
                var startIdx = 0
                while (startIdx < pageCount) {
                    currentCoroutineContext().ensureActive()
                    val endIdx = (startIdx + PDF_PAGES_PER_BATCH).coerceAtMost(pageCount)
                    val batchBitmaps = mutableListOf<Bitmap>()
                    try {
                        onProgressText("Reading PDF pages ${startIdx + 1}–$endIdx of $pageCount...")
                        for (i in startIdx until endIdx) {
                            val page = pdf.openPage(i)
                            page.use { p ->
                                val scale = (MAX_PDF_RENDER_DIM.toFloat() / max(p.width, p.height).coerceAtLeast(1)).coerceAtMost(2f)
                                val w = (p.width * scale).roundToInt().coerceAtLeast(1)
                                val h = (p.height * scale).roundToInt().coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                val canvas = Canvas(bmp)
                                canvas.drawColor(Color.WHITE)
                                p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                batchBitmaps.add(bmp)
                            }
                        }
                        if (batchBitmaps.isNotEmpty()) {
                            val jsonText = streamWithFailover(onProgressText = onProgressText) {
                                content {
                                    batchBitmaps.forEach { image(it) }
                                    text(extractionPrompt)
                                }
                            }
                            allDrafts.addAll(parseStructuredJsonList(jsonText, sourceType = "PDF"))
                        }
                    } finally {
                        batchBitmaps.forEach { if (!it.isRecycled) it.recycle() }
                    }
                    startIdx = endIdx
                }
            }
        }
        return mergeSubjectDrafts(allDrafts)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun isAppCheckOrAuthError(e: Exception): Boolean {
        val message = e.message.orEmpty().lowercase()
        return "app check" in message ||
            Regex("\\b(?:401|403)\\b").containsMatchIn(message) ||
            "permission denied" in message ||
            "unauthenticated" in message
    }

    private fun formatUserFacingError(e: Exception, isPdf: Boolean): String {
        val msg = e.message.orEmpty()
        return when {
            isAppCheckOrAuthError(e) ->
                "AI scanner access error (App Check / HTTP 403). Please ensure Firebase AI Logic is enabled for this build."
            msg.contains("429") || msg.contains("quota", ignoreCase = true) ->
                "Scanner is busy right now (rate limit). Please wait a moment and try again."
            msg.contains("timeout", ignoreCase = true) ->
                "Scanning timed out. Please try a clearer or smaller ${if (isPdf) "PDF" else "photo"}."
            e is IllegalArgumentException || e is IllegalStateException ->
                msg.ifBlank { "Could not read syllabus ${if (isPdf) "PDF" else "photo"}." }
            else ->
                msg.ifBlank { "Could not scan syllabus ${if (isPdf) "PDF" else "photo"}. Please try again." }
        }
    }

    private suspend fun streamWithFailover(
        onProgressText: (String) -> Unit,
        buildInput: () -> Content
    ): String {
        suspend fun runModel(model: GenerativeModel): String {
            val sb = StringBuilder()
            var chunkCount = 0
            model.generateContentStream(buildInput()).collect { chunk ->
                val part = chunk.text
                if (!part.isNullOrEmpty()) {
                    sb.append(part)
                    chunkCount++
                    if (chunkCount % 3 == 0) {
                        onProgressText("Detecting subjects & units... (${sb.length} chars)")
                    }
                }
            }
            return sb.toString().trim()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { runModel(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
            onProgressText("Retrying with fast backup scanner...")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over to gemini-3.5-flash-lite", e)
            onProgressText("Retrying with fast backup scanner...")
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { runModel(fallbackModel) }
    }

    /**
     * Parses Gemini's raw JSON response into a list of separate subjects.
     * Supports both the primary multi-subject `{ "subjects": [...] }` schema
     * and the legacy single-subject `{ "subjectName", "paperCode", "units": [...] }` format.
     */
    internal fun parseStructuredJsonList(rawJson: String, sourceType: String): List<ParsedSyllabusDraft> {
        val trimmed = rawJson.trim()
        if (trimmed.isBlank()) {
            throw IllegalStateException("Scanner returned an empty response. Please try again.")
        }
        val root = JSONObject(trimmed)
        val subjectsArr = root.optJSONArray("subjects")
        val results = mutableListOf<ParsedSyllabusDraft>()

        if (subjectsArr != null) {
            for (i in 0 until subjectsArr.length()) {
                val subjObj = subjectsArr.optJSONObject(i) ?: continue
                parseSingleSubjectObject(subjObj, sourceType, fallbackIndex = i + 1)?.let { results.add(it) }
            }
        } else if (root.has("units") || root.has("subjectName")) {
            parseSingleSubjectObject(root, sourceType, fallbackIndex = 1)?.let { results.add(it) }
        }

        return mergeSubjectDrafts(results)
    }

    /** Kept for direct single-subject parsing callers/tests. */
    internal fun parseStructuredJson(rawJson: String, sourceType: String): ParsedSyllabusDraft {
        return parseStructuredJsonList(rawJson, sourceType).firstOrNull()
            ?: throw IllegalStateException("No units were detected in the syllabus. Try a clearer image or PDF.")
    }

    private fun parseSingleSubjectObject(
        obj: JSONObject,
        sourceType: String,
        fallbackIndex: Int
    ): ParsedSyllabusDraft? {
        val subjectName = obj.optString("subjectName", "").trim()
            .ifBlank { "Subject $fallbackIndex" }
            .take(120)
        val paperCode = obj.optString("paperCode", "").trim().take(40)
        val unitsArr = obj.optJSONArray("units") ?: JSONArray()

        val units = mutableListOf<SyllabusUnit>()
        for (i in 0 until unitsArr.length()) {
            val uObj = unitsArr.optJSONObject(i) ?: continue
            val uId = "u${units.size + 1}"
            val uTitle = uObj.optString("title", "Unit ${units.size + 1}")
                .trim()
                .ifBlank { "Unit ${units.size + 1}" }
                .take(140)
            val subsArr = uObj.optJSONArray("subUnits")
            val subUnits = mutableListOf<SyllabusSubUnit>()
            if (subsArr != null) {
                for (j in 0 until subsArr.length()) {
                    val sTitle = subsArr.optString(j, "").trim().take(180)
                    if (sTitle.isNotBlank()) {
                        subUnits.add(
                            SyllabusSubUnit(
                                id = "${uId}_s${subUnits.size + 1}",
                                title = sTitle,
                                completed = false
                            )
                        )
                    }
                }
            }
            if (subUnits.isEmpty()) {
                subUnits.add(SyllabusSubUnit(id = "${uId}_s1", title = uTitle, completed = false))
            }
            units.add(SyllabusUnit(id = uId, title = uTitle, subUnits = subUnits))
        }

        if (units.isEmpty()) return null
        return ParsedSyllabusDraft(
            subjectName = subjectName,
            paperCode = paperCode,
            units = units,
            sourceType = sourceType
        )
    }

    /**
     * Merges subjects split across multiple PDF page batches (by normalized paperCode or subjectName)
     * while avoiding duplicate unit titles.
     */
    internal fun mergeSubjectDrafts(drafts: List<ParsedSyllabusDraft>): List<ParsedSyllabusDraft> {
        if (drafts.size <= 1) return drafts
        val grouped = LinkedHashMap<String, ParsedSyllabusDraft>()
        for (draft in drafts) {
            val codeKey = draft.paperCode.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
            val nameKey = draft.subjectName.trim().lowercase().replace(Regex("\\s+"), " ")
            val mergeKey = if (codeKey.isNotBlank()) "code:$codeKey" else "name:$nameKey"

            val existing = grouped[mergeKey]
            if (existing == null) {
                grouped[mergeKey] = draft
            } else {
                val seenUnits = existing.units.map { it.title.trim().lowercase() }.toMutableSet()
                val combinedUnits = existing.units.toMutableList()
                for (unit in draft.units) {
                    val normTitle = unit.title.trim().lowercase()
                    if (normTitle !in seenUnits) {
                        seenUnits.add(normTitle)
                        val newUid = "u${combinedUnits.size + 1}"
                        combinedUnits.add(
                            unit.copy(
                                id = newUid,
                                subUnits = unit.subUnits.mapIndexed { sIdx, s ->
                                    s.copy(id = "${newUid}_s${sIdx + 1}")
                                }
                            )
                        )
                    }
                }
                grouped[mergeKey] = existing.copy(
                    paperCode = existing.paperCode.ifBlank { draft.paperCode },
                    units = combinedUnits
                )
            }
        }
        return grouped.values.toList()
    }

    private fun decodeOrientedScaledBitmap(context: Context, uri: Uri, maxDimPx: Int): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    val maxSide = max(info.size.width, info.size.height)
                    if (maxSide > maxDimPx) {
                        val scale = maxDimPx.toFloat() / maxSide.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).roundToInt().coerceAtLeast(1),
                            (info.size.height * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                }
            } else {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                } ?: return null

                val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
                var sampleSize = 1
                while (maxSide / sampleSize > maxDimPx) sampleSize *= 2

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return null

                val rotationDeg = context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f

                if (rotationDeg == 0f) {
                    decoded
                } else {
                    val mat = Matrix().apply { postRotate(rotationDeg) }
                    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, mat, true)
                    if (rotated !== decoded) decoded.recycle()
                    rotated
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode syllabus image URI=$uri: ${e.message}")
            null
        }
    }

    /** Returns null if the PDF exceeds [maxBytes] (so caller seamlessly uses PdfRenderer fallback). */
    private fun readUriBytesLimited(context: Context, uri: Uri, maxBytes: Int): ByteArray? {
        return context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    Log.w(TAG, "PDF exceeds inline limit ($maxBytes bytes); switching to PdfRenderer fallback")
                    return null
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } ?: throw IllegalArgumentException("Could not open the selected PDF file.")
    }
}
