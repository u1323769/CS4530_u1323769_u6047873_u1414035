/**
 * File:         ImageServerClientTest.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * What this tests (with a fake server, MockWebServer):
 *   - Upload sends the PNG to /images/{userId}/{drawingId} and returns the URL
 *   - Download returns the image bytes
 *   - Server errors, missing images, bad replies, and an unreachable server
 *     become ImageServerException with a readable message
 *
 * How to run:
 *   ./gradlew testDebugUnitTest, or right-click > Run
 */
package com.example.drawingapp.data

import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class ImageServerClientTest {

    private lateinit var server: MockWebServer
    private lateinit var store: ServerImageStore
    private val png = byteArrayOf(1, 2, 3, 4)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        store = ServerImageStore(
            baseUrl = server.url("/").toString(),
            ioDispatcher = UnconfinedTestDispatcher()
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    /** Runs [block] and returns the ImageServerException it throws. */
    private suspend fun failureOf(block: suspend () -> Unit): ImageServerException {
        try {
            block()
        } catch (e: ImageServerException) {
            return e
        }
        fail("Expected ImageServerException")
        throw AssertionError()
    }

    // ---------- Upload ----------

    @Test
    fun upload_sendsPngToRightPath_andReturnsUrl() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"url":"http://10.0.2.2:8080/images/uid1/5.png?v=1"}"""))

        val url = store.upload("uid1", 5L, png)

        assertEquals("http://10.0.2.2:8080/images/uid1/5.png?v=1", url)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/images/uid1/5", request.path)
        assertEquals("image/png", request.getHeader("Content-Type"))
        assertArrayEquals(png, request.body.readByteArray())
    }

    @Test
    fun upload_serverError_throwsReadableMessage() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))

        val e = failureOf { store.upload("uid1", 5L, png) }

        assertEquals("The image server had a problem (error 500).", e.message)
    }

    @Test
    fun upload_tooLarge_throwsReadableMessage() = runTest {
        server.enqueue(MockResponse().setResponseCode(413))

        val e = failureOf { store.upload("uid1", 5L, png) }

        assertEquals("This drawing is too large to upload.", e.message)
    }

    @Test
    fun upload_unexpectedReply_throws() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody("not json"))

        val e = failureOf { store.upload("uid1", 5L, png) }

        assertEquals("The image server sent an unexpected reply.", e.message)
    }

    // ---------- Download ----------

    @Test
    fun download_returnsImageBytes() = runTest {
        server.enqueue(MockResponse().setBody(Buffer().write(png)))

        val bytes = store.download(server.url("/images/uid1/5.png").toString())

        assertArrayEquals(png, bytes)
        assertEquals("GET", server.takeRequest().method)
    }

    @Test
    fun download_missingImage_throwsNotFoundMessage() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))

        val e = failureOf { store.download(server.url("/images/uid1/9.png").toString()) }

        assertEquals("That image no longer exists.", e.message)
    }

    // ---------- Server not running ----------

    @Test
    fun serverNotRunning_throwsCantReachMessage() = runTest {
        val url = server.url("/images/uid1/5.png").toString()
        server.shutdown()

        val e = failureOf { store.download(url) }

        assertTrue(e.message!!.startsWith("Can't reach the image server"))
    }
}
