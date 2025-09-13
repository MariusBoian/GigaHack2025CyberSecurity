package md.evo.cyber.core.util

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface.TAG_GPS_LATITUDE
import android.media.ExifInterface.TAG_GPS_LATITUDE_REF
import android.media.ExifInterface.TAG_GPS_LONGITUDE
import android.media.ExifInterface.TAG_GPS_LONGITUDE_REF
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.InputStream
import java.security.MessageDigest

object FileHash {
    /** Streamed SHA-256 for content Uris (memory-safe). */
    fun sha256(context: Context, uri: Uri): String = context.contentResolver.openInputStream(uri).use { input ->
        requireNotNull(input) { "Cannot open input stream for $uri" }
        digestStream("SHA-256", input)
    }

    /** SHA-256 for raw bytes. */
    fun sha256(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(bytes)
        return md.digest().toHex()
    }

    private fun digestStream(alg: String, input: InputStream): String {
        val md = MessageDigest.getInstance(alg)
        val buf = ByteArray(DEFAULT_BUF)
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            md.update(buf, 0, read)
        }
        return md.digest().toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private const val DEFAULT_BUF = 64 * 1024
}

/** Re-encodes images to strip EXIF/metadata. Falls back to original bytes if decoding fails. */
object EXIFStripper {
    /**
     * Returns new bytes with metadata removed. Prefer PNG (lossless). If the image is huge,
     * samples it down to avoid OOM.
     */
    fun strip(context: Context, uri: Uri, targetPixels: Int = 3_000_000): ByteArray {
        val cr: ContentResolver = context.contentResolver

        // Probe size
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }

        // Compute sample to keep under targetPixels
        var sample = 1
        if (opts.outWidth > 0 && opts.outHeight > 0) {
            val pixels = opts.outWidth.toLong() * opts.outHeight
            while (pixels / (sample * sample) > targetPixels) sample *= 2
        }

        val decode = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp: Bitmap? = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decode) }
        bmp ?: return cr.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)

        // Clear EXIF if present (in case we later choose JPEG)
        runCatching {
            cr.openInputStream(uri)?.use { ExifInterface(it) }?.apply {
                listOf(TAG_GPS_LATITUDE, TAG_GPS_LONGITUDE, TAG_GPS_LATITUDE_REF, TAG_GPS_LONGITUDE_REF).forEach {
                    setAttribute(it, null)
                }
                // We don’t write back to the original file; re-encoding below discards metadata anyway.
            }
        }

        // Prefer PNG: strips metadata by design
        return java.io.ByteArrayOutputStream().use { out ->
            // If PNG fails, fall back to JPEG (90%); both paths drop EXIF.
            if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                out.reset()
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            out.toByteArray()
        }.also { bmp.recycle() }
    }
}
