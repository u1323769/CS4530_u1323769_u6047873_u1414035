/**
 * File:         CloudGalleryViewModel.kt
 * Owner:        Shea
 * Contributors:
 * Phase:        4
 *
 * Loads My Cloud Images, Shared by Me and Shared with Me for CloudGalleryScreen,
 * and handles unshare and importing a cloud image into the drawing canvas.
 * Flow: ViewModel -> CloudRepository -> Firebase.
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
import com.example.drawingapp.data.FirebaseCloudRepository
import com.example.drawingapp.model.NEW_DRAWING_ID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream

enum class CloudTab(val title: String) {
    MY_IMAGES("My Cloud Images"),
    SHARED_BY_ME("Shared by Me"),
    SHARED_WITH_ME("Shared with Me")
}

/** One thumbnail card in the cloud gallery, whichever list it came from. */
data class CloudItem(
    val key: String,
    val title: String,
    val imageUrl: String,
    val showSharedLabel: Boolean,
    val subtitle: String? = null,
    /** Set only for Shared by Me items, so the Unshare button knows what to remove. */
    val shareId: String? = null
)

data class CloudGalleryUiState(
    val selectedTab: CloudTab = CloudTab.MY_IMAGES,
    val myImages: List<CloudItem> = emptyList(),
    val sharedByMe: List<CloudItem> = emptyList(),
    val sharedWithMe: List<CloudItem> = emptyList(),
    val isLoading: Boolean = false,
    /** True while an import or unshare is running (shows a progress bar). */
    val isWorking: Boolean = false,
    val message: String? = null,
    val error: String? = null
) {
    val currentItems: List<CloudItem>
        get() = when (selectedTab) {
            CloudTab.MY_IMAGES -> myImages
            CloudTab.SHARED_BY_ME -> sharedByMe
            CloudTab.SHARED_WITH_ME -> sharedWithMe
        }
}

/**
 * @param saveImported saves downloaded PNG bytes as a new local drawing and returns its id
 *                     (kept as a lambda so tests don't need a real DrawingRepository)
 */
class CloudGalleryViewModel(
    private val cloudRepository: CloudRepository,
    private val authRepository: AuthRepository,
    private val saveImported: suspend (title: String, png: ByteArray) -> Long
) : ViewModel() {

    private val _uiState = MutableStateFlow(CloudGalleryUiState())
    val uiState: StateFlow<CloudGalleryUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun selectTab(tab: CloudTab) = _uiState.update { it.copy(selectedTab = tab) }

    /** Reloads all three lists. A failed list keeps its old contents. */
    fun refresh() {
        val user = authRepository.currentUser.value
        if (user == null) {
            _uiState.update { it.copy(error = "Please sign in to see your cloud images.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val mine = cloudRepository.getMyDrawings(user.uid)
            val byMe = cloudRepository.getSharedByMe(user.uid)
            val withMe = cloudRepository.getSharedWithMe(user.email)

            _uiState.update { s ->
                s.copy(
                    myImages = mine.getOrNull()?.map { d ->
                        CloudItem("my_${d.id}", d.title, d.imageUrl, showSharedLabel = d.isShared)
                    } ?: s.myImages,
                    sharedByMe = byMe.getOrNull()?.map { d ->
                        CloudItem(
                            "by_${d.id}", d.title, d.imageUrl, showSharedLabel = true,
                            subtitle = "To ${d.receiverEmail}", shareId = d.id
                        )
                    } ?: s.sharedByMe,
                    sharedWithMe = withMe.getOrNull()?.map { d ->
                        CloudItem(
                            "with_${d.id}", d.title, d.imageUrl, showSharedLabel = true,
                            subtitle = "From ${d.senderEmail}"
                        )
                    } ?: s.sharedWithMe,
                    isLoading = false,
                    error = listOf(mine, byMe, withMe)
                        .firstNotNullOfOrNull { it.exceptionOrNull() }?.message
                )
            }
        }
    }

    /** Stops sharing one drawing with one person, then reloads the lists. */
    fun unshare(item: CloudItem) {
        val shareId = item.shareId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, error = null) }
            cloudRepository.unshare(shareId)
                .onSuccess {
                    _uiState.update { it.copy(isWorking = false, message = "Stopped sharing \"${item.title}\"") }
                    refresh()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isWorking = false, error = e.message) }
                }
        }
    }

    /** Downloads the image and saves it as a new local drawing, then reports its id. */
    fun importToCanvas(item: CloudItem, onImported: (Long) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, error = null) }
            cloudRepository.downloadImage(item.imageUrl)
                .onSuccess { bytes ->
                    val id = saveImported(item.title, bytes)
                    _uiState.update { it.copy(isWorking = false, message = "Imported \"${item.title}\"") }
                    onImported(id)
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isWorking = false, error = e.message) }
                }
        }
    }

    fun clearFeedback() = _uiState.update { it.copy(message = null, error = null) }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as Application
                val drawings = DrawingRepository.getInstance(app)
                CloudGalleryViewModel(
                    cloudRepository = FirebaseCloudRepository.getInstance(),
                    authRepository = FirebaseAuthRepository.getInstance(),
                    saveImported = { title, png ->
                        // Same steps as GalleryViewModel.importImage, but from downloaded bytes
                        val path = drawings.importImage(ByteArrayInputStream(png))
                        drawings.saveDrawing(
                            id = NEW_DRAWING_ID,
                            title = title,
                            strokes = emptyList(),
                            backgroundPath = path,
                            thumbnail = null
                        )
                    }
                )
            }
        }
    }
}