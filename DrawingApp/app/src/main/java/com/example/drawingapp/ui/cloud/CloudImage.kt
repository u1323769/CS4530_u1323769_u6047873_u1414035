/**
 * File:         CloudImage.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * Purpose:
 *   Shows an image stored in Firebase Storage (a CloudDrawing or SharedDrawing
 *   imageUrl), e.g. for thumbnails in the cloud gallery.
 *
 * Used by:
 *   - CloudGalleryScreen (Shea):
 *       CloudImage(imageUrl = drawing.imageUrl, contentDescription = drawing.title,
 *                  modifier = Modifier.size(120.dp))
 *
 * Notes:
 *   - Downloads through CloudRepository.downloadImage, so it uses the signed-in
 *     user's Firebase access (works with storage.rules).
 *   - Shrinks big images to about maxSizePx on the longest side and keeps
 *     recent ones in memory, so scrolling the gallery doesn't re-download.
 *   - Shows a spinner while loading and a "broken image" icon if it fails.
 */
package com.example.drawingapp.ui.cloud

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.drawingapp.data.FirebaseCloudRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * @param imageUrl           Firebase Storage download URL
 * @param contentDescription for screen readers (usually the drawing title)
 * @param maxSizePx          longest side to decode at; 512 is plenty for thumbnails
 * @param loadBytes          how to download the image (tests or previews can pass a fake)
 */
@Composable
fun CloudImage(
    imageUrl: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxSizePx: Int = 512,
    loadBytes: suspend (String) -> Result<ByteArray> = { url ->
        FirebaseCloudRepository.getInstance().downloadImage(url)
    }
) {
    val cacheKey = "$imageUrl@$maxSizePx"
    var image by remember(cacheKey) { mutableStateOf(CloudImageCache.get(cacheKey)) }
    var failed by remember(cacheKey) { mutableStateOf(false) }

    LaunchedEffect(cacheKey) {
        if (image != null) return@LaunchedEffect
        val bytes = loadBytes(imageUrl).getOrNull()
        val decoded = bytes?.let { withContext(Dispatchers.Default) { decodeScaled(it, maxSizePx) } }
        if (decoded != null) {
            CloudImageCache.put(cacheKey, decoded)
            image = decoded
        } else {
            failed = true
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val loaded = image
        when {
            loaded != null -> Image(
                bitmap = loaded,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()   // fill the size the caller gave
            )
            failed -> Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = "Image couldn't be loaded",
                tint = MaterialTheme.colorScheme.error
            )
            else -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        }
    }
}

/** Decodes PNG/JPEG bytes, shrinking by powers of 2 until the longest side is <= maxSizePx. */
private fun decodeScaled(bytes: ByteArray, maxSizePx: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSizePx) sample *= 2

    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
}

/** Recently shown images, kept in memory (about 16 MB) so lists scroll smoothly. */
private object CloudImageCache {
    private val cache = object : LruCache<String, ImageBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, image: ImageBitmap) {
        cache.put(key, image)
    }
}
