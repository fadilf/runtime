package com.fadileledath.runtimeinsights

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shared across screens; package-manager and bitmap work never run during composition. */
class AppIconCache(private val context: Context) {
    private val cache = LruCache<String, ImageBitmap>(100)
    suspend fun load(packageName: String): ImageBitmap? = withContext(Dispatchers.IO) {
        cache.get(packageName) ?: runCatching {
            context.packageManager.getApplicationIcon(packageName).toBitmap(96, 96).asImageBitmap()
        }.getOrNull()?.also { cache.put(packageName, it) }
    }
}
