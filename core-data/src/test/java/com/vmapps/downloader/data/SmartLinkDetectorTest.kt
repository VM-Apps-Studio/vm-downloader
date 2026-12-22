package com.vmapps.downloader.data

import com.vmapps.downloader.data.model.DownloadType
import com.vmapps.downloader.data.model.SmartLinkDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartLinkDetectorTest {
    @Test
    fun detectsVideoAndMagnetAndCloud() {
        assertEquals(DownloadType.VIDEO, SmartLinkDetector.detect("https://youtu.be/abc123"))
        assertEquals(DownloadType.VIDEO, SmartLinkDetector.detect("https://www.instagram.com/reel/xyz/"))
        assertEquals(DownloadType.CLOUD_LINK, SmartLinkDetector.detect("https://drive.google.com/file/d/123/view"))
        assertEquals(DownloadType.TORRENT_MAGNET, SmartLinkDetector.detect("magnet:?xt=urn:btih:ABCDEF"))
        assertEquals(DownloadType.AUDIO, SmartLinkDetector.detect("https://example.com/song.mp3"))
        assertTrue(SmartLinkDetector.isValidLink("https://example.com/file.zip"))
    }
}
