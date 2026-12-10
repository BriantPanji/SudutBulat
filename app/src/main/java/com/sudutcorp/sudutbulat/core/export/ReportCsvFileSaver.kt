package com.sudutcorp.sudutbulat.core.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Saves generated CSV reports directly to MediaStore Documents without runtime storage permissions
 * (Android 10+ / API 29+): Documents/SudutBulat/laporan/{outlet}/{fileName}.csv
 */
class ReportCsvFileSaver(
    private val context: Context
) {
    suspend fun save(payload: BuiltCsvPayload): Result<CsvExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val relativePath = "${Environment.DIRECTORY_DOCUMENTS}/SudutBulat/laporan/${payload.outletFolderSegment}"
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, payload.fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val uri = resolver.insert(collection, values)
                ?: throw IOException("Gagal membuat file di $relativePath/${payload.fileName}")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.content.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: throw IOException("Gagal membuka stream penulisan untuk ${payload.fileName}")

                val finalizeValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(uri, finalizeValues, null, null)
            } catch (e: Throwable) {
                resolver.delete(uri, null, null)
                throw e
            }

            CsvExportResult(
                uriString = uri.toString(),
                fileName = payload.fileName,
                displayPath = "$relativePath/${payload.fileName}",
                reportCount = payload.reportCount
            )
        }
    }

    fun openCsvFile(uriString: String): Boolean {
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/csv")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(intent, "Buka file CSV").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    fun shareCsvFile(uriString: String, fileName: String): Boolean {
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(
                Intent.createChooser(intent, "Bagikan $fileName").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrDefault(false)
    }
}
