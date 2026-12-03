/**
 * File:         GalleryViewModel.kt
 * Owner:        Shea
 * Contributors:
 * Phase:        4 (Phase 2 original, updated)
 *
 * Gives GalleryScreen the list of saved drawings and handles delete,
 * import, Save to cloud, and Share.
 */
package com.example.drawingapp.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drawingapp.data.AuthRepository
import com.example.drawingapp.data.CloudRepository
import com.example.drawingapp.data.DrawingRepository
import com.example.drawingapp.data.FirebaseAuthRepository
import com.example.drawingapp.model.Drawing
import com.example.drawingapp.model.DrawingSummary
import com.example.drawingapp.model.NEW_DRAWING_ID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream
import android.graphics.Bitmap
import com.example.drawingapp.data.FirebaseCloudRepository
import java.io.ByteArrayOutputStream
import com.example.drawingapp.ui.drawing.DrawingRenderer
/** Upload/share feedback shown on the gallery screen. */
data class GalleryCloudState(
    /** 0f..1f while uploading, null when idle. */
    val progress: Float? = null,
    val message: String? = null
)

/**
 * @param renderPng turns a saved drawing into PNG bytes for upload
 *                  (reuse Serena's ShareHelper rendering, see Factory)
 */
class GalleryViewModel(
    private val repository: DrawingRepository,
    private val cloudRepository: CloudRepository,
    private val authRepository: AuthRepository,
    private val renderPng: suspend (Drawing) -> ByteArray
) : ViewModel() {

    /** Every saved drawing, most recently edited first. */
    val drawings: StateFlow<List<DrawingSummary>> = repository.allDrawings
        .map { list -> list.sortedByDescending { it.updatedAt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _cloudState = MutableStateFlow(GalleryCloudState())
    val cloudState: StateFlow<GalleryCloudState> = _cloudState.asStateFlow()

    /** Remove a drawing (and its image files) from storage. */
    fun deleteDrawing(id: Long) {
        viewModelScope.launch { repository.deleteDrawing(id) }
    }

    /**
     * Copy the picked image into app storage, create a new drawing that uses it
     * as the background, then report the new id so the UI can open it.
     * The stream is closed when done.
     */
    fun importImage(input: InputStream, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val path = input.use { repository.importImage(it) }
            val id = repository.saveDrawing(
                id = NEW_DRAWING_ID,
                title = "Imported image",
                strokes = emptyList(),
                backgroundPath = path,
                thumbnail = null
            )
            onCreated(id)
        }
    }

    /** Backs the drawing up to Firebase (Storage image + Firestore details). */
    fun saveToCloud(drawingId: Long) {
        viewModelScope.launch {
            val result = upload(drawingId)
            finish(result.fold({ "Saved to cloud" }, { it.message ?: "Upload failed." }))
        }
    }

    /** Uploads the drawing if needed, then shares it with [receiverEmail]. */
    fun share(drawingId: Long, receiverEmail: String) {
        viewModelScope.launch {
            val user = authRepository.currentUser.value
            val result = upload(drawingId).mapCatching { cloud ->
                cloudRepository.shareDrawing(cloud, user!!.email, receiverEmail).getOrThrow()
            }
            finish(result.fold({ "Shared with ${it.receiverEmail}" }, { it.message ?: "Sharing failed." }))
        }
    }

    fun clearCloudMessage() = _cloudState.update { it.copy(message = null) }

    private suspend fun upload(drawingId: Long): Result<com.example.drawingapp.model.CloudDrawing> {
        val user = authRepository.currentUser.value
            ?: return Result.failure(Exception("Please sign in first."))
        val drawing = repository.getDrawing(drawingId)
            ?: return Result.failure(Exception("That drawing no longer exists."))
        _cloudState.update { it.copy(progress = 0f, message = null) }
        val png = try {
            renderPng(drawing)
        } catch (e: Exception) {
            return Result.failure(Exception("Couldn't prepare the image for upload."))
        }
        return cloudRepository.uploadDrawing(user.uid, drawingId, drawing.title, png) { p ->
            _cloudState.update { it.copy(progress = p) }
        }
    }

    private fun finish(message: String) =
        _cloudState.update { GalleryCloudState(progress = null, message = message) }

    companion object {
        /** Builds the ViewModel with the app-wide repository instances. */
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as Application

                GalleryViewModel(
                    repository = DrawingRepository.getInstance(app),
                    cloudRepository = FirebaseCloudRepository.getInstance(),
                    authRepository = FirebaseAuthRepository.getInstance(),
                    renderPng = { drawing ->

                        val background = drawing.backgroundPath?.let { path ->
                            DrawingRenderer.loadImage(path)
                        }

                        val bitmap = DrawingRenderer.renderToBitmap(
                            strokes = drawing.strokes,
                            width = 2048,
                            height = 2048,
                            background = background
                        )

                        ByteArrayOutputStream().use { output ->
                            bitmap.compress(
                                Bitmap.CompressFormat.PNG,
                                100,
                                output
                            )
                            output.toByteArray()
                        }
                    }
                )
            }
        }
    }
}