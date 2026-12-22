package com.vmapps.downloader.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import com.vmapps.downloader.data.model.BlockReason
import com.vmapps.downloader.data.prefs.AppSettings

object NetworkPowerGovernance {

    fun evaluate(context: Context, settings: AppSettings): BlockReason {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return BlockReason.OFFLINE
        val caps = cm.getNetworkCapabilities(network) ?: return BlockReason.OFFLINE

        if (settings.wifiOnly && !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return BlockReason.WIFI_ONLY
        }

        if (settings.chargingOnly && !isCharging(context)) {
            return BlockReason.CHARGING_ONLY
        }

        return BlockReason.NONE
    }

    private fun isCharging(context: Context): Boolean {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    }
}
