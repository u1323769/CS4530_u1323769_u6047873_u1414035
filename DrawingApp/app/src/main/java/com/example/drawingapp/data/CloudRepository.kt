/**
 * File:         CloudRepository.kt
 * Owner:        Serena
 * Phase:        4
 *
 * Purpose:
 *   The only place the app talks to Firebase Storage and Firestore.
 *   Images go in Storage, details go in Firestore.
 *
 * Used by:
 *   - GalleryViewModel (save to cloud, share)
 *   - CloudGalleryViewModel (lists, unshare, download)
 *
 * Notes:
 *   - Storage path: users/{uid}/drawings/{drawingId}.png (Caroline's storage.rules use this)
 *   - All functions are suspend and return Result so the UI can show errors
 *
 * TODO(Serena):
 *   - interface CloudRepository with:
 *       suspend fun uploadDrawing(userId: String, drawingId: Long, title: String, png: ByteArray): Result<CloudDrawing>
 *       suspend fun getMyDrawings(userId: String): Result<List<CloudDrawing>>
 *       suspend fun shareDrawing(drawing: CloudDrawing, senderEmail: String, receiverEmail: String): Result<SharedDrawing>
 *       suspend fun unshare(shareId: String): Result<Unit>
 *       suspend fun getSharedByMe(userId: String): Result<List<SharedDrawing>>
 *       suspend fun getSharedWithMe(email: String): Result<List<SharedDrawing>>
 *       suspend fun downloadImage(imageUrl: String): Result<ByteArray>
 *   - class FirebaseCloudRepository : CloudRepository (Storage putBytes + downloadUrl,
 *     Firestore add / whereEqualTo / delete, all with .await())
 *   - Re-uploading the same drawing overwrites it instead of making a duplicate
 *   - Singleton getInstance()
 */package com.example.drawingapp.data

