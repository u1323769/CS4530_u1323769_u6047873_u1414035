/**
 * File:         AppNavigation.kt
 * Owner:        Serena
 * Contributors: Caroline (Phase 4 sign-in routes)
 * Phase:        1, updated in 2, 3 and 4
 *
 * Routes and navigation.
 * Flow: Splash -> Sign in (only if signed out) -> Gallery -> Drawing -> Analysis.
 * Back from Analysis returns to the previous screen.
 * Signing out from any screen goes back to Sign in.
 */
package com.example.drawingapp.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.drawingapp.data.FirebaseAuthRepository
import com.example.drawingapp.model.NEW_DRAWING_ID
import com.example.drawingapp.ui.analysis.AnalysisScreen
import com.example.drawingapp.ui.auth.AuthScreen
import com.example.drawingapp.ui.cloud.CloudGalleryScreen
import com.example.drawingapp.ui.drawing.DrawingScreen
import com.example.drawingapp.ui.gallery.GalleryScreen
import com.example.drawingapp.ui.splash.SplashScreen
import com.example.drawingapp.viewmodel.DrawingViewModel
import com.google.firebase.auth.FirebaseAuth

/** All route names in one place. */
object Routes {
    const val SPLASH = "splash"
    const val AUTH = "auth"
    const val GALLERY = "gallery"
    const val CLOUD_GALLERY = "cloud_gallery"
    const val DRAWING = "drawing/{${DrawingViewModel.DRAWING_ID_ARG}}"
    const val ANALYSIS = "analysis/{${DrawingViewModel.DRAWING_ID_ARG}}"

    fun drawing(id: Long) = "drawing/$id"
    fun analysis(drawingId: Long) = "analysis/$drawingId"
    fun cloudGallery() = CLOUD_GALLERY

    /** Where to go after the splash screen: the gallery if signed in, otherwise sign in. */
    fun afterSplash(isSignedIn: Boolean) = if (isSignedIn) GALLERY else AUTH
}

/** App navigation graph. */
@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val authRepository = remember { FirebaseAuthRepository.getInstance() }
    val user by authRepository.currentUser.collectAsStateWithLifecycle()

    // Signed out (e.g. from AccountMenu): clear every screen and go back to Sign in
    LaunchedEffect(user) {
        val route = navController.currentDestination?.route
        if (user == null && route != null && route != Routes.SPLASH && route != Routes.AUTH) {
            navController.navigate(Routes.AUTH) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onFinished = {
                    navController.navigate(Routes.afterSplash(isSignedIn = authRepository.currentUser.value != null)) {
                        // Remove splash from the back stack so Back exits the app
                        popUpTo(Routes.SPLASH) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.AUTH) {
            AuthScreen(
                onSignedIn = {
                    navController.navigate(Routes.GALLERY) {
                        // Remove sign in from the back stack so Back exits the app
                        popUpTo(Routes.AUTH) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.GALLERY) {
            GalleryScreen(
                onNewDrawing = {
                    navController.navigate(Routes.drawing(NEW_DRAWING_ID))
                },
                onOpenDrawing = { id ->
                    navController.navigate(Routes.drawing(id))
                },
                onAnalyzeDrawing = { id ->
                    navController.navigate(Routes.analysis(id))
                },
                onOpenCloudGallery = {
                    navController.navigate(Routes.cloudGallery())
                },
                userEmail = FirebaseAuth.getInstance().currentUser?.email,                onSignOut = {
                    authRepository.signOut()
                }
            )
        }

        composable(
            route = Routes.DRAWING,
            arguments = listOf(
                navArgument(DrawingViewModel.DRAWING_ID_ARG) {
                    type = NavType.LongType
                    defaultValue = NEW_DRAWING_ID
                }
            )
        ) {
            // DrawingViewModel reads the id from its SavedStateHandle,
            // so the screen only needs to know how to go back.
            DrawingScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.ANALYSIS,
            arguments = listOf(
                navArgument(DrawingViewModel.DRAWING_ID_ARG) {
                    type = NavType.LongType
                }
            )
        ) {
            // The analysis ViewModel reads the drawing id from its SavedStateHandle.
            // Back returns to whichever screen opened the analysis.
            AnalysisScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.CLOUD_GALLERY) {
            CloudGalleryScreen(
                onBack = { navController.popBackStack() },
                onOpenDrawing = { id -> navController.navigate(Routes.drawing(id)) }
            )
        }
    }
}
