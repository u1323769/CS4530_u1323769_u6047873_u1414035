/**
 * File:         VisionRepositoryTest.kt
 * Owner:        Caroline
 * Phase:        3
 *
 * Tests: API communication using a fake server (MockWebServer):
 */
package com.example.drawingapp.data

import com.example.drawingapp.vision.VisionApiClient
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class VisionRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: VisionRepository
    private val imageBytes = byteArrayOf(1, 2, 3)   // base64 = "AQID"
    private var imageReadFails = false

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        repo = VisionRepository(
            api = VisionApiClient.create(apiKey = "test-key", baseUrl = server.url("/").toString()),
            readImage = { if (imageReadFails) throw IOException("missing file") else imageBytes }
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun respond(code: Int = 200, body: String) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(body))
    }

    private val oneDogJson = """
        {"responses":[{"localizedObjectAnnotations":[
          {"mid":"/m/0bt9lr","name":"Dog","score":0.92,
           "boundingPoly":{"normalizedVertices":[
             {"x":0.1,"y":0.2},{"x":0.6,"y":0.2},{"x":0.6,"y":0.9},{"x":0.1,"y":0.9}]}}
        ]}]}
    """.trimIndent()

    @Test
    fun `request goes to annotate with key image and feature`() = runTest {
        respond(body = oneDogJson)

        repo.analyze("any/path.png")

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertTrue(request.path!!.startsWith("/v1/images:annotate"))
        assertEquals("test-key", request.requestUrl!!.queryParameter("key"))
        val body = request.body.readUtf8()
        assertTrue("image should be base64", body.contains("\"content\":\"AQID\""))
        assertTrue("should ask for objects", body.contains("OBJECT_LOCALIZATION"))
    }

    // ---------- Success ----------

    @Test
    fun `successful response returns detected objects`() = runTest {
        respond(body = oneDogJson)

        val result = repo.analyze("any/path.png")

        assertTrue(result.isSuccess)
        val dog = result.getOrThrow().single()
        assertEquals("Dog", dog.name)
        assertEquals(0.92f, dog.confidence, 0.001f)
        assertEquals(0.1f, dog.left, 0.001f)
        assertEquals(0.2f, dog.top, 0.001f)
        assertEquals(0.6f, dog.right, 0.001f)
        assertEquals(0.9f, dog.bottom, 0.001f)
    }

    @Test
    fun `several objects come back highest confidence first`() = runTest {
        respond(body = """
            {"responses":[{"localizedObjectAnnotations":[
              {"name":"Cat","score":0.55,"boundingPoly":{"normalizedVertices":[{"x":0.1,"y":0.1},{"x":0.3,"y":0.3}]}},
              {"name":"Dog","score":0.91,"boundingPoly":{"normalizedVertices":[{"x":0.4,"y":0.4},{"x":0.8,"y":0.8}]}}
            ]}]}
        """.trimIndent())

        val names = repo.analyze("any/path.png").getOrThrow().map { it.name }

        assertEquals(listOf("Dog", "Cat"), names)
    }

    @Test
    fun `no detections returns an empty list`() = runTest {
        respond(body = """{"responses":[{}]}""")

        val result = repo.analyze("any/path.png")

        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isEmpty())
    }

    @Test
    fun `unknown extra fields in the response are ignored`() = runTest {
        respond(body = """{"responses":[{"labelAnnotations":[{"description":"Pet"}]}],"somethingNew":1}""")

        assertTrue(repo.analyze("any/path.png").isSuccess)
    }

    @Test
    fun `server error returns a failure`() = runTest {
        respond(code = 500, body = "Internal error")

        assertTrue(repo.analyze("any/path.png").isFailure)
    }

    @Test
    fun `bad api key returns a failure`() = runTest {
        respond(code = 403, body = """{"error":{"code":403,"message":"API key not valid."}}""")

        assertTrue(repo.analyze("any/path.png").isFailure)
    }

    @Test
    fun `broken json returns a failure`() = runTest {
        respond(body = "this is not json")

        assertTrue(repo.analyze("any/path.png").isFailure)
    }

    @Test
    fun `error reported inside a 200 response returns a failure`() = runTest {
        respond(body = """{"responses":[{"error":{"code":3,"message":"Bad image data."}}]}""")

        val result = repo.analyze("any/path.png")

        assertTrue(result.isFailure)
        assertEquals("Bad image data.", result.exceptionOrNull()!!.message)
    }

    @Test
    fun `unreadable image returns a failure and sends nothing`() = runTest {
        imageReadFails = true

        val result = repo.analyze("missing.png")

        assertTrue(result.isFailure)
        assertEquals(0, server.requestCount)
    }
}
