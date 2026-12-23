package com.example.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Manages durable local copies of user-selected Google Photos / Photo Picker images so the
 * Photos Live Tile continues displaying them reliably after app restarts and reboots.
 *
 * Zero broad storage permissions are used: images are read solely from the one-time URI grant
 * returned by the Android Photo Picker or Google Photos picker intent, downsampled cleanly to
 * keep storage minimal, deduplicated by content hash, and stored under `filesDir/photo_tile/`.
 */
@Singleton
class PhotoTileRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val storageDir: File
        get() = File(context.filesDir, PHOTO_TILE_DIR).apply { mkdirs() }

    /**
     * Checks whether the Google Photos Android app (`com.google.android.apps.photos`) is installed.
     */
    fun isGooglePhotosInstalled(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    GOOGLE_PHOTOS_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(GOOGLE_PHOTOS_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Copies and optimizes one or more picked [uris] into durable app-internal storage.
     * Returns the list of newly saved `file://` URI strings (already deduplicated against [existingUris]).
     */
    suspend fun importPickedPhotos(
        uris: List<Uri>,
        existingUris: List<String>,
        maxTotalPhotos: Int = MAX_STORED_PHOTOS
    ): ImportResult = withContext(Dispatchers.IO) {
        val dir = storageDir
        val existingSet = existingUris.toMutableSet()
        val existingHashes = existingUris
            .mapNotNull { extractFileIfLocal(it)?.nameWithoutExtension?.removePrefix("gphoto_") }
            .toMutableSet()

        val newlySaved = mutableListOf<String>()
        var skippedDuplicates = 0
        var failedCount = 0

        for (uri in uris) {
            if (existingSet.size >= maxTotalPhotos) break

            val savedUri = runCatching {
                val decoded = decodeDownsampledBitmap(uri, MAX_EDGE_PX)
                    ?: throw IllegalStateException("Unable to decode image")

                val jpegBytes = try {
                    ByteArrayOutputStream().use { baos ->
                        decoded.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos)
                        baos.toByteArray()
                    }
                } finally {
                    if (!decoded.isRecycled) decoded.recycle()
                }

                val hash = sha256Short(jpegBytes)
                if (hash in existingHashes) {
                    skippedDuplicates++
                    return@runCatching null
                }

                val outFile = File(dir, "gphoto_${hash}.jpg")
                if (!outFile.exists()) {
                    outFile.writeBytes(jpegBytes)
                }
                existingHashes.add(hash)
                Uri.fromFile(outFile).toString()
            }.onFailure {
                failedCount++
            }.getOrNull()

            if (savedUri != null && savedUri !in existingSet) {
                existingSet.add(savedUri)
                newlySaved.add(savedUri)
            }
        }

        ImportResult(
            addedUris = newlySaved,
            skippedDuplicates = skippedDuplicates,
            failedCount = failedCount
        )
    }

    /**
     * Deletes the backing local file for [uriString] if it lives inside our managed directory.
     */
    suspend fun deleteLocalPhoto(uriString: String) = withContext(Dispatchers.IO) {
        val file = extractFileIfLocal(uriString) ?: return@withContext
        if (file.exists()) {
            runCatching { file.delete() }
        }
    }

    /**
     * Removes all managed photo tile files from internal storage.
     */
    suspend fun clearAllLocalPhotos() = withContext(Dispatchers.IO) {
        val dir = storageDir
        dir.listFiles()?.forEach { file ->
            runCatching { file.delete() }
        }
    }

    /**
     * Filters out local `file://` URIs whose files no longer exist on disk.
     * External `content://` URIs are kept only if they can still be opened right now.
     */
    suspend fun filterReadableUris(uris: List<String>): List<String> = withContext(Dispatchers.IO) {
        uris.filter { raw ->
            val parsed = runCatching { Uri.parse(raw) }.getOrNull() ?: return@filter false
            when (parsed.scheme) {
                "file" -> parsed.path?.let { File(it).exists() && File(it).length() > 0L } == true
                "content" -> runCatching {
                    context.contentResolver.openInputStream(parsed)?.use { true } ?: false
                }.getOrDefault(false)
                else -> false
            }
        }
    }

    private fun extractFileIfLocal(uriString: String): File? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme != "file") return null
        val path = uri.path ?: return null
        val candidate = File(path)
        val managedPrefix = runCatching { storageDir.canonicalPath }.getOrNull() ?: return null
        val candidatePath = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        return if (candidatePath.startsWith(managedPrefix)) candidate else null
    }

    private fun decodeDownsampledBitmap(uri: Uri, maxEdgePx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val largest = max(width, height)
                if (largest > maxEdgePx) {
                    val scale = maxEdgePx.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        }

        // API 26–27 fallback with EXIF orientation support
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val largest = max(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (largest / sampleSize > maxEdgePx * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val rotated = applyExifOrientation(decoded, orientation)
        val outLargest = max(rotated.width, rotated.height)
        if (outLargest <= maxEdgePx) return rotated

        val scale = maxEdgePx.toFloat() / outLargest.toFloat()
        val scaled = Bitmap.createScaledBitmap(
            rotated,
            (rotated.width * scale).roundToInt().coerceAtLeast(1),
            (rotated.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
        if (scaled != rotated && !rotated.isRecycled) rotated.recycle()
        return scaled
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed != bitmap && !bitmap.isRecycled) bitmap.recycle()
        return transformed
    }

    private fun sha256Short(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    data class ImportResult(
        val addedUris: List<String>,
        val skippedDuplicates: Int,
        val failedCount: Int
    )

    companion object {
        const val GOOGLE_PHOTOS_PACKAGE = "com.google.android.apps.photos"
        const val MAX_STORED_PHOTOS = 50
        private const val PHOTO_TILE_DIR = "photo_tile"
        private const val MAX_EDGE_PX = 1080
        private const val JPEG_QUALITY = 85
    }
}
