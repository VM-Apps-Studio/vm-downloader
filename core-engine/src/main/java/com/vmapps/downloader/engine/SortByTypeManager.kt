package com.vmapps.downloader.engine

import com.vmapps.downloader.data.model.DownloadType
import java.io.File
import java.util.Locale

object SortByTypeManager {

    private val documentExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz")

    fun folderNameFor(fileName: String, type: DownloadType): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when {
            ext == "apk" -> "APKs"
            ext in documentExts -> "Documents"
            ext in archiveExts -> "Archives"
            type == DownloadType.VIDEO -> "Videos"
            type == DownloadType.AUDIO -> "Audio"
            type == DownloadType.IMAGE -> "Images"
            else -> "Other"
        }
    }

    fun resolveTargetDirectory(baseDir: File, fileName: String, type: DownloadType, sortByType: Boolean): File {
        val target = if (sortByType) {
            File(baseDir, folderNameFor(fileName, type))
        } else {
            baseDir
        }
        if (!target.exists()) target.mkdirs()
        return target
    }
}
