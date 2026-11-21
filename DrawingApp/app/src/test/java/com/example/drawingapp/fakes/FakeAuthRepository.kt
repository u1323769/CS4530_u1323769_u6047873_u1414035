/**
 * File:         FakeAuthRepository.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * Purpose:
 *   Pretend AuthRepository for tests (no real Firebase).
 *
 * Used by:
 *   - AuthViewModelTest, CloudGalleryViewModelTest, GalleryViewModelTest
 *
 * TODO(Caroline):
 *   - Starts signed in as AuthUser("test-uid", "test@example.com") or signed out
 *   - var shouldFail = false to make signIn/signUp return an error
 */
package com.example.drawingapp.fakes

