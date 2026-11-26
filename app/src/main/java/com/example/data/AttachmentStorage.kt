package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.model.EventAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

object AttachmentStorage {

    private const val ATTACHMENTS_DIR = "attachments"
    private const val MAX_FILE_BYTES = 15L * 1024L * 1024L

    private fun attachmentsDir(context: Context): File =
        File(context.applicationContext.filesDir, ATTACHMENTS_DIR).apply { mkdirs() }

    suspend fun importFromUri(context: Context, uri: Uri): Result<EventAttachment> =
        withContext(Dispatchers.IO) {
            try {
                val appCtx = context.applicationContext
                val resolver = appCtx.contentResolver
                var displayName = "allegato"
                var fileSize = 0L

                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0) {
                                cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let {
                                    displayName = it
                                }
                            }
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                fileSize = cursor.getLong(sizeIdx)
                            }
                        }
                    }

                if (fileSize > MAX_FILE_BYTES) {
                    return@withContext Result.failure(IllegalArgumentException("Il file supera il limite di 15 MB."))
                }

                val mimeType = resolver.getType(uri) ?: run {
                    val ext = displayName.substringAfterLast('.', "").lowercase()
                    MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
                }

                val sanitized = displayName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").take(64).ifBlank { "file" }
                val extFromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                val finalName = if ('.' in sanitized || extFromMime.isNullOrBlank()) {
                    sanitized
                } else {
                    "$sanitized.$extFromMime"
                }

                val id = UUID.randomUUID().toString().take(12)
                val storedFileName = "${id}_$finalName"
                val destFile = File(attachmentsDir(appCtx), storedFileName)

                val input = resolver.openInputStream(uri)
                    ?: return@withContext Result.failure(IllegalStateException("Impossibile leggere il file selezionato."))

                var totalWritten = 0L
                input.use { src ->
                    destFile.outputStream().use { dst ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = src.read(buffer)
                            if (read <= 0) break
                            totalWritten += read
                            if (totalWritten > MAX_FILE_BYTES) {
                                dst.close()
                                destFile.delete()
                                return@withContext Result.failure(
                                    IllegalArgumentException("Il file supera il limite di 15 MB.")
                                )
                            }
                            dst.write(buffer, 0, read)
                        }
                    }
                }

                Result.success(
                    EventAttachment(
                        id = id,
                        name = displayName.take(80),
                        mimeType = mimeType,
                        localPath = storedFileName,
                        sizeBytes = totalWritten
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun resolveFile(context: Context, attachment: EventAttachment): File? {
        val dir = attachmentsDir(context).canonicalFile
        val candidate = File(dir, attachment.localPath).canonicalFile
        if (!candidate.path.startsWith(dir.path + File.separator)) return null
        return candidate.takeIf { it.exists() && it.isFile }
    }

    fun getShareableUri(context: Context, attachment: EventAttachment): Uri? {
        val file = resolveFile(context, attachment) ?: return null
        return try {
            FileProvider.getUriForFile(
                context.applicationContext,
                "${context.applicationContext.packageName}.fileprovider",
                file
            )
        } catch (_: Exception) {
            null
        }
    }

    fun openAttachment(context: Context, attachment: EventAttachment): Result<Unit> {
        val uri = getShareableUri(context, attachment)
            ?: return Result.failure(IllegalStateException("File allegato non disponibile su questo dispositivo."))
        return try {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, attachment.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(viewIntent, "Apri ${attachment.name}").apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun deleteLocalFile(context: Context, attachment: EventAttachment) {
        resolveFile(context, attachment)?.delete()
    }

    suspend fun loadThumbnailBitmap(
        context: Context,
        attachment: EventAttachment,
        maxDimPx: Int = 256
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (!attachment.isImage) return@withContext null
        val file = resolveFile(context, attachment) ?: return@withContext null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDimPx || bounds.outHeight / sampleSize > maxDimPx) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }
}
