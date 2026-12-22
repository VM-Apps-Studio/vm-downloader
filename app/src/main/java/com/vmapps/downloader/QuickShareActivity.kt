package com.vmapps.downloader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.vmapps.downloader.data.model.SmartLinkDetector
import com.vmapps.downloader.service.DownloadForegroundService
import com.vmapps.downloader.ui.theme.VmDownloaderTheme
import kotlinx.coroutines.launch

class QuickShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
        val app = application as VmDownloaderApp

        setContent {
            VmDownloaderTheme {
                Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.quick_share_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = sharedText.ifBlank { "No link found" },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3
                        )
                        if (SmartLinkDetector.isValidLink(sharedText)) {
                            Button(
                                onClick = {
                                    lifecycleScope.launch {
                                        app.settingsRepository.setUserShutdown(false)
                                        DownloadForegroundService.start(app)
                                        app.downloadEngine.enqueue(sharedText)
                                        finish()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.quick_share_start))
                            }
                        }
                    }
                }
            }
        }
    }
}
