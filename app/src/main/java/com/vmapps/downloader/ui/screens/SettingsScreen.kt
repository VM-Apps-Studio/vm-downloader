package com.vmapps.downloader.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vmapps.downloader.R
import com.vmapps.downloader.data.prefs.AppSettings
import com.vmapps.downloader.data.stats.DownloadStats
import com.vmapps.downloader.engine.RustCoreBridge
import com.vmapps.downloader.ui.formatBytes

@Composable
fun SettingsScreen(
    settings: AppSettings,
    stats: DownloadStats,
    updateStatus: String,
    ytDlpStatus: String,
    onWifiOnly: (Boolean) -> Unit,
    onChargingOnly: (Boolean) -> Unit,
    onBootResume: (Boolean) -> Unit,
    onSortByType: (Boolean) -> Unit,
    onBoostMode: (Boolean) -> Unit,
    onBrowserAdBlock: (Boolean) -> Unit,
    onBrowserPrivate: (Boolean) -> Unit,
    onDarkTheme: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onCheckUpdates: () -> Unit,
    onUpdateVideoEngine: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.tab_settings),
            style = MaterialTheme.typography.headlineSmall
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = stringResource(R.string.stats_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Total: ${stats.totalItems} · Done: ${stats.finishedCount} · Active: ${stats.activeCount} · Data: ${formatBytes(stats.totalDownloadedBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = stringResource(R.string.setting_engine_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = RustCoreBridge.engineStatus(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = ytDlpStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = onUpdateVideoEngine, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.setting_update_ytdlp))
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingToggleRow(stringResource(R.string.setting_wifi_only), settings.wifiOnly, onWifiOnly)
                SettingToggleRow(stringResource(R.string.setting_charging_only), settings.chargingOnly, onChargingOnly)
                SettingToggleRow(stringResource(R.string.setting_boot_resume), settings.autoResumeOnBoot, onBootResume)
                SettingToggleRow(stringResource(R.string.setting_sort_by_type), settings.sortByType, onSortByType)
                SettingToggleRow(stringResource(R.string.setting_boost_mode), settings.boostMode, onBoostMode)
                SettingToggleRow(stringResource(R.string.setting_browser_adblock), settings.browserAdBlock, onBrowserAdBlock)
                SettingToggleRow(stringResource(R.string.setting_browser_private), settings.browserPrivateMode, onBrowserPrivate)
                SettingToggleRow(stringResource(R.string.setting_dark_theme), settings.darkTheme, onDarkTheme)
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = stringResource(R.string.setting_updates_title), style = MaterialTheme.typography.titleMedium)
                Text(text = updateStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = onCheckUpdates, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.setting_check_updates))
                }
            }
        }

        Button(
            onClick = onExportBackup,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.setting_backup_export))
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
