package com.vmapps.downloader.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.vmapps.downloader.data.model.TransferItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object FileActionsHelper {

    fun isSingleExistingFile(item: TransferItem): Boolean {
        if (item.savePath.isBlank()) return false
        val f = File(item.savePath)
        return f.exists() && f.isFile
    }

    fun shareFile(context: Context, item: TransferItem): Result<Unit> = runCatching {
        val file = File(item.savePath)
        require(file.exists() && file.isFile) { "File not found on device" }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, item.fileName).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareMultipleFiles(context: Context, items: List<TransferItem>): Result<Unit> = runCatching {
        val valid = items.filter { isSingleExistingFile(it) }
        require(valid.isNotEmpty()) { "No shareable files selected" }
        if (valid.size == 1) {
            shareFile(context, valid.first()).getOrThrow()
            return@runCatching
        }
        val uris = ArrayList<Uri>(valid.size)
        val mimeTypes = mutableSetOf<String>()
        valid.forEach { item ->
            val file = File(item.savePath)
            uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
            val m = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
            mimeTypes.add(m)
        }
        val intentMime = when {
            mimeTypes.size == 1 -> mimeTypes.first()
            mimeTypes.all { it.startsWith("video/") } -> "video/*"
            mimeTypes.all { it.startsWith("audio/") } -> "audio/*"
            else -> "*/*"
        }
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = intentMime
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "${valid.size} files").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    suspend fun transferToTreeUri(
        context: Context,
        item: TransferItem,
        treeUri: Uri,
        move: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(item.savePath)
            require(src.exists() && src.isFile) { "Source file not found" }

            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(src.extension.lowercase())
                ?: "application/octet-stream"

            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val targetDocUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                mime,
                src.name
            ) ?: error("Could not create file in selected folder")

            val expectedBytes = src.length()
            var copiedBytes = 0L
            context.contentResolver.openOutputStream(targetDocUri)?.use { out ->
                src.inputStream().use { inp ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = inp.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        copiedBytes += read
                    }
                    out.flush()
                }
            } ?: error("Could not write to selected folder")

            if (expectedBytes > 0L && copiedBytes != expectedBytes) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, targetDocUri) }
                error("Incomplete transfer — original file kept safely")
            }

            if (move) {
                val deleted = src.delete()
                if (!deleted) {
                    error("Copied to folder, but could not remove original file")
                }
            }
            src.name
        }
    }
}
