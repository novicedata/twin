package com.novicedata.twin

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.StringRes

internal enum class WallpaperSave(@StringRes val message: Int) {
    SAVED(R.string.blurred_wallpaper_saved),
    SKIPPED(R.string.blurred_wallpaper_missing),
    FAILED(R.string.blurred_wallpaper_failed),
}

/** Only called on a tap, on an IO dispatcher. Each screen can succeed independently. */
internal fun saveBlurredWallpapers(
    context: Context,
    write: (WallpaperCopyKey, Bitmap) -> Unit = { key, bitmap -> writeWallpaper(context, key, bitmap) },
): Map<WallpaperCopyKey, WallpaperSave> = WallpaperCopyKey.entries.associateWith { key ->
    try {
        val bitmap = blurredWallpaperForExport(context, key) ?: return@associateWith WallpaperSave.SKIPPED
        write(key, bitmap)
        WallpaperSave.SAVED
    } catch (_: Exception) {
        WallpaperSave.FAILED
    }
}

private fun writeWallpaper(context: Context, key: WallpaperCopyKey, bitmap: Bitmap) {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, TwinFiles.datedName("Twin-blur-${key.name.lowercase()}", "png"))
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/${TwinFiles.FOLDER}/")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
    try {
        checkNotNull(resolver.openOutputStream(uri, "w")).use { stream ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
        }
        val publish = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
        check(resolver.update(uri, publish, null, null) == 1)
    } catch (error: Exception) {
        resolver.delete(uri, null, null)
        throw error
    }
}
