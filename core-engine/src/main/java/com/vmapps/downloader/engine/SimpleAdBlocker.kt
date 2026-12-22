package com.vmapps.downloader.engine

import java.net.URI
import java.util.Locale

/**
 * Lightweight Phase 2 host filter for the built-in browser.
 * Replaced by adblock-rust in Phase 3 for full EasyList/uBlock compatibility.
 */
object SimpleAdBlocker {
    private val blockedHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "popads.net",
        "adnxs.com",
        "taboola.com",
        "outbrain.com",
        "zedo.com"
    )

    fun isBlocked(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase(Locale.ROOT) }.getOrNull() ?: return false
        return blockedHosts.any { host == it || host.endsWith(".$it") }
    }
}
