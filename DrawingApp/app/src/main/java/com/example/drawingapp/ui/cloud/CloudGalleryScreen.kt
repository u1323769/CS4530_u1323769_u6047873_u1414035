/**
 * File:         CloudGalleryScreen.kt
 * Owner:        Shea
 * Phase:        4
 *
 * Purpose:
 *   Shows cloud drawings in three tabs: My Cloud Images, Shared by Me,
 *   Shared with Me.
 *
 * Inputs / Outputs:
 *   - In:  CloudGalleryViewModel state
 *   - Out: onBack, onOpenDrawing(drawingId) after importing
 *
 * TODO(Shea):
 *   - TabRow with the three tabs
 *   - Grid of cards: thumbnail with CloudImage(imageUrl), title, date
 *   - Shared by Me: "Shared with <email>" label + Unshare button
 *   - Shared with Me: "From <senderEmail>" label
 *   - "Shared" chip on My Cloud Images that have been shared
 *   - "Import to canvas" on every card
 *   - Spinner while loading, "Nothing here yet" when empty, error + Retry
 *   - AccountMenu in the top bar
 *
 * Note: the placeholder below was added by Caroline so the navigation route
 * builds. Keep the two parameters (onBack, onOpenDrawing) and replace the body.
 */
package com.example.drawingapp.ui.cloud

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * @param onBack        go back to the previous screen
 * @param onOpenDrawing open a drawing in the canvas (after importing a cloud image)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudGalleryScreen(
    onBack: () -> Unit,
    onOpenDrawing: (Long) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cloud gallery") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        // TODO(Shea): replace with the real tabs and grid
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Text("Cloud gallery coming soon")
        }
    }
}
