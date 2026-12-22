package com.vmapps.downloader.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vmapps.downloader.R
import com.vmapps.downloader.engine.SimpleAdBlocker
import java.io.ByteArrayInputStream

private val mediaExtensions = setOf("mp4", "mkv", "webm", "m3u8", "mpd", "mp3", "m4a", "opus", "zip", "apk", "pdf")

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    adBlockEnabled: Boolean,
    privateMode: Boolean,
    onSaveFoundUrl: (String) -> Unit
) {
    var address by remember { mutableStateOf("https://duckduckgo.com") }
    var activeUrl by remember { mutableStateOf("https://duckduckgo.com") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val foundUrls = remember { mutableStateListOf<String>() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { webViewRef?.goBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                singleLine = true,
                label = { Text(stringResource(R.string.browser_url_hint)) },
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = {
                val target = if (address.startsWith("http://") || address.startsWith("https://")) {
                    address
                } else {
                    "https://duckduckgo.com/?q=${address.trim().replace(" ", "+")}"
                }
                activeUrl = target
                webViewRef?.loadUrl(target)
            }) {
                Icon(Icons.Default.Refresh, contentDescription = "Go")
            }
        }

        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (adBlockEnabled) {
                AssistChip(onClick = {}, label = { Text(stringResource(R.string.browser_adblock_badge)) })
            }
            if (privateMode) {
                AssistChip(onClick = {}, label = { Text(stringResource(R.string.browser_private_badge)) })
            }
        }

        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = !privateMode
                    CookieManager.getInstance().setAcceptCookie(!privateMode)
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest
                        ): WebResourceResponse? {
                            val reqUrl = request.url.toString()
                            if (adBlockEnabled && SimpleAdBlocker.isBlocked(reqUrl)) {
                                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                            }
                            val path = request.url.path.orEmpty().lowercase()
                            val ext = path.substringAfterLast('.', "")
                            if (ext in mediaExtensions && !foundUrls.contains(reqUrl)) {
                                foundUrls.add(0, reqUrl)
                                if (foundUrls.size > 10) foundUrls.removeAt(foundUrls.lastIndex)
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (!url.isNullOrBlank()) address = url
                        }
                    }
                    loadUrl(activeUrl)
                    webViewRef = this
                }
            }
        )

        if (foundUrls.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${stringResource(R.string.browser_found_files)} (${foundUrls.size})",
                        style = MaterialTheme.typography.labelLarge
                    )
                    TextButton(onClick = { onSaveFoundUrl(foundUrls.first()) }) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Text(
                            text = stringResource(R.string.btn_download),
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
