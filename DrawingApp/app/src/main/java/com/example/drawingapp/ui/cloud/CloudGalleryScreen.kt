/**
 * File:         CloudGalleryScreen.kt
 * Owner:        Shea
 * Contributors:
 * Phase:        4
 *
 * Cloud gallery with three tabs (My Cloud Images, Shared by Me, Shared with Me),
 * thumbnails loaded from URLs, a "Shared" label, Unshare, and Import.
 */
package com.example.drawingapp.ui.cloud

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drawingapp.viewmodel.CloudGalleryViewModel
import com.example.drawingapp.viewmodel.CloudItem
import com.example.drawingapp.viewmodel.CloudTab
import coil.compose.AsyncImage
/**
 * @param onBack          go back to the local gallery
 * @param onOpenDrawing   open the drawing created by an import (by id)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudGalleryScreen(
    onBack: () -> Unit,
    onOpenDrawing: (Long) -> Unit,
    viewModel: CloudGalleryViewModel = viewModel(factory = CloudGalleryViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    // Show errors (with Retry) and success messages
    LaunchedEffect(state.error, state.message) {
        val text = state.error ?: state.message ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = text,
            actionLabel = if (state.error != null) "Retry" else null
        )
        viewModel.clearFeedback()
        if (result == SnackbarResult.ActionPerformed) viewModel.refresh()
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Cloud Gallery") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = state.selectedTab.ordinal) {
                CloudTab.entries.forEach { tab ->
                    Tab(
                        selected = state.selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        text = { Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }

            if (state.isLoading || state.isWorking) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            val items = state.currentItems
            if (items.isEmpty() && !state.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Nothing here yet.")
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items, key = { it.key }) { item ->
                        CloudCard(
                            item = item,
                            enabled = !state.isWorking,
                            onImport = { viewModel.importToCanvas(item, onOpenDrawing) },
                            onUnshare = { viewModel.unshare(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudCard(
    item: CloudItem,
    enabled: Boolean,
    onImport: () -> Unit,
    onUnshare: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(Color.White)
            )
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                item.subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.showSharedLabel) {
                    AssistChip(onClick = {}, label = { Text("Shared") })
                }
            }
            Row {
                TextButton(onClick = onImport, enabled = enabled) { Text("Import") }
                if (item.shareId != null) {
                    TextButton(onClick = onUnshare, enabled = enabled) { Text("Unshare") }
                }
            }
        }
    }
}
