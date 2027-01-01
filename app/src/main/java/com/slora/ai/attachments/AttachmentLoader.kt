package com.slora.ai.attachments

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.slora.ai.network.ChatPart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream

data class PendingAttachment(
    val name: String,
    val kind: Kind,
    val sizeBytes: Long,
    /** Held in memory only for the next message. Never written to the database. */
    val part: ChatPart,
) {
    enum class Kind { IMAGE, PDF, TEXT }
}

class AttachmentException(message: String) : Exception(message)

/**
 * Reads picked files through the Storage Access Framework with size limits, and downsizes images
 * before they reach memory-hungry code paths. Works within a 4 GB device's budget.
 */
object AttachmentLoader {
    const val MAX_ATTACHMENTS = 4
    const val MAX_IMAGE_SOURCE_BYTES = 20L * 1024 * 1024
    const val MAX_PDF_BYTES = 10L * 1024 * 1024
    const val MAX_TEXT_BYTES = 256L * 1024
    private const val MAX_IMAGE_SIDE = 1280
    private val textExtensions = setOf("txt", "md", "csv", "json", "xml", "log", "kt", "java", "py", "js", "ts", "html", "css")

    suspend fun load(context: Context, uri: Uri): Result<PendingAttachment> = withContext(Dispatchers.IO) {
        runCatching { loadBlocking(context, uri) }
    }

    private fun loadBlocking(context: Context, uri: Uri): PendingAttachment {
        val resolver = context.contentResolver
        val name = queryName(context, uri) ?: "attachment"
        val mime = resolver.getType(uri).orEmpty()
        val ext = name.substringAfterLast('.', "").lowercase()

        return when {
            mime.startsWith("image/") -> {
                val raw = readLimited(context, uri, MAX_IMAGE_SOURCE_BYTES)
                val jpeg = downscaleToJpeg(raw)
                PendingAttachment(
                    name, PendingAttachment.Kind.IMAGE, jpeg.size.toLong(),
                    ChatPart.Inline("image/jpeg", Base64.encodeToString(jpeg, Base64.NO_WRAP)),
                )
            }
            mime == "application/pdf" || ext == "pdf" -> {
                val raw = readLimited(context, uri, MAX_PDF_BYTES)
                PendingAttachment(
                    name, PendingAttachment.Kind.PDF, raw.size.toLong(),
                    ChatPart.Inline("application/pdf", Base64.encodeToString(raw, Base64.NO_WRAP)),
                )
            }
            mime.startsWith("text/") || ext in textExtensions -> {
                val raw = readLimited(context, uri, MAX_TEXT_BYTES)
                val text = String(raw, Charsets.UTF_8)
                PendingAttachment(
                    name, PendingAttachment.Kind.TEXT, raw.size.toLong(),
                    ChatPart.Text("File \"$name\":\n$text"),
                )
            }
            else -> throw AttachmentException("\"$name\" is not a supported type. Use an image, PDF, or text file.")
        }
    }

    private fun readLimited(context: Context, uri: Uri, maxBytes: Long): ByteArray {
        val stream: InputStream = context.contentResolver.openInputStream(uri)
            ?: throw AttachmentException("Could not open the file.")
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n <= 0) break
                total += n
                if (total > maxBytes) {
                    throw AttachmentException("File is larger than ${maxBytes / (1024 * 1024)} MB. Choose a smaller file.")
                }
                out.write(buffer, 0, n)
            }
            return out.toByteArray()
        }
    }

    private fun downscaleToJpeg(bytes: ByteArray): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw AttachmentException("That image could not be read.")
        var sample = 1
        while (bounds.outWidth / sample > MAX_IMAGE_SIDE * 2 || bounds.outHeight / sample > MAX_IMAGE_SIDE * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            ?: throw AttachmentException("That image could not be decoded.")
        val scaled = scaleDown(bitmap)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
        return out.toByteArray()
    }

    private fun scaleDown(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= MAX_IMAGE_SIDE) return bitmap
        val ratio = MAX_IMAGE_SIDE.toFloat() / longest
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt(), true)
    }

    private fun queryName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
}
