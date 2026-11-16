/**
 * File:         VisionResponseMapperTest.kt
 * Owner:        Serena
 * Phase:        3
 *
 * What this tests:
 *   Converting Gemini API responses into DetectedObject: names, confidence,
 *   converting [ymin, xmin, ymax, xmax] 0–1000 boxes to 0–1 edges, sorting,
 *   skipping bad data, empty answers, errors, and parsing a real JSON
 *   response end to end.
 *
 * What this does NOT test:
 *   - The actual network call to Google (needs the internet and a key;
 *     covered by the repository tests and manual testing)
 *
 * How to run:
 *   ./gradlew testDebugUnitTest, or right-click > Run
 */
package com.example.drawingapp.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionResponseMapperTest {

    private val delta = 0.0001f

    // ---------- helpers ----------

    private fun detection(
        label: String = "Cat",
        confidence: Float = 0.9f,
        box: List<Float> = listOf(200f, 100f, 600f, 500f)   // ymin, xmin, ymax, xmax
    ) = GeminiDetection(label = label, confidence = confidence, box2d = box)

    /** A response whose answer text is [text]. */
    private fun responseWithText(text: String, vararg extraParts: GeminiPart) = GeminiResponse(
        candidates = listOf(
            GeminiCandidate(content = GeminiContent(parts = extraParts.toList() + GeminiPart(text = text)))
        )
    )

    // ---------- normal results ----------

    @Test
    fun singleObject_mapsNameConfidenceAndBox() {
        val obj = VisionResponseMapper.toDetectedObject(detection())!!

        assertEquals("Cat", obj.name)
        assertEquals(0.9f, obj.confidence, delta)
        assertEquals(0.1f, obj.left, delta)
        assertEquals(0.2f, obj.top, delta)
        assertEquals(0.5f, obj.right, delta)
        assertEquals(0.6f, obj.bottom, delta)
    }

    @Test
    fun multipleObjects_sortedByConfidenceHighestFirst() {
        val response = responseWithText(
            """
            [{"label":"Tree","confidence":0.5,"box_2d":[0,0,500,500]},
             {"label":"Dog","confidence":0.95,"box_2d":[0,0,500,500]},
             {"label":"Car","confidence":0.7,"box_2d":[0,0,500,500]}]
            """.trimIndent()
        )
        val result = VisionResponseMapper.toDetectedObjects(response)

        assertEquals(listOf("Dog", "Car", "Tree"), result.map { it.name })
    }

    @Test
    fun swappedCorners_giveOuterEdges() {
        val obj = VisionResponseMapper.toDetectedObject(detection(box = listOf(900f, 800f, 300f, 200f)))!!

        assertEquals(0.2f, obj.left, delta)
        assertEquals(0.3f, obj.top, delta)
        assertEquals(0.8f, obj.right, delta)
        assertEquals(0.9f, obj.bottom, delta)
    }

    @Test
    fun outOfRangeValues_areClampedToZeroToOne() {
        val obj = VisionResponseMapper.toDetectedObject(
            detection(confidence = 1.5f, box = listOf(-100f, -200f, 1200f, 1300f))
        )!!

        assertEquals(1f, obj.confidence, delta)
        assertEquals(0f, obj.left, delta)
        assertEquals(0f, obj.top, delta)
        assertEquals(1f, obj.right, delta)
        assertEquals(1f, obj.bottom, delta)
    }

    @Test
    fun nameIsTrimmed() {
        val obj = VisionResponseMapper.toDetectedObject(detection(label = "  Person "))!!
        assertEquals("Person", obj.name)
    }

    // ---------- bad or partial data is skipped ----------

    @Test
    fun blankName_isSkipped() {
        assertNull(VisionResponseMapper.toDetectedObject(detection(label = "   ")))
    }

    @Test
    fun boxWithoutFourNumbers_isSkipped() {
        assertNull(VisionResponseMapper.toDetectedObject(detection(box = emptyList())))
        assertNull(VisionResponseMapper.toDetectedObject(detection(box = listOf(1f, 2f, 3f))))
    }

    @Test
    fun zeroAreaBox_isSkipped() {
        assertNull(VisionResponseMapper.toDetectedObject(detection(box = listOf(300f, 300f, 600f, 300f))))
    }

    @Test
    fun invalidObjects_areDropped_validOnesKept() {
        val response = responseWithText(
            """[{"label":"","confidence":0.9,"box_2d":[0,0,500,500]},
                {"label":"Cup","confidence":0.8,"box_2d":[0,0,500,500]}]"""
        )
        assertEquals(listOf("Cup"), VisionResponseMapper.toDetectedObjects(response).map { it.name })
    }

    // ---------- answer text ----------

    @Test
    fun codeFenceAroundAnswer_isIgnored() {
        val response = responseWithText("```json\n[{\"label\":\"Dog\",\"confidence\":0.9,\"box_2d\":[0,0,500,500]}]\n```")
        assertNull(VisionResponseMapper.errorMessage(response))
        assertEquals("Dog", VisionResponseMapper.toDetectedObjects(response).single().name)
    }

    @Test
    fun thinkingParts_areIgnored() {
        val response = responseWithText(
            """[{"label":"Dog","confidence":0.9,"box_2d":[0,0,500,500]}]""",
            GeminiPart(text = "Let me look at this image...", thought = true)
        )
        assertNull(VisionResponseMapper.errorMessage(response))
        assertEquals("Dog", VisionResponseMapper.toDetectedObjects(response).single().name)
    }

    // ---------- empty responses and errors ----------

    @Test
    fun emptyResponse_givesEmptyListAndError() {
        assertTrue(VisionResponseMapper.toDetectedObjects(GeminiResponse()).isEmpty())
        assertEquals("Gemini returned no answer", VisionResponseMapper.errorMessage(GeminiResponse()))
    }

    @Test
    fun noDetections_givesEmptyListAndNoError() {
        val response = responseWithText("[]")
        assertTrue(VisionResponseMapper.toDetectedObjects(response).isEmpty())
        assertNull(VisionResponseMapper.errorMessage(response))
    }

    @Test
    fun blockedRequest_returnsMessage() {
        val response = GeminiResponse(promptFeedback = GeminiPromptFeedback(blockReason = "SAFETY"))
        assertEquals("Gemini blocked the request (SAFETY)", VisionResponseMapper.errorMessage(response))
        assertTrue(VisionResponseMapper.toDetectedObjects(response).isEmpty())
    }

    @Test
    fun answerWithNoText_returnsMessageWithReason() {
        val response = GeminiResponse(listOf(GeminiCandidate(content = null, finishReason = "MAX_TOKENS")))
        assertEquals("Gemini returned no answer (MAX_TOKENS)", VisionResponseMapper.errorMessage(response))
    }

    @Test
    fun answerThatIsNotJson_returnsMessage() {
        val response = responseWithText("There is a cat on a sofa.")
        assertEquals("Couldn't read Gemini's answer", VisionResponseMapper.errorMessage(response))
        assertTrue(VisionResponseMapper.toDetectedObjects(response).isEmpty())
    }

    // ---------- real JSON, end to end ----------

    @Test
    fun realJsonResponse_parsesAndMaps() {
        // Shape of an actual generateContent response; the answer is a JSON string inside "text"
        val json = """
            {
              "candidates": [{
                "content": {
                  "role": "model",
                  "parts": [{
                    "text": "[{\"label\": \"Cat\", \"confidence\": 0.92, \"box_2d\": [200, 0, 900, 700]}]"
                  }]
                },
                "finishReason": "STOP",
                "index": 0
              }],
              "usageMetadata": { "promptTokenCount": 258, "candidatesTokenCount": 30 },
              "modelVersion": "gemini-3.1-flash-lite"
            }
        """.trimIndent()

        val response = VisionApiClient.json.decodeFromString<GeminiResponse>(json)
        val result = VisionResponseMapper.toDetectedObjects(response)

        assertEquals(1, result.size)
        assertEquals("Cat", result[0].name)
        assertEquals(92, result[0].confidencePercent)
        assertEquals(0f, result[0].left, delta)
        assertEquals(0.2f, result[0].top, delta)
        assertEquals(0.7f, result[0].right, delta)
        assertEquals(0.9f, result[0].bottom, delta)
    }
}
