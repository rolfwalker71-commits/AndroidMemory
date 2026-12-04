package ch.rolfwalker.memory.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Pictures for the sliding puzzle: center-cropped to a square and stored in filesDir/puzzle.
 * Kept apart from the memory photos because a puzzle fills the whole screen and needs more pixels.
 */
object PuzzleStore {
    private const val SIZE = 1440
    private const val KEEP = 12
    private lateinit var dir: File

    /** Ids of the stored pictures, newest first. */
    val ids = mutableStateListOf<String>()

    fun init(ctx: Context) {
        dir = File(ctx.filesDir, "puzzle").apply { mkdirs() }
        ids.clear()
        ids.addAll(dir.listFiles { f -> f.extension == "jpg" }.orEmpty().sortedByDescending { it.lastModified() }.map { it.nameWithoutExtension })
    }

    private fun file(id: String) = File(dir, "$id.jpg")

    /** Imports one picked image; returns its id, or null if it cannot be read. */
    suspend fun import(ctx: Context, uri: Uri): String? {
        val id = withContext(Dispatchers.IO) {
            try {
                val src = ImageDecoder.createSource(ctx.contentResolver, uri)
                val bmp = ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                    val s = info.size
                    val scale = (SIZE.toFloat() / minOf(s.width, s.height)).coerceAtMost(1f)
                    dec.setTargetSize((s.width * scale).toInt().coerceAtLeast(1), (s.height * scale).toInt().coerceAtLeast(1))
                    dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                val side = minOf(bmp.width, bmp.height)
                val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
                UUID.randomUUID().toString().also { id -> file(id).outputStream().use { square.compress(Bitmap.CompressFormat.JPEG, 88, it) } }
            } catch (_: Exception) {
                null
            }
        } ?: return null
        ids.add(0, id)
        while (ids.size > KEEP) delete(ids.last())
        return id
    }

    fun delete(id: String) {
        file(id).delete()
        ids.remove(id)
    }

    /** Decodes a picture; [sample] > 1 yields a smaller version for thumbnails. */
    suspend fun load(id: String, sample: Int = 1): ImageBitmap? = withContext(Dispatchers.IO) {
        val f = file(id)
        if (!f.exists()) null else BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }
}
