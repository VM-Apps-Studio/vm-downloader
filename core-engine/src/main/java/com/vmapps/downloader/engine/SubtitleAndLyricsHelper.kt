package com.vmapps.downloader.engine

import java.io.File

/**
 * Saves companion .srt subtitles or .lrc lyrics next to a downloaded video/audio file.
 */
object SubtitleAndLyricsHelper {

    fun companionFile(mediaFile: File, extension: String): File {
        val cleanExt = extension.trimStart('.').lowercase()
        val baseName = mediaFile.nameWithoutExtension
        return File(mediaFile.parentFile ?: mediaFile, "$baseName.$cleanExt")
    }

    fun saveTextCompanion(mediaFile: File, extension: String, content: String): Result<File> =
        runCatching {
            val out = companionFile(mediaFile, extension)
            out.writeText(content, Charsets.UTF_8)
            out
        }
}
