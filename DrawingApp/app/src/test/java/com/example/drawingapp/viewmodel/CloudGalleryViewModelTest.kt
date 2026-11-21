/**
 * File:         CloudGalleryViewModelTest.kt
 * Owner:        Shea
 * Phase:        4
 *
 * What this tests (with FakeCloudRepository + FakeAuthRepository):
 *   - Each tab loads the right list
 *   - Empty lists show the empty state
 *   - Network failure shows an error; retry loads again
 *   - Unshare removes the drawing from Shared by Me
 *   - Import creates a new local drawing
 */
package com.example.drawingapp.viewmodel

