/**
 * File:         CloudDrawing.kt
 * Owner:        Serena
 * Phase:        4
 *
 * Purpose:
 *   What the app knows about a drawing stored in the cloud, and about a share.
 *   Plain Kotlin (no Firebase types), so ViewModels and tests can use these
 *   without Firebase. CloudDrawingMapper converts to/from Firestore documents.
 *
 * Used by:
 *   - CloudRepository, CloudDrawingMapper, CloudGalleryViewModel, CloudGalleryScreen
 */
package com.example.drawingapp.model

/**
 * One drawing the user backed up. Firestore collection: "user_drawings".
 *
 * @property id        Firestore document id
 * @property userId    Firebase Auth uid of the owner
 * @property title     drawing name
 * @property imageUrl  download URL of the PNG in Firebase Storage (for thumbnails)
 * @property timestamp last upload time, milliseconds since 1970
 * @property isShared  true if shared with at least one person (for the "Shared" label)
 */
data class CloudDrawing(
    val id: String,
    val userId: String,
    val title: String,
    val imageUrl: String,
    val timestamp: Long,
    val isShared: Boolean = false
)

/**
 * One share of a drawing with one person. Firestore collection: "shared_drawings".
 * Appears in the sender's "Shared by Me" and the receiver's "Shared with Me".
 *
 * @property id            Firestore document id of this share (used to unshare)
 * @property drawingId     id of the CloudDrawing being shared
 * @property title         drawing name (copied so lists need no extra lookups)
 * @property imageUrl      download URL of the PNG (copied for thumbnails)
 * @property senderId      uid of the person who shared it
 * @property senderEmail   email of the person who shared it
 * @property receiverEmail email it was shared with (stored lowercase)
 * @property timestamp     when it was shared, milliseconds since 1970
 */
data class SharedDrawing(
    val id: String,
    val drawingId: String,
    val title: String,
    val imageUrl: String,
    val senderId: String,
    val senderEmail: String,
    val receiverEmail: String,
    val timestamp: Long
)