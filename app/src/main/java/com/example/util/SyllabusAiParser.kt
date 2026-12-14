package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.model.SyllabusSubUnit
import com.example.data.model.SyllabusUnit
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class ParsedSyllabusDraft(
    val subjectName: String,
    val paperCode: String,
    val units: List<SyllabusUnit>,
    val sourceType: String // PHOTO or PDF
)

/**
 * Digitalizes college syllabus Photos and PDFs into structured Subject -> Unit -> Sub-unit hierarchy
 * using Firebase AI Logic (`gemini-4-hydrogen` with automatic failover to `gemini-3.5-flash-lite`).
 */
object SyllabusAiParser {
    private const val TAG = "SyllabusAiParser"
    private const val MAX_PDF_BYTES = 18 * 1024 * 1024 // 18 MB safe inline limit
    private const val MAX_IMAGE_DIM = 1600

    private val syllabusResponseSchema: Schema = Schema.obj(
        mapOf(
            "subjectName" to Schema.string("Official subject or paper title from the syllabus"),
            "paperCode" to Schema.string("Optional paper or course code, or empty string if absent"),
            "units" to Schema.array(
                Schema.obj(
                    mapOf(
                        "title" to Schema.string("Unit or chapter heading, e.g., Unit 1: Electrostatics"),
                        "subUnits" to Schema.array(
                            Schema.string("Individual topic or sub-unit checklist item under this unit")
                        )
                    )
                )
            )
        )
    )

    private val extractionPrompt = """
        You are an academic college syllabus digitizer.
        Analyze the attached syllabus image or PDF (it may be in English, Hindi, or Hinglish).
        Extract the exact structured hierarchy:
        1) subjectName: the main Subject or Paper Name.
        2) paperCode: course/paper code if printed (else "").
        3) units: every Unit / Module / Section in order, each with:
           - title: concise Unit heading (e.g., "Unit 1: Thermodynamics").
           - subUnits: break comma-separated or bullet-listed topics into clean, bite-sized study sub-units so a college student can tick them off one by one.
        Keep original Hindi or English wording accurately. Do not invent unrelated chapters.
        Return ONLY valid JSON matching the schema.
    """.trimIndent()

    private fun buildModel(modelName: String, thinkingLevel: ThinkingLevel): GenerativeModel {
        return Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = syllabusResponseSchema
                temperature = 0.2f
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            }
        )
    }

    suspend fun parseFromPhotoUri(
        context: Context,
        imageUri: Uri,
        onProgressText: (String) -> Unit = {}
    ): Result<ParsedSyllabusDraft> = withContext(Dispatchers.IO) {
        runCatching {
            onProgressText("Preparing syllabus image...")
            val bitmap = decodeScaledBitmap(context, imageUri)
                ?: throw IllegalArgumentException("Could not read the selected image. Please try another photo.")
            try {
                onProgressText("Reading Subject, Units & Sub-units...")
                val jsonText = streamWithFailover(
                    onProgressText = onProgressText,
                    buildInput = {
                        content {
                            image(bitmap)
                            text(extractionPrompt)
                        }
                    }
                )
                parseStructuredJson(jsonText, sourceType = "PHOTO")
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
    }

    suspend fun parseFromPdfUri(
        context: Context,
        pdfUri: Uri,
        onProgressText: (String) -> Unit = {}
    ): Result<ParsedSyllabusDraft> = withContext(Dispatchers.IO) {
        runCatching {
            onProgressText("Reading syllabus PDF...")
            val pdfBytes = readUriBytesLimited(context, pdfUri, MAX_PDF_BYTES)
                ?: throw IllegalArgumentException("Could not open the selected PDF file.")
            if (pdfBytes.isEmpty()) {
                throw IllegalArgumentException("The selected PDF appears to be empty.")
            }
            onProgressText("Extracting Subject, Units & Sub-units from PDF...")
            val jsonText = streamWithFailover(
                onProgressText = onProgressText,
                buildInput = {
                    content {
                        inlineData(pdfBytes, "application/pdf")
                        text(extractionPrompt)
                    }
                }
            )
            parseStructuredJson(jsonText, sourceType = "PDF")
        }
    }

    private suspend fun streamWithFailover(
        onProgressText: (String) -> Unit,
        buildInput: () -> com.google.firebase.ai.type.Content
    ): String {
        suspend fun runModel(modelName: String, level: ThinkingLevel): String {
            val model = buildModel(modelName, level)
            val sb = StringBuilder()
            var chunkCount = 0
            model.generateContentStream(buildInput()).collect { chunk ->
                chunk.text?.let { part ->
                    sb.append(part)
                    chunkCount++
                    if (chunkCount % 3 == 0) {
                        onProgressText("Structuring units & topics... (${sb.length} chars)")
                    }
                }
            }
            return sb.toString().trim()
        }

        return try {
            runModel("gemini-4-hydrogen", ThinkingLevel.LOW)
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            val retryable = e is QuotaExceededException ||
                e is ServerException ||
                msg.contains("429") ||
                msg.contains("503") ||
                msg.contains("500") ||
                msg.contains("overloaded", ignoreCase = true) ||
                msg.contains("unavailable", ignoreCase = true)
            if (retryable) {
                Log.w(TAG, "Primary model busy (${e.message}); failing over to gemini-3.5-flash-lite")
                onProgressText("Retrying with fast backup scanner...")
                runModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
            } else {
                throw e
            }
        }
    }

    internal fun parseStructuredJson(rawJson: String, sourceType: String): ParsedSyllabusDraft {
        val cleaned = rawJson
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val obj = JSONObject(cleaned)
        val subjectName = obj.optString("subjectName", "").trim().ifBlank { "Scanned Subject" }.take(120)
        val paperCode = obj.optString("paperCode", "").trim().take(40)
        val unitsArr = obj.optJSONArray("units")
            ?: throw IllegalStateException("No units were detected in the syllabus. Try a clearer image or PDF.")

        val units = mutableListOf<SyllabusUnit>()
        for (i in 0 until unitsArr.length()) {
            val uObj = unitsArr.optJSONObject(i) ?: continue
            val uId = "u${i + 1}"
            val uTitle = uObj.optString("title", "Unit ${i + 1}").trim().ifBlank { "Unit ${i + 1}" }.take(140)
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
        if (units.isEmpty()) {
            throw IllegalStateException("Could not find any units or topics in this file.")
        }
        return ParsedSyllabusDraft(
            subjectName = subjectName,
            paperCode = paperCode,
            units = units,
            sourceType = sourceType
        )
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null

        val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        while (maxDim / sampleSize > MAX_IMAGE_DIM) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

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
                    throw IllegalArgumentException("PDF file is larger than 18 MB. Please select a smaller syllabus PDF.")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
    }
}
