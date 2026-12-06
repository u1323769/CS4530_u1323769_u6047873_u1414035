/**
 * File:         ImageServerClient.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * Uploads and downloads drawing images on the class Ktor server (server/ in
 * this repo), which replaces Firebase Storage. Firestore still keeps the
 * details (title, owner, shares) and the image URL this returns.
 */
package com.example.drawingapp.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** Where drawing images are kept. */
interface ImageStore {

    /** Uploads a PNG and returns the URL to load it from. */
    suspend fun upload(userId: String, drawingId: Long, png: ByteArray): String

    /** Downloads the image at [url]. */
    suspend fun download(url: String): ByteArray
}

/** The server answered with an error, or couldn't be reached. The message is ready to show. */
class ImageServerException(message: String, cause: Throwable? = null) : Exception(message, cause)

class ServerImageStore(
    baseUrl: String,
    private val client: OkHttpClient = defaultClient(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ImageStore {

    private val baseUrl = baseUrl.trimEnd('/')

    @Serializable
    private data class UploadResponse(val url: String)

    override suspend fun upload(userId: String, drawingId: Long, png: ByteArray): String =
        withContext(ioDispatcher) {
            val request = Request.Builder()
                .url("$baseUrl/images/${encode(userId)}/$drawingId")
                .post(png.toRequestBody(PNG))
                .build()
            val body = execute(request).decodeToString()
            try {
                json.decodeFromString(UploadResponse.serializer(), body).url
            } catch (e: Exception) {
                throw ImageServerException("The image server sent an unexpected reply.", e)
            }
        }

    override suspend fun download(url: String): ByteArray =
        withContext(ioDispatcher) {
            execute(Request.Builder().url(url).get().build())
        }

    /** Runs the request and returns the body, or throws ImageServerException with a readable message. */
    private fun execute(request: Request): ByteArray =
        try {
            client.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> response.body?.bytes() ?: ByteArray(0)
                    response.code == 404 -> throw ImageServerException("That image no longer exists.")
                    response.code == 413 -> throw ImageServerException("This drawing is too large to upload.")
                    else -> throw ImageServerException("The image server had a problem (error ${response.code}).")
                }
            }
        } catch (e: ImageServerException) {
            throw e
        } catch (e: IOException) {
            android.util.Log.e("ImageServer", "Request to ${request.url} failed", e)
            throw ImageServerException(
                "Can't reach the image server. Make sure it's running and try again.", e
            )
        }

    companion object {
        private val PNG = "image/png".toMediaType()
        private val json = Json { ignoreUnknownKeys = true }

        private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")

        private fun defaultClient() = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
