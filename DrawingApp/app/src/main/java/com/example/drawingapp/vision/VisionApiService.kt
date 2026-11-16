/**
 * File:         VisionApiService.kt
 * Owner:        Caroline
 * Phase:        3
 *
 * Retrofit interface for the Gemini API. Retrofit turns this into the real
 * HTTP call: POST v1beta/models/<model>:generateContent
 */
package com.example.drawingapp.vision

import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Path

interface VisionApiService {

    /** Sends a prompt + image to [model] and returns its answer. */
    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}
