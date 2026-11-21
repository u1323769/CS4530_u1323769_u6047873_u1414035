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
 *   - Grid of cards: thumbnail from imageUrl (Coil AsyncImage), title, date
 *   - Shared by Me: "Shared with <email>" label + Unshare button
 *   - Shared with Me: "From <senderEmail>" label
 *   - "Shared" chip on My Cloud Images that have been shared
 *   - "Import to canvas" on every card
 *   - Spinner while loading, "Nothing here yet" when empty, error + Retry
 *   - AccountMenu in the top bar
 */
package com.example.drawingapp.ui.cloud

