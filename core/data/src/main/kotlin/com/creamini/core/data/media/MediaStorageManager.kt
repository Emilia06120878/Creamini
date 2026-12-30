package com.creamini.core.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import com.creamini.core.data.db.MediaAssetDao
import com.creamini.core.data.db.MediaAssetEntity
import com.creamini.core.model.MediaKind
import com.creamini.core.model.SketchDocument
import com.creamini.core.model.newUuid
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

data class StorageStats(
    val imageBytes: Long,
    val audioBytes: Long,
    val sketchBytes: Long,
    val fileBytes: Long,
    val orphanBytes: Long,
    val orphanFileCount: Int
)

@Singleton
class MediaStorageManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaAssetDao: MediaAssetDao,
    private val json: Json
) {
    val mediaRootDir: File
        get() = File(context.filesDir, "media").apply { mkdirs() }

    val fontsDir: File
        get() = File(context.filesDir, "fonts").apply { mkdirs() }

    fun newAudioOutputFile(): File {
        val dir = File(mediaRootDir, "audio").apply { mkdirs() }
        return File(dir, "voice_${System.currentTimeMillis()}_${newUuid().take(6)}.m4a")
    }

    fun newCameraTempFile(): File {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        return File(dir, "cam_${System.currentTimeMillis()}.jpg")
    }

    suspend fun importImage(noteId: String, uri: Uri, compress: Boolean): MediaAssetEntity = withContext(Dispatchers.IO) {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to open image URI")

        val finalBytes: ByteArray
        val ext: String
        val mime: String
        if (compress) {
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            if (decoded != null) {
                val scaled = scaleBitmapIfNeeded(decoded, 1920)
                val out = ByteArrayOutputStream()
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    Bitmap.CompressFormat.JPEG
                }
                scaled.compress(format, 85, out)
                if (scaled !== decoded) scaled.recycle()
                decoded.recycle()
                finalBytes = out.toByteArray()
                ext = if (format == Bitmap.CompressFormat.WEBP_LOSSY) "webp" else "jpg"
                mime = if (ext == "webp") "image/webp" else "image/jpeg"
            } else {
                finalBytes = rawBytes
                ext = "jpg"
                mime = "image/jpeg"
            }
        } else {
            finalBytes = rawBytes
            ext = "jpg"
            mime = context.contentResolver.getType(uri) ?: "image/jpeg"
        }

        val sha = sha256Bytes(finalBytes)
        val dir = File(mediaRootDir, "images").apply { mkdirs() }
        val target = File(dir, "$sha.$ext")
        if (!target.exists()) {
            target.writeBytes(finalBytes)
        }
        val entity = MediaAssetEntity(
            id = newUuid(),
            noteId = noteId,
            kind = MediaKind.IMAGE.name,
            sha256 = sha,
            localPath = target.absolutePath,
            originalName = "img_${sha.take(8)}.$ext",
            mimeType = mime,
            sizeBytes = target.length(),
            createdAt = System.currentTimeMillis()
        )
        mediaAssetDao.upsert(entity)
        entity
    }

    suspend fun saveAudioAsset(noteId: String, audioFile: File, title: String, durationMs: Long): MediaAssetEntity =
        withContext(Dispatchers.IO) {
            val bytes = audioFile.readBytes()
            val sha = sha256Bytes(bytes)
            val entity = MediaAssetEntity(
                id = newUuid(),
                noteId = noteId,
                kind = MediaKind.AUDIO.name,
                sha256 = sha,
                localPath = audioFile.absolutePath,
                originalName = title.ifBlank { audioFile.name },
                mimeType = "audio/mp4",
                sizeBytes = audioFile.length(),
                durationMs = durationMs,
                createdAt = System.currentTimeMillis()
            )
            mediaAssetDao.upsert(entity)
            entity
        }

    suspend fun saveSketch(
        noteId: String,
        sketchDocument: SketchDocument,
        previewBitmap: Bitmap,
        existingAssetId: String? = null
    ): MediaAssetEntity = withContext(Dispatchers.IO) {
        val dir = File(mediaRootDir, "sketches").apply { mkdirs() }
        val id = existingAssetId ?: newUuid()
        val pngFile = File(dir, "sketch_$id.png")
        val vecFile = File(dir, "sketch_$id.json")

        FileOutputStream(pngFile).use { previewBitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        vecFile.writeText(json.encodeToString(sketchDocument), Charsets.UTF_8)

        val sha = sha256Bytes(pngFile.readBytes())
        val entity = MediaAssetEntity(
            id = id,
            noteId = noteId,
            kind = MediaKind.SKETCH.name,
            sha256 = sha,
            localPath = pngFile.absolutePath,
            sketchVectorPath = vecFile.absolutePath,
            originalName = "sketch_$id.png",
            mimeType = "image/png",
            sizeBytes = pngFile.length() + vecFile.length(),
            createdAt = System.currentTimeMillis()
        )
        mediaAssetDao.upsert(entity)
        entity
    }

    suspend fun loadSketchDocument(vectorJsonPath: String): SketchDocument = withContext(Dispatchers.IO) {
        val f = File(vectorJsonPath)
        if (!f.exists()) return@withContext SketchDocument()
        runCatching { json.decodeFromString<SketchDocument>(f.readText(Charsets.UTF_8)) }
            .getOrDefault(SketchDocument())
    }

    suspend fun importGenericFile(
        noteId: String,
        uri: Uri,
        displayName: String,
        mimeType: String
    ): MediaAssetEntity = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to open file URI")
        val sha = sha256Bytes(bytes)
        val ext = displayName.substringAfterLast('.', "bin").take(10)
        val dir = File(mediaRootDir, "files").apply { mkdirs() }
        val target = File(dir, "${sha.take(16)}_$displayName".replace(Regex("[\\\\/:*?\"<>|]"), "_"))
        if (!target.exists()) target.writeBytes(bytes)

        val entity = MediaAssetEntity(
            id = newUuid(),
            noteId = noteId,
            kind = MediaKind.FILE.name,
            sha256 = sha,
            localPath = target.absolutePath,
            originalName = displayName,
            mimeType = mimeType.ifBlank { "application/octet-stream" },
            sizeBytes = target.length(),
            createdAt = System.currentTimeMillis()
        )
        mediaAssetDao.upsert(entity)
        entity
    }

    suspend fun importCustomFont(uri: Uri, displayName: String): File = withContext(Dispatchers.IO) {
        val cleanName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(fontsDir, "${System.currentTimeMillis()}_$cleanName")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: error("Cannot read font URI")
        // Verify typeface validity
        runCatching { android.graphics.Typeface.createFromFile(target) }.getOrElse {
            target.delete()
            throw IllegalArgumentException("Invalid .ttf/.otf font file")
        }
        target
    }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val assets = mediaAssetDao.getAll()
        val trackedPaths = buildSet {
            assets.forEach {
                add(File(it.localPath).canonicalPath)
                it.sketchVectorPath?.let { vp -> add(File(vp).canonicalPath) }
            }
        }
        var img = 0L
        var audio = 0L
        var sketch = 0L
        var file = 0L
        assets.forEach { a ->
            when (a.kind) {
                MediaKind.IMAGE.name -> img += a.sizeBytes
                MediaKind.AUDIO.name -> audio += a.sizeBytes
                MediaKind.SKETCH.name -> sketch += a.sizeBytes
                else -> file += a.sizeBytes
            }
        }
        var orphanBytes = 0L
        var orphanCount = 0
        mediaRootDir.walkTopDown().filter { it.isFile }.forEach { f ->
            if (f.canonicalPath !in trackedPaths) {
                orphanBytes += f.length()
                orphanCount++
            }
        }
        StorageStats(img, audio, sketch, file, orphanBytes, orphanCount)
    }

    suspend fun cleanOrphanFiles(): Pair<Int, Long> = withContext(Dispatchers.IO) {
        val assets = mediaAssetDao.getAll()
        val trackedPaths = buildSet {
            assets.forEach {
                add(File(it.localPath).canonicalPath)
                it.sketchVectorPath?.let { vp -> add(File(vp).canonicalPath) }
            }
        }
        var count = 0
        var freed = 0L
        mediaRootDir.walkTopDown().filter { it.isFile }.forEach { f ->
            if (f.canonicalPath !in trackedPaths) {
                val len = f.length()
                if (f.delete()) {
                    count++
                    freed += len
                }
            }
        }
        count to freed
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    companion object {
        fun sha256Bytes(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
