/**
 * File:         ImagesRoutingTest.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * What this tests:
 *   Uploading a PNG and downloading it again, overwriting, rejecting bad input
 *   (not a PNG, empty, unsafe ids), and 404 for missing images.
 *
 * How to run:
 *   ./gradlew test (in the server folder)
 */
package com.example

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ImagesRoutingTest {

    private val uploadsDir: File = Files.createTempDirectory("uploads-test").toFile()

    /** A tiny fake PNG: the real 8-byte signature followed by some data. */
    private fun png(vararg data: Byte) =
        byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + data

    private fun ApplicationTestBuilder.setUpImages() {
        application {
            install(ContentNegotiation) { json() }
            routing { imageRoutes(uploadsDir) }
        }
    }

    private suspend fun ApplicationTestBuilder.upload(path: String, bytes: ByteArray) =
        client.post(path) {
            contentType(ContentType.Image.PNG)
            setBody(bytes)
        }

    @AfterTest
    fun cleanUp() {
        uploadsDir.deleteRecursively()
    }

    @Test
    fun `upload returns a url and the image can be downloaded`() = testApplication {
        setUpImages()
        val image = png(1, 2, 3)

        val response = upload("/images/user1/42", image)

        assertEquals(HttpStatusCode.Created, response.status)
        val url = Json.decodeFromString<ImageUploadResponse>(response.bodyAsText()).url
        assertTrue(url.contains("/images/user1/42.png?v="), url)

        val download = client.get("/images/user1/42.png")
        assertEquals(HttpStatusCode.OK, download.status)
        assertContentEquals(image, download.readRawBytes())
    }

    @Test
    fun `uploading again overwrites the image`() = testApplication {
        setUpImages()
        upload("/images/user1/7", png(1))

        upload("/images/user1/7", png(9, 9))

        assertContentEquals(png(9, 9), client.get("/images/user1/7.png").readRawBytes())
    }

    @Test
    fun `non png is rejected`() = testApplication {
        setUpImages()

        val response = upload("/images/user1/1", "not an image".toByteArray())

        assertEquals(HttpStatusCode.UnsupportedMediaType, response.status)
    }

    @Test
    fun `empty body is rejected`() = testApplication {
        setUpImages()

        assertEquals(HttpStatusCode.BadRequest, upload("/images/user1/1", ByteArray(0)).status)
    }

    @Test
    fun `unsafe ids are rejected`() = testApplication {
        setUpImages()

        assertEquals(HttpStatusCode.BadRequest, upload("/images/bad.id/1", png(1)).status)
        assertEquals(HttpStatusCode.BadRequest, upload("/images/user1/a.b", png(1)).status)
    }

    @Test
    fun `missing image returns 404`() = testApplication {
        setUpImages()

        assertEquals(HttpStatusCode.NotFound, client.get("/images/nobody/1.png").status)
    }
}
