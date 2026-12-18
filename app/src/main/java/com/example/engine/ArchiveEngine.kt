package com.example.engine

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.example.util.FileSaveHelper
import com.example.util.SavedOutputFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ArchiveEngine {

    suspend fun createZipFromUris(
        context: Context,
        uris: List<Uri>,
        archiveBaseName: String,
        onProgress: (Float) -> Unit,
    ): Result<SavedOutputFile> = withContext(Dispatchers.IO) {
        runCatching {
            require(uris.isNotEmpty()) { "لطفاً حداقل یک فایل انتخاب کنید." }
            val safeName = archiveBaseName.ifBlank { "archive_${System.currentTimeMillis()}" }
            val zipFile = File(FileSaveHelper.getConvertedDir(context, "archives"), "$safeName.zip")
            val usedNames = HashSet<String>()

            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                uris.forEachIndexed { idx, uri ->
                    var entryName = FileSaveHelper.getFileDisplayName(context, uri)
                    if (!usedNames.add(entryName)) {
                        entryName = "${idx + 1}_$entryName"
                        usedNames.add(entryName)
                    }
                    zos.putNextEntry(ZipEntry(entryName))
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.copyTo(zos)
                    }
                    zos.closeEntry()
                    onProgress((idx + 1).toFloat() / uris.size.toFloat())
                }
            }
            FileSaveHelper.saveToPublicCollection(context, zipFile, "application/zip", isImage = false)
        }
    }

    suspend fun extractZipUri(
        context: Context,
        zipUri: Uri,
        onProgress: (Float) -> Unit,
    ): Result<List<SavedOutputFile>> = withContext(Dispatchers.IO) {
        runCatching {
            val baseName = FileSaveHelper.stripExtension(FileSaveHelper.getFileDisplayName(context, zipUri))
            val outDir = FileSaveHelper.getConvertedDir(context, "extracted/$baseName")
            val canonicalBase = outDir.canonicalPath
            val extracted = mutableListOf<SavedOutputFile>()

            context.contentResolver.openInputStream(zipUri)?.use { rawStream ->
                ZipInputStream(rawStream).use { zis ->
                    var entry = zis.nextEntry
                    var count = 0
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val cleanName = File(entry.name).name
                            val destFile = File(outDir, cleanName)
                            if (destFile.canonicalPath.startsWith(canonicalBase)) {
                                FileOutputStream(destFile).use { fos -> zis.copyTo(fos) }
                                val ext = destFile.extension.lowercase()
                                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                                    ?: "application/octet-stream"
                                extracted.add(
                                    FileSaveHelper.saveToPublicCollection(
                                        context = context,
                                        internalFile = destFile,
                                        mimeType = mime,
                                        isImage = mime.startsWith("image/"),
                                        subFolder = "TabdilYar/$baseName",
                                    )
                                )
                                count++
                                onProgress((count % 10) / 10f)
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: throw IllegalStateException("امکان باز کردن فایل ZIP وجود ندارد.")

            require(extracted.isNotEmpty()) { "فایل ZIP خالی بود یا فایلی برای استخراج نداشت." }
            onProgress(1f)
            extracted
        }
    }
}
