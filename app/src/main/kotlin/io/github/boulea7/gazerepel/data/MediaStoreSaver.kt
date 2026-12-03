package io.github.boulea7.gazerepel.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.IOException

/**
 * Writes the 1080x1350 share card PNG to `Pictures/GazeRepel` via MediaStore
 * (SPEC §7/§12). minSdk 32 means no storage permission is required. The write is
 * pending until the stream finishes, then IS_PENDING is cleared so the gallery
 * indexes it. Fully offline; no network anywhere in the path.
 */
object MediaStoreSaver {

    const val ALBUM_DIR = "Pictures/GazeRepel"

    /**
     * Persists [bitmap] as a PNG and returns the content Uri, or null when the
     * MediaStore insert / write fails. Callers run this off the main thread.
     */
    fun saveShareCard(context: Context, bitmap: Bitmap, fileName: String): Uri? {
        val resolver = context.applicationContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, ALBUM_DIR)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val collection: Uri = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = try {
            resolver.insert(collection, values)
        } catch (_: Throwable) {
            null
        } ?: return null

        try {
            resolver.openOutputStream(uri, "w")?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IOException("PNG compression failed")
                }
                out.flush()
            } ?: throw IOException("No output stream for $uri")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, done, null, null)
            }
            return uri
        } catch (t: Throwable) {
            // Remove the half-written pending row so the gallery never shows a broken image.
            runCatching { resolver.delete(uri, null, null) }
            return null
        }
    }
}
