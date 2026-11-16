/**
 * File:         VisionModels.kt
 * Owner:        Caroline
 * Phase:        3
 *
 * Kotlin classes that match the Gemini API's JSON (generateContent endpoint).
 * Retrofit turns these into JSON for the request and back into objects for
 * the response. We send one image plus a prompt, and ask Gemini to answer
 * with a JSON list of detected objects (see GeminiDetection).
 */
package com.example.drawingapp.vision

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------- Request ----------

/** The whole request body. */
@Serializable
data class GeminiRequest(
    val contents: List<GeminiContent>,
    @SerialName("generation_config")
    val generationConfig: GeminiGenerationConfig? = null
)

/** One message: a list of parts (text and/or image). Also used in the response. */
@Serializable
data class GeminiContent(
    val parts: List<GeminiPart> = emptyList(),
    val role: String? = null
)

/** One piece of a message: either text or an image. */
@Serializable
data class GeminiPart(
    val text: String? = null,
    @SerialName("inline_data")
    val inlineData: GeminiInlineData? = null,
    /** In responses, true for the model's internal "thinking" text (we skip those). */
    val thought: Boolean? = null
)

/** The image itself, as base64. */
@Serializable
data class GeminiInlineData(
    @SerialName("mime_type")
    val mimeType: String,
    val data: String
)

/** Asks Gemini to reply with JSON that matches [responseSchema]. */
@Serializable
data class GeminiGenerationConfig(
    @SerialName("response_mime_type")
    val responseMimeType: String = "application/json",
    @SerialName("response_schema")
    val responseSchema: GeminiSchema? = null
)

/** A JSON schema in Gemini's format (types are uppercase: ARRAY, OBJECT, STRING, NUMBER, INTEGER). */
@Serializable
data class GeminiSchema(
    val type: String,
    val description: String? = null,
    val properties: Map<String, GeminiSchema>? = null,
    val items: GeminiSchema? = null,
    val required: List<String>? = null
)

// ---------- Response ----------

/** The whole response body. */
@Serializable
data class GeminiResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val promptFeedback: GeminiPromptFeedback? = null
)

/** One answer from the model (we only ask for one). */
@Serializable
data class GeminiCandidate(
    val content: GeminiContent? = null,
    val finishReason: String? = null
)

/** Set when Gemini refused the request (e.g. a safety block). */
@Serializable
data class GeminiPromptFeedback(
    val blockReason: String? = null
)

/** Body Google sends back with an HTTP error (403, 400, 429, ...). */
@Serializable
data class GeminiErrorResponse(
    val error: GeminiError? = null
)

@Serializable
data class GeminiError(
    val code: Int = 0,
    val message: String = "",
    val status: String = ""
)

// ---------- What we ask Gemini to put in its answer ----------

/**
 * One detected object, in the format our prompt asks for.
 * box2d is [ymin, xmin, ymax, xmax] on a 0–1000 scale (Gemini's standard box format).
 * confidence is Gemini's own estimate from 0 to 1.
 */
@Serializable
data class GeminiDetection(
    val label: String = "",
    val confidence: Float = 0f,
    @SerialName("box_2d")
    val box2d: List<Float> = emptyList()
)
