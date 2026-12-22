package com.vmapps.downloader.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vmapps.downloader.data.prefs.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = SettingsRepository(context).settings.first()
                // Respect user shutdown intent: never auto-restart what the user explicitly stopped.
                if (prefs.autoResumeOnBoot && !prefs.userShutdown) {
                    DownloadForegroundService.start(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
