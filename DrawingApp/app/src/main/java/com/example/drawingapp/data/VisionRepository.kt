/**
 * File:         VisionRepository.kt
 * Owner:        Caroline
 * Phase:        3
 *
 * Middle layer between the ViewModel and the Gemini API
 * (ViewModel -> Repository -> Gemini API). Reads the image, sends it to
 * Gemini with a prompt asking for the objects in it, and returns the
 * detected objects (name, confidence, bounding box).
 */
package com.example.drawingapp.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.drawingapp.BuildConfig
import com.example.drawingapp.model.DetectedObject
import com.example.drawingapp.vision.GeminiContent
import com.example.drawingapp.vision.GeminiErrorResponse
import com.example.drawingapp.vision.GeminiGenerationConfig
import com.example.drawingapp.vision.GeminiInlineData
import com.example.drawingapp.vision.GeminiPart
import com.example.drawingapp.vision.GeminiRequest
import com.example.drawingapp.vision.GeminiSchema
import com.example.drawingapp.vision.VisionApiClient
import com.example.drawingapp.vision.VisionApiService
import com.example.drawingapp.vision.VisionResponseMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.ByteArrayOutputStream
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.math.max

/** The API answered, but reported a problem (bad key, blocked request, unreadable answer, ...). */
class VisionApiException(message: String) : Exception(message)

class VisionRepository internal constructor(
    private val api: VisionApiService,
    private val readImage: (String) -> ByteArray,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val model: String = VisionApiClient.MODEL
) {

    /**
     * Sends the image to Gemini and asks it to find the objects in it.
     * Success: the detected objects, highest confidence first.
     * Failure: why it didn't work.
     */
    @OptIn(ExperimentalEncodingApi::class)
    suspend fun analyze(imagePath: String): Result<List<DetectedObject>> =
        withContext(ioDispatcher) {
            try {
                val bytes = readImage(imagePath)
                val response = api.generateContent(model, buildRequest(Base64.encode(bytes)))

                // The HTTP call can succeed but the answer can still be unusable
                val apiError = VisionResponseMapper.errorMessage(response)
                if (apiError != null) {
                    Result.failure(VisionApiException(apiError))
                } else {
                    Result.success(VisionResponseMapper.toDetectedObjects(response))
                }
            } catch (e: CancellationException) {
                throw e // leaving the screen cancels the call; don't treat that as an error
            } catch (e: HttpException) {
                Result.failure(VisionApiException(httpErrorMessage(e)))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** Turns an HTTP error into Google's own explanation, e.g. "Gemini API error 403: API key not valid." */
    private fun httpErrorMessage(e: HttpException): String {
        val googleMessage = try {
            e.response()?.errorBody()?.string()
                ?.let { VisionApiClient.json.decodeFromString(GeminiErrorResponse.serializer(), it) }
                ?.error?.message
        } catch (ignored: Exception) {
            null
        }
        return if (googleMessage.isNullOrBlank()) "Gemini API error ${e.code()}"
        else "Gemini API error ${e.code()}: $googleMessage"
    }

    companion object {
        @Volatile
        private var INSTANCE: VisionRepository? = null

        /** Returns the one shared VisionRepository, creating it the first time. */
        fun getInstance(context: Context): VisionRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: VisionRepository(
                    api = VisionApiClient.create(BuildConfig.VISION_API_KEY),
                    readImage = { path -> loadScaledJpeg(path) }
                ).also { INSTANCE = it }
            }
    }
}

/**
 * Reads an image file and shrinks it so its longest side is about [maxSide]
 * pixels, as JPEG bytes. Keeps uploads small and fast (the API limits request size).
 */
private fun loadScaledJpeg(path: String, maxSide: Int = 1024): ByteArray {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Can't read image: $path" }

    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2

    val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: throw IllegalArgumentException("Can't read image: $path")

    return ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        out.toByteArray()
    }
}

/** What we ask Gemini to do with the image. */
internal const val DETECTION_PROMPT =
    "Detect the prominent objects in this image (at most 10). " +
    "For each object return: label (a short common name, e.g. \"Dog\"), " +
    "confidence (how sure you are, from 0.0 to 1.0), and " +
    "box_2d as [ymin, xmin, ymax, xmax] normalized to 0-1000. " +
    "If there are no recognizable objects, return an empty list."

/** The shape Gemini's JSON answer must have: a list of {label, confidence, box_2d}. */
private val detectionSchema = GeminiSchema(
    type = "ARRAY",
    items = GeminiSchema(
        type = "OBJECT",
        properties = mapOf(
            "label" to GeminiSchema(type = "STRING"),
            "confidence" to GeminiSchema(type = "NUMBER"),
            "box_2d" to GeminiSchema(type = "ARRAY", items = GeminiSchema(type = "INTEGER"))
        ),
        required = listOf("label", "confidence", "box_2d")
    )
)

/** Builds the request: our prompt + the image (JPEG, base64), asking for a JSON answer. */
internal fun buildRequest(base64Jpeg: String) = GeminiRequest(
    contents = listOf(
        GeminiContent(
            parts = listOf(
                GeminiPart(inlineData = GeminiInlineData(mimeType = "image/jpeg", data = base64Jpeg)),
                GeminiPart(text = DETECTION_PROMPT)
            )
        )
    ),
    generationConfig = GeminiGenerationConfig(responseSchema = detectionSchema)
)
