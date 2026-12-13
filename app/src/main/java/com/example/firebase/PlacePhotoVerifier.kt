package com.example.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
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
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val TAG = "PlacePhotoVerifier"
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

data class PlacePhotoVerificationResult(
    val matches: Boolean,
    val confidencePercent: Int,
    val detectedSubject: String,
    val reason: String,
    val savedPhotoLabel: String
)

sealed interface PhotoVerificationUiState {
    data object Idle : PhotoVerificationUiState
    data class Verifying(val targetPlaceName: String) : PhotoVerificationUiState
    data class Verified(val result: PlacePhotoVerificationResult) : PhotoVerificationUiState
    data class Mismatch(val result: PlacePhotoVerificationResult) : PhotoVerificationUiState
    data class Error(val message: String) : PhotoVerificationUiState
}

object PlacePhotoVerifier {

    private val verificationSchema = Schema.obj(
        properties = mapOf(
            "matches" to Schema.boolean(
                description = "True if the photo genuinely depicts the target Indian place, monument, temple, beach, waterfall, hill, or landmark (or unmistakable architecture/signage/view of it); false if it shows a different place, unrelated object, indoor room, meme, screenshot, or completely different landmark."
            ),
            "confidencePercent" to Schema.integer(
                description = "Integer confidence from 0 to 100."
            ),
            "detectedSubject" to Schema.string(
                description = "Short 3-12 word description of what is visibly shown in the uploaded photo."
            ),
            "reason" to Schema.string(
                description = "Concise 1-2 sentence explanation for the traveler explaining why this photo matches or does not match the target place."
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = verificationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            "You are a strict yet fair travel passport photo verifier for Indian destinations. " +
                "Given a traveler's uploaded photo and a target destination in India, determine whether the photo actually shows that place (its architecture, temple gopuram, fort walls, waterfall, dam, beach, lake, mountain viewpoint, or official place signboard). " +
                "If it clearly shows a different landmark, a generic selfie/wall/food/pet/document without the landmark, or a different place in India/world, set matches=false and clearly explain what was detected instead."
        )
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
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

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun verifyUploadedPhoto(
        context: Context,
        photoUri: Uri,
        placeName: String,
        city: String,
        stateName: String,
        categoryLabel: String
    ): PlacePhotoVerificationResult {
        val (bitmap, savedLabel) = withContext(Dispatchers.IO) {
            val decoded = decodeScaledBitmap(context, photoUri, maxDimensionPx = 1024)
                ?: throw IllegalArgumentException("Unable to read the selected image. Please pick another photo.")
            val fileName = saveBitmapToPassportStorage(context, decoded)
                ?: throw IllegalStateException("Could not prepare the uploaded image for verification.")
            decoded to "local:$fileName"
        }

        try {
            val prompt = content {
                image(bitmap)
                text(
                    buildString {
                        appendLine("Target Place to Verify:")
                        appendLine("- Name: $placeName")
                        if (city.isNotBlank()) appendLine("- City / Town: $city")
                        if (stateName.isNotBlank()) appendLine("- State / UT: $stateName")
                        if (categoryLabel.isNotBlank()) appendLine("- Category: $categoryLabel")
                        appendLine()
                        appendLine("Does this uploaded image depict \"$placeName\"? Return JSON matching the schema.")
                    }
                )
            }

            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                throw IllegalStateException("Verification service returned an empty response. Please try again.")
            }

            return parseVerificationJson(rawJson, savedLabel).also { parsed ->
                if (!parsed.matches) {
                    deleteLocalStampPhoto(context, savedLabel)
                }
            }
        } catch (e: Exception) {
            deleteLocalStampPhoto(context, savedLabel)
            throw e
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    internal fun parseVerificationJson(
        rawJson: String,
        savedPhotoLabel: String
    ): PlacePhotoVerificationResult {
        val obj = JSONObject(rawJson)
        val matches = obj.getBoolean("matches")
        val confidence = obj.optInt("confidencePercent", if (matches) 85 else 15).coerceIn(0, 100)
        val detectedSubject = obj.optString("detectedSubject", "Unrecognized scene").ifBlank { "Unrecognized scene" }
        val reason = obj.optString(
            "reason",
            if (matches) "Photo visually matches the target destination."
            else "Photo does not appear to match the target destination."
        )
        return PlacePhotoVerificationResult(
            matches = matches,
            confidencePercent = confidence,
            detectedSubject = detectedSubject,
            reason = reason,
            savedPhotoLabel = if (matches) savedPhotoLabel else ""
        )
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDimensionPx: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var inSampleSize = 1
        while ((origW / inSampleSize) > maxDimensionPx * 2 || (origH / inSampleSize) > maxDimensionPx * 2) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val sampled = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val maxSide = maxOf(sampled.width, sampled.height)
        if (maxSide <= maxDimensionPx) return sampled

        val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
        val targetW = (sampled.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (sampled.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(sampled, targetW, targetH, true)
        if (scaled !== sampled) {
            sampled.recycle()
        }
        return scaled
    }

    private fun saveBitmapToPassportStorage(context: Context, bitmap: Bitmap): String? {
        return runCatching {
            val dir = File(context.filesDir, "passport_photos").apply { mkdirs() }
            val fileName = "stamp_${System.currentTimeMillis()}.jpg"
            val target = File(dir, fileName)
            FileOutputStream(target).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            fileName
        }.getOrNull()
    }

    private fun deleteLocalStampPhoto(context: Context, photoLabel: String) {
        if (!photoLabel.startsWith("local:")) return
        val fileName = photoLabel.removePrefix("local:").trim()
        if (fileName.isBlank()) return
        runCatching {
            File(File(context.filesDir, "passport_photos"), fileName).delete()
        }
    }
}
