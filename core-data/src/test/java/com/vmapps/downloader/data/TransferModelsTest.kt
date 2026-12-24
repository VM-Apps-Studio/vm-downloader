package com.vmapps.downloader.data

import com.vmapps.downloader.data.model.DownloadState
import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.SmartLinkDetector
import com.vmapps.downloader.data.model.TransferItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferModelsTest {

    @Test
    fun progress_clampsSafelyBetweenZeroAndOne() {
        val unknown = TransferItem(
            id = "1",
            url = "https://example.com/file.mp4",
            fileName = "file.mp4",
            savePath = "",
            type = DownloadType.VIDEO,
            state = DownloadState.DOWNLOADING,
            downloadedBytes = 100L,
            totalBytes = 0L
        )
        assertEquals(0f, unknown.progress, 0.0001f)

        val half = unknown.copy(downloadedBytes = 500L, totalBytes = 1000L)
        assertEquals(0.5f, half.progress, 0.0001f)

        val over = unknown.copy(downloadedBytes = 1500L, totalBytes = 1000L)
        assertEquals(1f, over.progress, 0.0001f)
    }

    @Test
    fun isYouTubePlaylist_ignoresRadioMixAndAcceptsRealPlaylist() {
        assertTrue(SmartLinkDetector.isYouTubePlaylist("https://www.youtube.com/playlist?list=PL1234567890"))
        assertTrue(SmartLinkDetector.isYouTubePlaylist("https://www.youtube.com/watch?v=abc&list=PL999999999"))
        assertFalse(SmartLinkDetector.isYouTubePlaylist("https://www.youtube.com/watch?v=abc&list=RDabc123"))
        assertFalse(SmartLinkDetector.isYouTubePlaylist("https://www.youtube.com/watch?v=abc"))
    }
}
