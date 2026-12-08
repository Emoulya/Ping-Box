package com.pingbox.app.data.local.icons

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import com.pingbox.app.core.dispatchers.DispatcherProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cache ikon aplikasi di memori (LRU) dan penyimpanan internal agar ikon tetap muncul meski app sumber dihapus.
 */
@Singleton
class AppIconDiskCache @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatcherProvider: DispatcherProvider
) {
    private val memoryCache = LruCache<String, ImageBitmap>(MAX_MEMORY_ICONS)
    private val iconDirectory: File by lazy {
        File(context.filesDir, ICON_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    suspend fun getIcon(packageName: String): ImageBitmap? {
        memoryCache.get(packageName)?.let { return it }

        return withContext(dispatcherProvider.io) {
            memoryCache.get(packageName)?.let { return@withContext it }

            val cachedFile = fileForPackage(packageName)
            if (cachedFile.exists()) {
                val bitmap = BitmapFactory.decodeFile(cachedFile.absolutePath)
                if (bitmap != null) {
                    val imageBitmap = bitmap.asImageBitmap()
                    memoryCache.put(packageName, imageBitmap)
                    return@withContext imageBitmap
                }
            }

            captureFromPackageManager(packageName)?.let { bitmap ->
                writeIconToDisk(cachedFile, bitmap)
                val imageBitmap = bitmap.asImageBitmap()
                memoryCache.put(packageName, imageBitmap)
                return@withContext imageBitmap
            }

            null
        }
    }

    suspend fun cacheIconIfNeeded(packageName: String) {
        withContext(dispatcherProvider.io) {
            val file = fileForPackage(packageName)
            if (file.exists()) return@withContext
            val bitmap = captureFromPackageManager(packageName) ?: return@withContext
            writeIconToDisk(file, bitmap)
            memoryCache.put(packageName, bitmap.asImageBitmap())
        }
    }

    private fun captureFromPackageManager(packageName: String): Bitmap? {
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawableToBitmap(drawable)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, ICON_SIZE_PX, ICON_SIZE_PX, true)
        }
        val bitmap = createBitmap(ICON_SIZE_PX, ICON_SIZE_PX)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun writeIconToDisk(targetFile: File, bitmap: Bitmap) {
        runCatching {
            FileOutputStream(targetFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
            }
        }
    }

    private fun fileForPackage(packageName: String): File {
        val safeName = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(iconDirectory, "$safeName.png")
    }

    private companion object {
        const val ICON_DIR_NAME = "app_icons"
        const val ICON_SIZE_PX = 96
        const val MAX_MEMORY_ICONS = 80
    }
}
