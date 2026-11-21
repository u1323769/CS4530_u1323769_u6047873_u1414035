/**
 * File:         RoutesTest.kt
 * Owner:        Serena
 * Contributors: Caroline (Phase 4 sign-in and cloud gallery routes)
 * Phase:        2, updated in 4
 *
 * What this tests:
 *   Route strings for each screen and check that built routes match the pattern registered in the NavHost.
 *
 * How to run:
 *   ./gradlew testDebugUnitTest, or right-click > Run
 */
package com.example.drawingapp.navigation

import com.example.drawingapp.model.NEW_DRAWING_ID
import com.example.drawingapp.viewmodel.DrawingViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutesTest {

    private val idPlaceholder = "{${DrawingViewModel.DRAWING_ID_ARG}}"

    @Test
    fun drawing_withId_buildsPathRoute() {
        assertEquals("drawing/5", Routes.drawing(5))
    }

    @Test
    fun drawing_newDrawing_usesNewDrawingId() {
        assertEquals("drawing/$NEW_DRAWING_ID", Routes.drawing(NEW_DRAWING_ID))
    }

    @Test
    fun drawingPattern_containsIdPlaceholder() {
        assertTrue(Routes.DRAWING.contains(idPlaceholder))
    }

    @Test
    fun builtRoute_matchesRegisteredPattern() {
        // Filling the placeholder in the pattern must give the same route as drawing(id)
        assertEquals(Routes.drawing(7), Routes.DRAWING.replace(idPlaceholder, "7"))
    }

    @Test
    fun differentIds_giveDifferentRoutes() {
        assertNotEquals(Routes.drawing(1), Routes.drawing(2))
    }

    @Test
    fun newDrawingRoute_differsFromSavedDrawingRoute() {
        assertNotEquals(Routes.drawing(NEW_DRAWING_ID), Routes.drawing(1))
    }

    @Test
    fun analysis_withId_buildsPathRoute() {
        assertEquals("analysis/5", Routes.analysis(5))
    }

    @Test
    fun analysisPattern_containsIdPlaceholder() {
        assertTrue(Routes.ANALYSIS.contains(idPlaceholder))
    }

    @Test
    fun builtAnalysisRoute_matchesRegisteredPattern() {
        assertEquals(Routes.analysis(7), Routes.ANALYSIS.replace(idPlaceholder, "7"))
    }

    @Test
    fun analysisAndDrawingRoutes_differForSameId() {
        assertNotEquals(Routes.analysis(3), Routes.drawing(3))
    }

    @Test
    fun routeNames_areUnique() {
        val routes = listOf(
            Routes.SPLASH, Routes.AUTH, Routes.GALLERY, Routes.CLOUD_GALLERY,
            Routes.DRAWING, Routes.ANALYSIS
        )
        assertEquals(routes.size, routes.toSet().size)
    }

    // ---------- Phase 4: sign in and cloud gallery ----------

    @Test
    fun afterSplash_signedIn_goesToGallery() {
        assertEquals(Routes.GALLERY, Routes.afterSplash(isSignedIn = true))
    }

    @Test
    fun afterSplash_signedOut_goesToSignIn() {
        assertEquals(Routes.AUTH, Routes.afterSplash(isSignedIn = false))
    }

    @Test
    fun cloudGallery_buildsRegisteredRoute() {
        assertEquals(Routes.CLOUD_GALLERY, Routes.cloudGallery())
    }
}