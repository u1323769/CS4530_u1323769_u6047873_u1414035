/**
 * File:         AuthViewModelTest.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * What this tests:
 *   - Sign in / sign up success sets isSignedIn
 *   - Wrong password or network error shows errorMessage
 *   - Blank email or short password is rejected without calling the repository
 *   - Sign out clears the user
 */
package com.example.drawingapp.viewmodel

