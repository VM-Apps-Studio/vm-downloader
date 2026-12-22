package com.vmapps.downloader

import android.app.Application
import com.vmapps.downloader.data.db.AppDatabase
import com.vmapps.downloader.data.prefs.SettingsRepository
import com.vmapps.downloader.engine.DownloadEngine
import com.vmapps.downloader.engine.HttpDownloadEngine

class VmDownloaderApp : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var downloadEngine: DownloadEngine
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        downloadEngine = HttpDownloadEngine(this, database)
    }
}
