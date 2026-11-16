/**
 * File:         VisionRepositoryTest.kt
 * Owner:        Caroline
 * Phase:        3
 *
 * Tests: API communication with Gemini using a fake server (MockWebServer):
 * what we send, parsing good answers, and every kind of failure.
 */
package com.example.drawingapp.data

import com.example.drawingapp.vision.VisionApiClient
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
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

    /** A real-shaped Gemini response whose answer text is [answer]. */
    private fun geminiAnswer(answer: String) = """
        {"candidates":[{"content":{"role":"model","parts":[{"text":${JsonPrimitive(answer)}}]},
          "finishReason":"STOP"}],
         "usageMetadata":{"promptTokenCount":300}}
    """.trimIndent()

    private val oneDog = """[{"label":"Dog","confidence":0.92,"box_2d":[200,100,900,600]}]"""

    @Test
    fun `request goes to generateContent with key image and prompt`() = runTest {
        respond(body = geminiAnswer(oneDog))

        repo.analyze("any/path.png")

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/v1beta/models/${VisionApiClient.MODEL}:generateContent", request.path)
        assertEquals("test-key", request.getHeader("x-goog-api-key"))
        val body = request.body.readUtf8()
        assertTrue("image should be base64", body.contains("\"data\":\"AQID\""))
        assertTrue("image type should be set", body.contains("\"mime_type\":\"image/jpeg\""))
        assertTrue("should ask for boxes", body.contains("box_2d"))
        assertTrue("should ask for a JSON answer", body.contains("application/json"))
        assertTrue("unset fields shouldn't be sent as null", !body.contains("null"))
    }

    // ---------- Success ----------

    @Test
    fun `successful response returns detected objects`() = runTest {
        respond(body = geminiAnswer(oneDog))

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
        respond(body = geminiAnswer("""
            [{"label":"Cat","confidence":0.55,"box_2d":[100,100,300,300]},
             {"label":"Dog","confidence":0.91,"box_2d":[400,400,800,800]}]
        """.trimIndent()))

        val names = repo.analyze("any/path.png").getOrThrow().map { it.name }

        assertEquals(listOf("Dog", "Cat"), names)
    }

    @Test
    fun `no detections returns an empty list`() = runTest {
        respond(body = geminiAnswer("[]"))

        val result = repo.analyze("any/path.png")

        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isEmpty())
    }

    @Test
    fun `answer wrapped in a code block still works`() = runTest {
        respond(body = geminiAnswer("```json\n$oneDog\n```"))

        assertEquals("Dog", repo.analyze("any/path.png").getOrThrow().single().name)
    }

    @Test
    fun `unknown extra fields in the response are ignored`() = runTest {
        respond(body = geminiAnswer("""[{"label":"Dog","confidence":0.9,"box_2d":[0,0,500,500],"color":"brown"}]"""))

        assertTrue(repo.analyze("any/path.png").isSuccess)
    }

    // ---------- Failures ----------

    @Test
    fun `server error returns a failure`() = runTest {
        respond(code = 500, body = "Internal error")

        assertTrue(repo.analyze("any/path.png").isFailure)
    }

    @Test
    fun `bad api key returns a failure with google's message`() = runTest {
        respond(code = 403, body = """{"error":{"code":403,"message":"API key not valid.","status":"PERMISSION_DENIED"}}""")

        val result = repo.analyze("any/path.png")

        assertTrue(result.isFailure)
        assertEquals("Gemini API error 403: API key not valid.", result.exceptionOrNull()!!.message)
    }

    @Test
    fun `rate limit returns a failure`() = runTest {
        respond(code = 429, body = """{"error":{"code":429,"message":"Quota exceeded.","status":"RESOURCE_EXHAUSTED"}}""")

        assertTrue(repo.analyze("any/path.png").isFailure)
    }

    @Test
    fun `broken json returns a failure`() = runTest {
        respond(body = "this is not json")

        assertTrue(repo.analyze("any/path.png").isFailure)
    }

    @Test
    fun `answer that isn't the json we asked for returns a failure`() = runTest {
        respond(body = geminiAnswer("I see a dog in the picture."))

        val result = repo.analyze("any/path.png")

        assertTrue(result.isFailure)
        assertEquals("Couldn't read Gemini's answer", result.exceptionOrNull()!!.message)
    }

    @Test
    fun `blocked request inside a 200 response returns a failure`() = runTest {
        respond(body = """{"promptFeedback":{"blockReason":"SAFETY"}}""")

        val result = repo.analyze("any/path.png")

        assertTrue(result.isFailure)
        assertEquals("Gemini blocked the request (SAFETY)", result.exceptionOrNull()!!.message)
    }

    @Test
    fun `unreadable image returns a failure and sends nothing`() = runTest {
        imageReadFails = true

        val result = repo.analyze("missing.png")

        assertTrue(result.isFailure)
        assertEquals(0, server.requestCount)
    }
}
