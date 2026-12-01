package ch.rolfwalker.memory.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * The player's own photo cards: imported from the media library (Photo Picker), center-cropped to a
 * square and stored as JPEG in filesDir/photos. Photos received from a network host are kept in
 * cacheDir/net-photos.
 */
object PhotoStore {
    private const val SIZE = 480
    private lateinit var own: File
    private lateinit var net: File

    /** Ids of the own photos, newest first. */
    val ids = mutableStateListOf<String>()

    /** Bumped whenever a photo file appears, so cards waiting for a network photo recompose. */
    var version by mutableIntStateOf(0)
        private set

    private val cache = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun init(ctx: Context) {
        own = File(ctx.filesDir, "photos").apply { mkdirs() }
        net = File(ctx.cacheDir, "net-photos").apply { mkdirs() }
        ids.clear()
        ids.addAll(own.listFiles { f -> f.extension == "jpg" }.orEmpty().sortedByDescending { it.lastModified() }.map { it.nameWithoutExtension })
    }

    fun file(id: String): File? {
        val safe = id.filter { it.isLetterOrDigit() || it == '-' }
        return File(own, "$safe.jpg").takeIf { it.exists() } ?: File(net, "$safe.jpg").takeIf { it.exists() }
    }

    fun bytes(id: String): ByteArray? = file(id)?.readBytes()

    /** Imports picked images; returns the number of photos added. */
    suspend fun import(ctx: Context, uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var added = 0
        for (uri in uris) {
            try {
                val src = ImageDecoder.createSource(ctx.contentResolver, uri)
                val bmp = ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                    val s = info.size
                    val scale = (SIZE * 1.5f / minOf(s.width, s.height)).coerceAtMost(1f)
                    dec.setTargetSize((s.width * scale).toInt().coerceAtLeast(1), (s.height * scale).toInt().coerceAtLeast(1))
                    dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                val square = centerSquare(bmp)
                val id = UUID.randomUUID().toString()
                File(own, "$id.jpg").outputStream().use { square.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                withContext(Dispatchers.Main) { ids.add(0, id) }
                added++
            } catch (_: Exception) {
                // unreadable image: skip it
            }
        }
        added
    }

    private fun centerSquare(src: Bitmap): Bitmap {
        val side = minOf(src.width, src.height)
        val cropped = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        return if (side > SIZE) Bitmap.createScaledBitmap(cropped, SIZE, SIZE, true) else cropped
    }

    fun delete(id: String) {
        file(id)?.delete()
        cache.remove(id)
        ids.remove(id)
    }

    fun deleteAll() = ids.toList().forEach { delete(it) }

    /** Stores a photo received from the network host. */
    suspend fun storeReceived(id: String, data: ByteArray) = withContext(Dispatchers.IO) {
        val safe = id.filter { it.isLetterOrDigit() || it == '-' }
        if (File(own, "$safe.jpg").exists()) return@withContext
        File(net, "$safe.jpg").writeBytes(data)
        withContext(Dispatchers.Main) { version++ }
    }

    fun clearReceived() {
        net.listFiles()?.forEach { it.delete() }
    }

    fun cached(id: String): ImageBitmap? = cache.get(id)

    suspend fun load(id: String): ImageBitmap? = cache.get(id) ?: withContext(Dispatchers.IO) {
        val f = file(id) ?: return@withContext null
        val bmp = BitmapFactory.decodeFile(f.path)?.asImageBitmap() ?: return@withContext null
        cache.put(id, bmp)
        bmp
    }
}
