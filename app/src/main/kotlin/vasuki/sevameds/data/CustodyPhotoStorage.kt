package vasuki.sevameds.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID

data class CapturedPhotoArtifact(
    val uriString: String,
    val sha256Digest: String
)

class CustodyPhotoStorage(private val context: Context) {

    private val photoDir: File by lazy {
        File(context.filesDir, "custody_photos").apply {
            if (!exists()) {
                mkdirs()
            }
        }
    }

    fun createCaptureFileAndUri(prefix: String): Pair<File, Uri> {
        val safePrefix = prefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(photoDir, "${safePrefix}_${UUID.randomUUID()}.jpg")
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        return file to uri
    }

    fun createCaptureUri(prefix: String): Uri {
        return createCaptureFileAndUri(prefix).second
    }

    suspend fun finalizeCapturedPhoto(uri: Uri): Result<CapturedPhotoArtifact> = withContext(Dispatchers.IO) {
        runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(8192)
                var read = stream.read(buffer)
                while (read != -1) {
                    if (read > 0) {
                        digest.update(buffer, 0, read)
                        totalBytes += read
                    }
                    read = stream.read(buffer)
                }
            } ?: error("Unable to read captured photo")

            check(totalBytes > 0L) { "Captured photo is empty" }
            val hexDigest = digest.digest().joinToString("") { "%02x".format(it) }
            CapturedPhotoArtifact(
                uriString = uri.toString(),
                sha256Digest = hexDigest
            )
        }
    }

    suspend fun loadDownsampledBitmap(uriString: String, maxDimensionPx: Int = 720): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@runCatching null
                }
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > maxDimensionPx ||
                    bounds.outHeight / sampleSize > maxDimensionPx
                ) {
                    sampleSize *= 2
                }
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                }
            }.getOrNull()
        }

    fun deleteIfUnused(uri: Uri?) {
        if (uri == null) return
        runCatching {
            context.contentResolver.delete(uri, null, null)
        }
    }
}
