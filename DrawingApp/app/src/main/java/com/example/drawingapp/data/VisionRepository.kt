/**
 * File:         VisionRepository.kt
 * Owner:        Caroline
 * Phase:        3
 *
 * Middle layer between the ViewModel and the Vision API
 * (ViewModel -> Repository -> Vision API). Reads the image, sends it to
 * the API, and returns the detected objects.
 */
package com.example.drawingapp.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.drawingapp.BuildConfig
import com.example.drawingapp.model.DetectedObject
import com.example.drawingapp.vision.AnnotateImageRequest
import com.example.drawingapp.vision.Feature
import com.example.drawingapp.vision.VisionApiClient
import com.example.drawingapp.vision.VisionApiService
import com.example.drawingapp.vision.VisionImage
import com.example.drawingapp.vision.VisionRequest
import com.example.drawingapp.vision.VisionResponseMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.math.max

/** The API answered, but reported a problem with the image */
class VisionApiException(message: String) : Exception(message)

class VisionRepository internal constructor(
    private val api: VisionApiService,
    private val readImage: (String) -> ByteArray,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    /**
     * Sends the image to the Vision API.
     * Success: the detected objects, highest confidence first.
     * Failure: why it didn't work.
     */
    @OptIn(ExperimentalEncodingApi::class)
    suspend fun analyze(imagePath: String): Result<List<DetectedObject>> =
        withContext(ioDispatcher) {
            try {
                val bytes = readImage(imagePath)
                val request = VisionRequest(
                    requests = listOf(
                        AnnotateImageRequest(
                            image = VisionImage(content = Base64.encode(bytes)),
                            features = listOf(Feature())
                        )
                    )
                )

                val response = api.annotate(request)

                // The HTTP call can succeed but still report an error for the image
                val apiError = VisionResponseMapper.errorMessage(response)
                if (apiError != null) {
                    Result.failure(VisionApiException(apiError))
                } else {
                    Result.success(VisionResponseMapper.toDetectedObjects(response))
                }
            } catch (e: CancellationException) {
                throw e // leaving the screen cancels the call; don't treat that as an error
            } catch (e: Exception) {
                Result.failure(e)
            }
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
