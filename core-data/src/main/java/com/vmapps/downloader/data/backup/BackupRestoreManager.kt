package com.vmapps.downloader.data.backup

import com.vmapps.downloader.data.model.TransferItem
import com.vmapps.downloader.data.prefs.AppSettings
import org.json.JSONArray
import org.json.JSONObject

/**
 * Clean JSON backup & restore.
 * Never exports API keys, cookies, or auth tokens.
 */
object BackupRestoreManager {

    private const val BACKUP_VERSION = 1

    fun exportToJson(settings: AppSettings, transfers: List<TransferItem>): String {
        val root = JSONObject()
        root.put("version", BACKUP_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val s = JSONObject().apply {
            put("wifiOnly", settings.wifiOnly)
            put("chargingOnly", settings.chargingOnly)
            put("autoResumeOnBoot", settings.autoResumeOnBoot)
            put("sortByType", settings.sortByType)
            put("browserAdBlock", settings.browserAdBlock)
            put("browserPrivateMode", settings.browserPrivateMode)
            put("darkTheme", settings.darkTheme)
            put("language", settings.language)
        }
        root.put("settings", s)

        val arr = JSONArray()
        transfers.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("url", item.url)
                    put("fileName", item.fileName)
                    put("type", item.type.name)
                    put("state", item.state.name)
                    put("downloadedBytes", item.downloadedBytes)
                    put("totalBytes", item.totalBytes)
                }
            )
        }
        root.put("transfers", arr)
        return root.toString(2)
    }

    fun parseSettings(json: String): AppSettings? = runCatching {
        val s = JSONObject(json).getJSONObject("settings")
        AppSettings(
            wifiOnly = s.optBoolean("wifiOnly", false),
            chargingOnly = s.optBoolean("chargingOnly", false),
            autoResumeOnBoot = s.optBoolean("autoResumeOnBoot", true),
            sortByType = s.optBoolean("sortByType", true),
            browserAdBlock = s.optBoolean("browserAdBlock", true),
            browserPrivateMode = s.optBoolean("browserPrivateMode", false),
            darkTheme = s.optBoolean("darkTheme", true),
            language = s.optString("language", "hi")
        )
    }.getOrNull()
}
