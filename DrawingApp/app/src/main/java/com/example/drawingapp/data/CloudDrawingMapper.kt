/**
 * File:         CloudDrawingMapper.kt
 * Owner:        Serena
 * Phase:        4
 *
 *   Converts between Firestore documents (maps) and CloudDrawing / SharedDrawing.
 *
 */
package com.example.drawingapp.data

import com.example.drawingapp.model.CloudDrawing
import com.example.drawingapp.model.SharedDrawing

object CloudDrawingMapper {

    // Firestore field names (Caroline's rules use these)
    const val FIELD_USER_ID = "userId"
    const val FIELD_TITLE = "title"
    const val FIELD_IMAGE_URL = "imageUrl"
    const val FIELD_TIMESTAMP = "timestamp"
    const val FIELD_IS_SHARED = "isShared"
    const val FIELD_DRAWING_ID = "drawingId"
    const val FIELD_SENDER_ID = "senderId"
    const val FIELD_SENDER_EMAIL = "senderEmail"
    const val FIELD_RECEIVER_EMAIL = "receiverEmail"

    const val DEFAULT_TITLE = "Untitled"

    /* ---------- emails ---------- */

    fun normalizeEmail(email: String): String = email.trim().lowercase()

    /** Simple check: one @, something before it, a dot after it, no spaces. */
    fun isValidEmail(email: String): Boolean {
        val e = normalizeEmail(email)
        val at = e.indexOf('@')
        return at > 0 &&
                at == e.lastIndexOf('@') &&
                e.indexOf('.', at) > at + 1 &&
                !e.endsWith(".") &&
                e.none { it.isWhitespace() }
    }

    /* ---------- CloudDrawing ---------- */

    fun toMap(drawing: CloudDrawing): Map<String, Any> = mapOf(
        FIELD_USER_ID to drawing.userId,
        FIELD_TITLE to drawing.title,
        FIELD_IMAGE_URL to drawing.imageUrl,
        FIELD_TIMESTAMP to drawing.timestamp,
        FIELD_IS_SHARED to drawing.isShared
    )

    fun toCloudDrawing(id: String, data: Map<String, Any?>): CloudDrawing? {
        if (id.isBlank()) return null
        val userId = data.string(FIELD_USER_ID) ?: return null
        val imageUrl = data.string(FIELD_IMAGE_URL) ?: return null
        return CloudDrawing(
            id = id,
            userId = userId,
            title = data.string(FIELD_TITLE) ?: DEFAULT_TITLE,
            imageUrl = imageUrl,
            timestamp = data.long(FIELD_TIMESTAMP) ?: 0L,
            isShared = data[FIELD_IS_SHARED] as? Boolean ?: false
        )
    }

    /* ---------- SharedDrawing ---------- */

    fun toMap(share: SharedDrawing): Map<String, Any> = mapOf(
        FIELD_DRAWING_ID to share.drawingId,
        FIELD_TITLE to share.title,
        FIELD_IMAGE_URL to share.imageUrl,
        FIELD_SENDER_ID to share.senderId,
        FIELD_SENDER_EMAIL to normalizeEmail(share.senderEmail),
        FIELD_RECEIVER_EMAIL to normalizeEmail(share.receiverEmail),
        FIELD_TIMESTAMP to share.timestamp
    )

    fun toSharedDrawing(id: String, data: Map<String, Any?>): SharedDrawing? {
        if (id.isBlank()) return null
        val drawingId = data.string(FIELD_DRAWING_ID) ?: return null
        val imageUrl = data.string(FIELD_IMAGE_URL) ?: return null
        val senderId = data.string(FIELD_SENDER_ID) ?: return null
        val receiver = data.string(FIELD_RECEIVER_EMAIL) ?: return null
        return SharedDrawing(
            id = id,
            drawingId = drawingId,
            title = data.string(FIELD_TITLE) ?: DEFAULT_TITLE,
            imageUrl = imageUrl,
            senderId = senderId,
            senderEmail = normalizeEmail(data.string(FIELD_SENDER_EMAIL).orEmpty()),
            receiverEmail = normalizeEmail(receiver),
            timestamp = data.long(FIELD_TIMESTAMP) ?: 0L
        )
    }

    /* ---------- helpers ---------- */

    private fun Map<String, Any?>.string(key: String): String? =
        (this[key] as? String)?.trim()?.takeIf { it.isNotEmpty() }

    // Firestore returns whole numbers as Long, but accept any number to be safe
    private fun Map<String, Any?>.long(key: String): Long? =
        (this[key] as? Number)?.toLong()
}