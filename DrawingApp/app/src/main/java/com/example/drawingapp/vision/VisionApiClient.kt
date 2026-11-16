/**
 * File:         VisionApiClient.kt
 * Owner:        Caroline
 * Phase:        3
 *
 * Builds the Retrofit + OkHttp client for the Gemini API: JSON conversion,
 * timeouts, and adding the API key to every request.
 */
package com.example.drawingapp.vision

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object VisionApiClient {

    /** Google's Gemini API server. */
    const val BASE_URL = "https://generativelanguage.googleapis.com/"

    /**
     * Which Gemini model to use. Flash-Lite is fast, accepts images, and is
     * on the free tier. If Google retires it, change this one line
     * (see https://ai.google.dev/gemini-api/docs/models).
     */
    const val MODEL = "gemini-3.1-flash-lite"

    /** JSON settings shared by the request, the response, and Gemini's answer. */
    @OptIn(ExperimentalSerializationApi::class)
    val json = Json {
        ignoreUnknownKeys = true   // Google adds fields over time; don't crash on them
        encodeDefaults = true
        explicitNulls = false      // leave unset fields out of the request instead of sending null
        isLenient = true
        coerceInputValues = true   // a null where we expect a number becomes the default
    }

    /** Creates the API service. */
    fun create(apiKey: String, baseUrl: String = BASE_URL): VisionApiService {
        val httpClient = OkHttpClient.Builder()
            .addInterceptor(apiKeyInterceptor(apiKey))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)   // the model can take a few seconds to answer
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(httpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(VisionApiService::class.java)
    }

    /** Sends the key in the x-goog-api-key header, which is how the Gemini API authenticates. */
    private fun apiKeyInterceptor(apiKey: String) = Interceptor { chain ->
        chain.proceed(
            chain.request().newBuilder()
                .header("x-goog-api-key", apiKey)
                .build()
        )
    }
}
