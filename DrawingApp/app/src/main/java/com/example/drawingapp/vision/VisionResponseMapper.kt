/**
 * File:         VisionResponseMapper.kt
 * Owner:        Serena
 * Phase:        3
 *
 * Purpose:
 *   Turns the raw Gemini API response into a clean List<DetectedObject>.
 *   Gemini answers with text; we asked for that text to be a JSON list of
 *   {label, confidence, box_2d}, so this reads that list and converts each
 *   box from Gemini's [ymin, xmin, ymax, xmax] 0–1000 format to our 0–1 edges.
 *
 * Used by:
 *   - VisionRepository
 *
 * Notes:
 *   - Handles missing fields, empty results, and badly formed boxes.
 *   - Sorts by confidence, highest first.
 *   - Pure Kotlin (no Android classes) and never throws: bad or partial
 *     data is skipped instead of crashing the app.
 *
 * Tested by:
 *   - VisionResponseMapperTest.kt
 */
package com.example.drawingapp.vision

import com.example.drawingapp.model.DetectedObject
import kotlinx.serialization.builtins.ListSerializer

object VisionResponseMapper {

    /** Gemini's boxes are on a 0–1000 scale. */
    private const val BOX_SCALE = 1000f

    /**
     * All usable objects from the response, most confident first.
     * Returns an empty list if there are no detections (or only invalid ones).
     */
    fun toDetectedObjects(response: GeminiResponse): List<DetectedObject> =
        (parseDetections(response) ?: emptyList())
            .mapNotNull { toDetectedObject(it) }
            .sortedByDescending { it.confidence }

    /**
     * Why the response can't be used, or null if it's fine.
     * (Problems can arrive inside a successful HTTP response.)
     */
    fun errorMessage(response: GeminiResponse): String? {
        response.promptFeedback?.blockReason?.let { return "Gemini blocked the request ($it)" }
        if (response.candidates.isEmpty()) return "Gemini returned no answer"
        val text = answerText(response)
        if (text.isBlank()) {
            val reason = response.candidates.first().finishReason
            return if (reason != null) "Gemini returned no answer ($reason)" else "Gemini returned no answer"
        }
        if (parseDetections(response) == null) return "Couldn't read Gemini's answer"
        return null
    }

    /**
     * Converts one detection, or returns null if it can't be shown
     * (no label, box isn't 4 numbers, or a box with no area).
     */
    fun toDetectedObject(detection: GeminiDetection): DetectedObject? {
        val name = detection.label.trim()
        val box = detection.box2d
        if (name.isEmpty() || box.size != 4 || box.any { it.isNaN() }) return null

        // [ymin, xmin, ymax, xmax] on 0–1000. Use min/max in case the model swaps them.
        val top = (minOf(box[0], box[2]) / BOX_SCALE).clamp01()
        val bottom = (maxOf(box[0], box[2]) / BOX_SCALE).clamp01()
        val left = (minOf(box[1], box[3]) / BOX_SCALE).clamp01()
        val right = (maxOf(box[1], box[3]) / BOX_SCALE).clamp01()
        if (right <= left || bottom <= top) return null

        return DetectedObject(
            name = name,
            confidence = detection.confidence.clamp01(),
            left = left,
            top = top,
            right = right,
            bottom = bottom
        )
    }

    /** The model's answer text (skipping any "thinking" parts). */
    private fun answerText(response: GeminiResponse): String =
        response.candidates.firstOrNull()?.content?.parts.orEmpty()
            .filter { it.thought != true }
            .mapNotNull { it.text }
            .joinToString("")

    /** The detections in the answer, or null if the answer isn't the JSON list we asked for. */
    private fun parseDetections(response: GeminiResponse): List<GeminiDetection>? {
        val text = stripCodeFence(answerText(response))
        if (text.isBlank()) return null
        return try {
            VisionApiClient.json.decodeFromString(ListSerializer(GeminiDetection.serializer()), text)
        } catch (e: Exception) {
            null
        }
    }

    /** Removes ```json ... ``` around the answer, in case the model adds it. */
    private fun stripCodeFence(text: String): String =
        text.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```")
            .trim()

    private fun Float.clamp01(): Float = if (isNaN()) 0f else coerceIn(0f, 1f)
}
