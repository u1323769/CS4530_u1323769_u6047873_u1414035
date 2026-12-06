/**
 * File:         GalleryScreen.kt
 * Owner:        Shea
 * Phase:        4 (Phase 2 original, updated)
 *
 * Main screen after the splash: shows all saved drawings and a button
 * to start a new one. Phase 4 adds the account menu, a cloud gallery
 * button, and Save to cloud / Share on each drawing.
 */
package com.example.drawingapp.ui.gallery

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drawingapp.model.DrawingSummary
import com.example.drawingapp.share.rememberImagePicker
import com.example.drawingapp.ui.auth.AccountMenu
import com.example.drawingapp.ui.cloud.ShareDialog
import com.example.drawingapp.ui.drawing.DrawingRenderer
import com.example.drawingapp.viewmodel.GalleryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/**
 * @param onNewDrawing       navigate to an empty drawing
 * @param onOpenDrawing      navigate to the drawing with this id
 * @param onAnalyzeDrawing   navigate to the analysis screen for this drawing id
 * @param onOpenCloudGallery navigate to the cloud gallery (Routes.cloudGallery())
 * @param userEmail          signed-in user's email, shown in the account menu
 * @param onSignOut          sign out (handled by the caller / AuthViewModel)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    onNewDrawing: () -> Unit,
    onOpenDrawing: (Long) -> Unit,
    onAnalyzeDrawing: (Long) -> Unit,
    onOpenCloudGallery: () -> Unit,
    userEmail: String?,
    onSignOut: () -> Unit,
    viewModel: GalleryViewModel = viewModel(factory = GalleryViewModel.Factory)
) {
    val drawings by viewModel.drawings.collectAsStateWithLifecycle()
    val cloud by viewModel.cloudState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<DrawingSummary?>(null) }
    var pendingShare by remember { mutableStateOf<DrawingSummary?>(null) }
    val snackbar = remember { SnackbarHostState() }

    // Show "Saved to cloud", "Shared with ...", and any upload/share error
    LaunchedEffect(cloud.message) {
        cloud.message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearCloudMessage()
        }
    }

    val context = LocalContext.current
    var pendingLocalNetworkAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val localNetworkPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingLocalNetworkAction
        pendingLocalNetworkAction = null
        if (granted) {
            action?.invoke()
        } else {
            coroutineScope.launch {
                snackbar.showSnackbar("Local network access is needed to use the image server.")
            }
        }
    }
    val runWithLocalNetworkAccess: (() -> Unit) -> Unit = { action ->
        val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
        if (Build.VERSION.SDK_INT < 37 ||
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        ) {
            action()
        } else {
            pendingLocalNetworkAction = action
            localNetworkPermissionLauncher.launch(permission)
        }
    }
    val pickImage = rememberImagePicker { uri ->
        context.contentResolver.openInputStream(uri)?.let { input ->
            // After an import, go straight to the analysis screen
            viewModel.importImage(input, onAnalyzeDrawing)
        }
    }

    Scaffold(
        topBar = {
            // Title + email on the left, icon-only buttons on the right, so the
            // title always has room and never wraps into a narrow column.
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "My Drawings",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        userEmail?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = pickImage) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Import image")
                    }
                    IconButton(onClick = { runWithLocalNetworkAccess(onOpenCloudGallery) }) {
                        Icon(Icons.Default.Cloud, contentDescription = "Cloud gallery")
                    }
                    AccountMenu(
                        onSignedOut = onSignOut,
                        showEmail = false   // email is shown under the title instead
                    )
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewDrawing,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("New drawing") }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            // Upload progress
            cloud.progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }

            if (drawings.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No drawings yet. Tap \"New drawing\" to start.")
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(drawings, key = { it.id }) { drawing ->
                        DrawingCard(
                            drawing = drawing,
                            onOpen = { onOpenDrawing(drawing.id) },
                            onAnalyze = { onAnalyzeDrawing(drawing.id) },
                            onSaveToCloud = { runWithLocalNetworkAccess { viewModel.saveToCloud(drawing.id) } },
                            onShare = { runWithLocalNetworkAccess { pendingShare = drawing } },
                            onDelete = { pendingDelete = drawing }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete drawing?") },
            text = { Text("\"${target.title}\" will be permanently removed.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteDrawing(target.id)
                    pendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    pendingShare?.let { target ->
        ShareDialog(
            drawingTitle = target.title,
            currentUserEmail = userEmail ?: "",
            onShare = { email ->
                viewModel.share(target.id, email)
                pendingShare = null
            },
            onDismiss = {
                pendingShare = null
            }
        )
    }
}

@Composable
private fun DrawingCard(
    drawing: DrawingSummary,
    onOpen: () -> Unit,
    onAnalyze: () -> Unit,
    onSaveToCloud: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column {
            DrawingThumbnail(
                path = drawing.thumbnailPath,
                updatedAt = drawing.updatedAt,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        drawing.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        DateFormat.getDateInstance(DateFormat.SHORT).format(Date(drawing.updatedAt)),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Options for ${drawing.title}")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        // Only drawings with an imported image can be analyzed
                        if (drawing.hasBackgroundImage) {
                            DropdownMenuItem(
                                text = { Text("Analyze") },
                                onClick = {
                                    menuOpen = false
                                    onAnalyze()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Save to cloud") },
                            onClick = {
                                menuOpen = false
                                onSaveToCloud()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            onClick = {
                                menuOpen = false
                                onShare()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shows the saved thumbnail file. [updatedAt] is a key so the image reloads
 * when the drawing is re-saved over the same file path.
 */
@Composable
private fun DrawingThumbnail(path: String?, updatedAt: Long, modifier: Modifier = Modifier) {
    val image by produceState<ImageBitmap?>(initialValue = null, path, updatedAt) {
        value = path?.let { withContext(Dispatchers.IO) { DrawingRenderer.loadImage(it, 512) } }
    }

    Box(modifier.background(Color.White), contentAlignment = Alignment.Center) {
        image?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}