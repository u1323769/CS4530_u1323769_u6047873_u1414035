/**
 * File:         ImagesRouting.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * Purpose:
 *   Image storage for the Drawing App, used instead of Firebase Storage.
 *   The app uploads a drawing's PNG here and saves the returned URL in Firestore.
 *
 * Routes:
 *   POST /images/{userId}/{drawingId}   body = PNG bytes  ->  201 {"url": "..."}
 *   GET  /images/{userId}/{fileName}    -> the PNG (404 if missing)
 *
 * Notes:
 *   - Files are saved on disk in uploads/{userId}/{drawingId}.png (not in the
 *     database): files in storage, details in Firestore.
 *   - Uploading the same drawing again overwrites it. The URL gets ?v=<time>
 *     so the app doesn't show an old cached copy.
 *   - Only letters, numbers, - and _ are allowed in ids, so a request can't
 *     reach files outside uploads/.
 */
package com.example

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.request.host
import io.ktor.server.request.port
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import java.io.File

/** What POST /images returns. */
@Serializable
data class ImageUploadResponse(val url: String)

/** Largest image accepted (5 MB), same limit the app was designed around. */
const val MAX_IMAGE_BYTES = 5 * 1024 * 1024

private val SAFE_NAME = Regex("^[A-Za-z0-9_-]{1,128}$")
private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

/** Registered in application.yaml. Images are saved under ./uploads (where the server runs). */
fun Application.configureImages() {
    routing {
        imageRoutes(File("uploads"))
    }
}

/** The image routes, with the folder passed in so tests can use a temporary one. */
fun Route.imageRoutes(uploadsDir: File) {

    post("/images/{userId}/{drawingId}") {
        val userId = call.parameters["userId"]?.takeIf { SAFE_NAME.matches(it) }
        val drawingId = call.parameters["drawingId"]?.takeIf { SAFE_NAME.matches(it) }
        if (userId == null || drawingId == null) {
            return@post call.respond(HttpStatusCode.BadRequest, "Invalid user or drawing id")
        }

        val bytes = call.receive<ByteArray>()
        when {
            bytes.isEmpty() ->
                return@post call.respond(HttpStatusCode.BadRequest, "No image data")
            bytes.size > MAX_IMAGE_BYTES ->
                return@post call.respond(HttpStatusCode.PayloadTooLarge, "Image is larger than 5 MB")
            !isPng(bytes) ->
                return@post call.respond(HttpStatusCode.UnsupportedMediaType, "Only PNG images are accepted")
        }

        val userDir = File(uploadsDir, userId).apply { mkdirs() }
        File(userDir, "$drawingId.png").writeBytes(bytes)

        // Build the URL from the address the app used, e.g. http://10.0.2.2:8080 from the emulator
        val url = "http://${call.request.host()}:${call.request.port()}" +
            "/images/$userId/$drawingId.png?v=${System.currentTimeMillis()}"
        call.respond(HttpStatusCode.Created, ImageUploadResponse(url))
    }

    get("/images/{userId}/{fileName}") {
        val userId = call.parameters["userId"]?.takeIf { SAFE_NAME.matches(it) }
        val drawingId = call.parameters["fileName"]?.removeSuffix(".png")?.takeIf { SAFE_NAME.matches(it) }
        val file = if (userId != null && drawingId != null) File(File(uploadsDir, userId), "$drawingId.png") else null

        if (file == null || !file.isFile) {
            return@get call.respond(HttpStatusCode.NotFound, "Image not found")
        }
        call.respondBytes(file.readBytes(), ContentType.Image.PNG)
    }
}

/** True if the bytes start with the 8-byte PNG signature. */
fun isPng(bytes: ByteArray): Boolean =
    bytes.size >= PNG_SIGNATURE.size && PNG_SIGNATURE.indices.all { bytes[it] == PNG_SIGNATURE[it] }
