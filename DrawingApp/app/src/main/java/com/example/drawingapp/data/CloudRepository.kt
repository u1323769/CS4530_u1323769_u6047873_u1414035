/**
 * File:         CloudRepository.kt
 * Owner:        Serena
 * Phase:        4
 *
 *   The only place the app talks to Firebase Storage and Firestore.
 *   Images go in Storage, details go in Firestore.
 */
package com.example.drawingapp.data

import com.example.drawingapp.model.CloudDrawing
import com.example.drawingapp.model.SharedDrawing
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

interface CloudRepository {

    /** Uploads the PNG and saves its details. onProgress gets 0.0–1.0 while uploading. */
    suspend fun uploadDrawing(
        userId: String,
        drawingId: Long,
        title: String,
        png: ByteArray,
        onProgress: (Float) -> Unit = {}
    ): Result<CloudDrawing>

    /** The signed-in user's backed-up drawings, newest first. */
    suspend fun getMyDrawings(userId: String): Result<List<CloudDrawing>>

    /** Shares a drawing with another user by email. Sharing twice with the same person returns the existing share. */
    suspend fun shareDrawing(drawing: CloudDrawing, senderEmail: String, receiverEmail: String): Result<SharedDrawing>

    /** Removes one share. */
    suspend fun unshare(shareId: String): Result<Unit>

    /** Shares this user created, newest first. */
    suspend fun getSharedByMe(userId: String): Result<List<SharedDrawing>>

    /** Drawings other users shared with this email, newest first. */
    suspend fun getSharedWithMe(email: String): Result<List<SharedDrawing>>

    /** Downloads an image's PNG bytes from its URL. */
    suspend fun downloadImage(imageUrl: String): Result<ByteArray>
}

class FirebaseCloudRepository(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage
) : CloudRepository {

    private val userDrawings get() = firestore.collection(USER_DRAWINGS)
    private val sharedDrawings get() = firestore.collection(SHARED_DRAWINGS)

    override suspend fun uploadDrawing(
        userId: String,
        drawingId: Long,
        title: String,
        png: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<CloudDrawing> = runCloud {
        require(userId.isNotBlank()) { "Please sign in first." }

        // Image -> Storage, same path every time, so it overwrites
        val imageRef = storage.reference.child(storagePath(userId, drawingId))
        val metadata = StorageMetadata.Builder().setContentType("image/png").build()
        imageRef.putBytes(png, metadata)
            .addOnProgressListener { snap ->
                if (snap.totalByteCount > 0) {
                    onProgress(snap.bytesTransferred.toFloat() / snap.totalByteCount)
                }
            }
            .await()
        val imageUrl = imageRef.downloadUrl.await().toString()

        // Details -> Firestore (fixed doc id, so re-uploading updates instead of duplicating).
        //    isShared is left out so a re-upload doesn't reset it.
        val docRef = userDrawings.document(documentId(userId, drawingId))
        val drawing = CloudDrawing(
            id = docRef.id,
            userId = userId,
            title = title.trim().ifBlank { CloudDrawingMapper.DEFAULT_TITLE },
            imageUrl = imageUrl,
            timestamp = System.currentTimeMillis()
        )
        docRef.set(
            CloudDrawingMapper.toMap(drawing) - CloudDrawingMapper.FIELD_IS_SHARED,
            com.google.firebase.firestore.SetOptions.merge()
        ).await()

        // Read it back so isShared is correct
        val saved = docRef.get().await()
        CloudDrawingMapper.toCloudDrawing(saved.id, saved.data.orEmpty()) ?: drawing
    }

    override suspend fun getMyDrawings(userId: String): Result<List<CloudDrawing>> = runCloud {
        userDrawings.whereEqualTo(CloudDrawingMapper.FIELD_USER_ID, userId)
            .get().await()
            .documents
            .mapNotNull { CloudDrawingMapper.toCloudDrawing(it.id, it.data.orEmpty()) }
            .sortedByDescending { it.timestamp }
    }

    override suspend fun shareDrawing(
        drawing: CloudDrawing,
        senderEmail: String,
        receiverEmail: String
    ): Result<SharedDrawing> = runCloud {
        val sender = CloudDrawingMapper.normalizeEmail(senderEmail)
        val receiver = CloudDrawingMapper.normalizeEmail(receiverEmail)
        require(CloudDrawingMapper.isValidEmail(receiver)) { "Enter a valid email address." }
        require(receiver != sender) { "You can't share a drawing with yourself." }

        // if already shared with this person, return that share instead of a duplicate.
        val existing = sharedDrawings
            .whereEqualTo(CloudDrawingMapper.FIELD_SENDER_ID, drawing.userId)
            .whereEqualTo(CloudDrawingMapper.FIELD_DRAWING_ID, drawing.id)
            .whereEqualTo(CloudDrawingMapper.FIELD_RECEIVER_EMAIL, receiver)
            .get().await()
            .documents
            .firstNotNullOfOrNull { CloudDrawingMapper.toSharedDrawing(it.id, it.data.orEmpty()) }
        if (existing != null) return@runCloud existing

        val docRef = sharedDrawings.document()
        val share = SharedDrawing(
            id = docRef.id,
            drawingId = drawing.id,
            title = drawing.title,
            imageUrl = drawing.imageUrl,
            senderId = drawing.userId,
            senderEmail = sender,
            receiverEmail = receiver,
            timestamp = System.currentTimeMillis()
        )
        docRef.set(CloudDrawingMapper.toMap(share)).await()
        userDrawings.document(drawing.id).update(CloudDrawingMapper.FIELD_IS_SHARED, true).await()
        share
    }

    override suspend fun unshare(shareId: String): Result<Unit> = runCloud {
        val shareRef = sharedDrawings.document(shareId)
        val share = shareRef.get().await().let {
            CloudDrawingMapper.toSharedDrawing(it.id, it.data.orEmpty())
        } ?: return@runCloud Unit   // already gone

        shareRef.delete().await()

        // If nobody else has this drawing, clear its "Shared" label
        val remaining = sharedDrawings
            .whereEqualTo(CloudDrawingMapper.FIELD_SENDER_ID, share.senderId)
            .whereEqualTo(CloudDrawingMapper.FIELD_DRAWING_ID, share.drawingId)
            .get().await()
        if (remaining.isEmpty) {
            runCatching {
                userDrawings.document(share.drawingId)
                    .update(CloudDrawingMapper.FIELD_IS_SHARED, false).await()
            }
        }
    }

    override suspend fun getSharedByMe(userId: String): Result<List<SharedDrawing>> = runCloud {
        sharedDrawings.whereEqualTo(CloudDrawingMapper.FIELD_SENDER_ID, userId)
            .get().await()
            .documents
            .mapNotNull { CloudDrawingMapper.toSharedDrawing(it.id, it.data.orEmpty()) }
            .sortedByDescending { it.timestamp }
    }

    override suspend fun getSharedWithMe(email: String): Result<List<SharedDrawing>> = runCloud {
        sharedDrawings
            .whereEqualTo(CloudDrawingMapper.FIELD_RECEIVER_EMAIL, CloudDrawingMapper.normalizeEmail(email))
            .get().await()
            .documents
            .mapNotNull { CloudDrawingMapper.toSharedDrawing(it.id, it.data.orEmpty()) }
            .sortedByDescending { it.timestamp }
    }

    override suspend fun downloadImage(imageUrl: String): Result<ByteArray> = runCloud {
        storage.getReferenceFromUrl(imageUrl).getBytes(MAX_DOWNLOAD_BYTES).await()
    }

    /** Runs a Firebase call, turning failures into a result with a message. */
    private suspend fun <T> runCloud(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(friendlyCloudMessage(e), e))
        }

    companion object {
        const val USER_DRAWINGS = "user_drawings"
        const val SHARED_DRAWINGS = "shared_drawings"
        private const val MAX_DOWNLOAD_BYTES = 10L * 1024 * 1024 // 10 MB

        fun storagePath(userId: String, drawingId: Long) = "users/$userId/drawings/$drawingId.png"
        fun documentId(userId: String, drawingId: Long) = "${userId}_$drawingId"

        @Volatile
        private var INSTANCE: FirebaseCloudRepository? = null

        fun getInstance(): FirebaseCloudRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: FirebaseCloudRepository(
                    FirebaseFirestore.getInstance(),
                    FirebaseStorage.getInstance()
                ).also { INSTANCE = it }
            }
    }
}

/** Turns Firebase errors into messages a user can understand. */
internal fun friendlyCloudMessage(e: Exception): String = when {
    e is FirebaseNetworkException ->
        "No internet connection. Check your connection and try again."
    e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
        "Can't reach the cloud right now. Try again in a moment."
    e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
        "You don't have permission to do that."
    e is StorageException && e.errorCode == StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
        "No internet connection. Check your connection and try again."
    e is StorageException && e.errorCode == StorageException.ERROR_NOT_AUTHENTICATED ->
        "Please sign in again."
    e is StorageException && e.errorCode == StorageException.ERROR_NOT_AUTHORIZED ->
        "You don't have permission to do that."
    e is StorageException && e.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND ->
        "That image no longer exists."
    e is IllegalArgumentException -> e.message ?: "Invalid input."
    else -> e.message ?: "Something went wrong. Please try again."
}