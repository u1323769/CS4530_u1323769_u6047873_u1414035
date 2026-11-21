/**
 * File:         CloudDrawing.kt
 * Owner:        Serena
 * Phase:        4
 *
 * Purpose:
 *   What the app knows about a drawing stored in the cloud, and about a share.
 *
 * Used by:
 *   - CloudRepository, CloudDrawingMapper, CloudGalleryViewModel, CloudGalleryScreen
 *
 * TODO(Serena):
 *   - data class CloudDrawing(id, userId, title, imageUrl, timestamp: Long, isShared: Boolean = false)
 *       -> Firestore collection "user_drawings"
 *   - data class SharedDrawing(id, drawingId, title, imageUrl, senderId, senderEmail,
 *       receiverEmail, timestamp: Long)
 *       -> Firestore collection "shared_drawings"
 */
package com.example.drawingapp.model

