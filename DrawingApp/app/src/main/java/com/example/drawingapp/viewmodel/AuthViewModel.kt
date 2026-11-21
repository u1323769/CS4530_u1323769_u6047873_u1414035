/**
 * File:         AuthViewModel.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * Purpose:
 *   Runs the sign-in screen: holds what the user typed, calls AuthRepository,
 *   and tells the screen when sign-in worked or failed.
 *
 * Used by:
 *   - AuthScreen, AccountMenu
 *
 * Tested by:
 *   - AuthViewModelTest.kt
 *
 * TODO(Caroline):
 *   - UiState: email, password, isLoading, errorMessage, isSignedIn
 *   - onEmailChange(), onPasswordChange()
 *   - signIn(), signUp(): check fields aren't blank / password is 6+ chars first
 *   - signOut()
 *   - Factory (same pattern as the other ViewModels)
 */
package com.example.drawingapp.viewmodel

