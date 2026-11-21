/**
 * File:         CloudGalleryViewModel.kt
 * Owner:        Shea
 * Phase:        4
 *
 * Purpose:
 *   Loads the three cloud lists and handles Unshare and Import.
 *
 * Used by:
 *   - CloudGalleryScreen
 *
 * Notes:
 *   - Only talks to repositories: CloudRepository, AuthRepository, DrawingRepository
 *
 * Tested by:
 *   - CloudGalleryViewModelTest.kt
 *
 * TODO(Shea):
 *   - UiState: selectedTab, myDrawings, sharedByMe, sharedWithMe, isLoading, errorMessage
 *   - load(): uses authRepository.currentUser for uid/email, then
 *     cloudRepository.getMyDrawings(uid), getSharedByMe(uid), getSharedWithMe(email)
 *   - selectTab(tab)
 *   - unshare(shareId): calls cloudRepository.unshare, then reloads
 *   - importToCanvas(imageUrl): cloudRepository.downloadImage(url), then save as a new
 *     drawing with that background (same as Phase 2 import), return the new id
 *   - Factory
 */
package com.example.drawingapp.viewmodel

