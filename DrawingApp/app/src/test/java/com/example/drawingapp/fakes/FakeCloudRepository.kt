/**
 * File:         FakeCloudRepository.kt
 * Owner:        Serena
 * Phase:        4
 *
 * Purpose:
 *   Pretend CloudRepository for tests, keeping everything in lists in memory.
 *
 */
package com.example.drawingapp.fakes

import com.example.drawingapp.data.CloudDrawingMapper
import com.example.drawingapp.data.CloudRepository
import com.example.drawingapp.model.CloudDrawing
import com.example.drawingapp.model.SharedDrawing
import kotlinx.coroutines.CompletableDeferred

class FakeCloudRepository : CloudRepository {

    // The pretend cloud
    val drawings = mutableListOf<CloudDrawing>()
    val shares = mutableListOf<SharedDrawing>()
    val images = mutableMapOf<String, ByteArray>()   // imageUrl, PNG bytes

    // Test controls
    var shouldFail = false
    var failureMessage = "No internet connection. Check your connection and try again."
    var gate: CompletableDeferred<Unit>? = null
    val calls = mutableListOf<String>()

    /** Progress values reported during the last upload (e.g. 0.0, 0.5, 1.0). */
    val progressReported = mutableListOf<Float>()

    private var nextShareId = 1
    private var clock = 1_000L
    private fun now() = clock++   // always increases, "newest first"

    override suspend fun uploadDrawing(
        userId: String,
        drawingId: Long,
        title: String,
        png: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<CloudDrawing> = respond("uploadDrawing:$drawingId") {
        require(userId.isNotBlank()) { "Please sign in first." }
        progressReported.clear()
        listOf(0f, 0.5f, 1f).forEach { progressReported += it; onProgress(it) }

        val id = "${userId}_$drawingId"
        val url = "https://fake.storage/users/$userId/drawings/$drawingId.png"
        images[url] = png

        val wasShared = drawings.find { it.id == id }?.isShared ?: false
        val drawing = CloudDrawing(
            id = id,
            userId = userId,
            title = title.trim().ifBlank { CloudDrawingMapper.DEFAULT_TITLE },
            imageUrl = url,
            timestamp = now(),
            isShared = wasShared
        )
        drawings.removeAll { it.id == id }   // overwrite, no duplicates
        drawings += drawing
        drawing
    }

    override suspend fun getMyDrawings(userId: String): Result<List<CloudDrawing>> =
        respond("getMyDrawings") {
            drawings.filter { it.userId == userId }.sortedByDescending { it.timestamp }
        }

    override suspend fun shareDrawing(
        drawing: CloudDrawing,
        senderEmail: String,
        receiverEmail: String
    ): Result<SharedDrawing> = respond("shareDrawing:$receiverEmail") {
        val sender = CloudDrawingMapper.normalizeEmail(senderEmail)
        val receiver = CloudDrawingMapper.normalizeEmail(receiverEmail)
        require(CloudDrawingMapper.isValidEmail(receiver)) { "Enter a valid email address." }
        require(receiver != sender) { "You can't share a drawing with yourself." }

        shares.find {
            it.senderId == drawing.userId && it.drawingId == drawing.id && it.receiverEmail == receiver
        } ?: SharedDrawing(
            id = "share-${nextShareId++}",
            drawingId = drawing.id,
            title = drawing.title,
            imageUrl = drawing.imageUrl,
            senderId = drawing.userId,
            senderEmail = sender,
            receiverEmail = receiver,
            timestamp = now()
        ).also { share ->
            shares += share
            setShared(drawing.id, true)
        }
    }

    override suspend fun unshare(shareId: String): Result<Unit> = respond("unshare:$shareId") {
        val share = shares.find { it.id == shareId }
        if (share != null) {
            shares.remove(share)
            val stillShared = shares.any { it.senderId == share.senderId && it.drawingId == share.drawingId }
            if (!stillShared) setShared(share.drawingId, false)
        }
    }

    override suspend fun getSharedByMe(userId: String): Result<List<SharedDrawing>> =
        respond("getSharedByMe") {
            shares.filter { it.senderId == userId }.sortedByDescending { it.timestamp }
        }

    override suspend fun getSharedWithMe(email: String): Result<List<SharedDrawing>> =
        respond("getSharedWithMe") {
            val me = CloudDrawingMapper.normalizeEmail(email)
            shares.filter { it.receiverEmail == me }.sortedByDescending { it.timestamp }
        }

    override suspend fun downloadImage(imageUrl: String): Result<ByteArray> =
        respond("downloadImage") {
            images[imageUrl] ?: throw IllegalArgumentException("That image no longer exists.")
        }

    /** Adds a drawing to the pretend cloud and returns it. */
    fun seedDrawing(
        drawingId: Long = 1,
        title: String = "Test drawing",
        userId: String = FakeAuthRepository.TEST_USER.uid,
        png: ByteArray = byteArrayOf(1, 2, 3)
    ): CloudDrawing {
        val url = "https://fake.storage/users/$userId/drawings/$drawingId.png"
        images[url] = png
        return CloudDrawing("${userId}_$drawingId", userId, title, url, now()).also { drawings += it }
    }

    private fun setShared(drawingId: String, shared: Boolean) {
        val i = drawings.indexOfFirst { it.id == drawingId }
        if (i >= 0) drawings[i] = drawings[i].copy(isShared = shared)
    }

    /** Records the call, waits on the gate, then fails or runs the block like the real repo. */
    private suspend fun <T> respond(call: String, block: () -> T): Result<T> {
        calls += call
        gate?.await()
        if (shouldFail) return Result.failure(Exception(failureMessage))
        return try {
            Result.success(block())
        } catch (e: IllegalArgumentException) {
            Result.failure(Exception(e.message, e))
        }
    }
}