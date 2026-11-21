/**
 * File:         AuthRepository.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * Purpose:
 *   The only place the app talks to Firebase Authentication.
 *
 * Used by:
 *   - AuthViewModel (sign up / in / out)
 *   - CloudGalleryViewModel, GalleryViewModel, CloudRepository (current user's ID and email)
 *
 * TODO(Caroline):
 *   - data class AuthUser(val uid: String, val email: String)
 *   - interface AuthRepository with:
 *       val currentUser: StateFlow<AuthUser?>   (null = signed out)
 *       suspend fun signUp(email: String, password: String): Result<Unit>
 *       suspend fun signIn(email: String, password: String): Result<Unit>
 *       fun signOut()
 *   - class FirebaseAuthRepository : AuthRepository using FirebaseAuth
 *     (createUserWithEmailAndPassword / signInWithEmailAndPassword + .await())
 *   - Turn Firebase errors into readable messages ("Wrong password", "Email already used")
 *   - Singleton getInstance() like DrawingRepository
 */
package com.example.drawingapp.data

