package com.vmapps.downloader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vmapps.downloader.ui.MainViewModel
import com.vmapps.downloader.ui.screens.BrowserScreen
import com.vmapps.downloader.ui.screens.DiscoverScreen
import com.vmapps.downloader.ui.screens.DownloadsScreen
import com.vmapps.downloader.ui.screens.SettingsScreen
import com.vmapps.downloader.ui.theme.VmDownloaderTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by viewModel.settings.collectAsState()
            val transfers by viewModel.transfers.collectAsState()
            val stats by viewModel.stats.collectAsState()
            val updateStatus by viewModel.updateStatus.collectAsState()
            val selectedFilter by viewModel.selectedFilter.collectAsState()
            val inputError by viewModel.inputError.collectAsState()
            var tab by rememberSaveable { mutableIntStateOf(0) }

            VmDownloaderTheme(darkTheme = settings.darkTheme) {
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = tab == 0,
                                onClick = { tab = 0 },
                                icon = { Icon(Icons.Default.Download, contentDescription = null) },
                                label = { Text(stringResource(R.string.tab_downloads)) }
                            )
                            NavigationBarItem(
                                selected = tab == 1,
                                onClick = { tab = 1 },
                                icon = { Icon(Icons.Default.Search, contentDescription = null) },
                                label = { Text(stringResource(R.string.tab_discover)) }
                            )
                            NavigationBarItem(
                                selected = tab == 2,
                                onClick = { tab = 2 },
                                icon = { Icon(Icons.Default.Public, contentDescription = null) },
                                label = { Text(stringResource(R.string.tab_browser)) }
                            )
                            NavigationBarItem(
                                selected = tab == 3,
                                onClick = { tab = 3 },
                                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                label = { Text(stringResource(R.string.tab_settings)) }
                            )
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.padding(padding)) {
                        when (tab) {
                            0 -> DownloadsScreen(
                                transfers = transfers,
                                selectedFilter = selectedFilter,
                                inputError = inputError,
                                onSelectFilter = viewModel::selectFilter,
                                onAddLink = viewModel::addLink,
                                onPause = viewModel::pause,
                                onResume = viewModel::resume,
                                onRemove = viewModel::remove
                            )
                            1 -> DiscoverScreen(
                                onQueueLink = { url ->
                                    viewModel.addLink(url)
                                    tab = 0
                                }
                            )
                            2 -> BrowserScreen(
                                adBlockEnabled = settings.browserAdBlock,
                                privateMode = settings.browserPrivateMode,
                                onSaveFoundUrl = { url ->
                                    viewModel.addLink(url)
                                    tab = 0
                                }
                            )
                            else -> SettingsScreen(
                                settings = settings,
                                stats = stats,
                                updateStatus = updateStatus,
                                onWifiOnly = viewModel::setWifiOnly,
                                onChargingOnly = viewModel::setChargingOnly,
                                onBootResume = viewModel::setBootResume,
                                onSortByType = viewModel::setSortByType,
                                onBoostMode = viewModel::setBoostMode,
                                onBrowserAdBlock = viewModel::setBrowserAdBlock,
                                onBrowserPrivate = viewModel::setBrowserPrivate,
                                onDarkTheme = viewModel::setDarkTheme,
                                onExportBackup = viewModel::exportBackup,
                                onCheckUpdates = viewModel::checkForUpdates
                            )
                        }
                    }
                }
            }
        }
    }
}
