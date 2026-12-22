package com.vmapps.downloader.engine

import android.os.StatFs
import com.vmapps.downloader.data.model.SpaceCheckResult
import java.io.File

object StorageAdmission {
    private const val MIN_RESERVE_BYTES = 500L * 1024L * 1024L // 500 MiB safety floor
    private const val TIGHT_BUFFER_BYTES = 1024L * 1024L * 1024L // 1 GiB tight warning

    fun evaluate(directory: File, requiredBytes: Long): SpaceCheckResult {
        if (requiredBytes <= 0L) return SpaceCheckResult.FITS
        return runCatching {
            val stat = StatFs(directory.absolutePath)
            val available = stat.availableBytes
            val remainingAfter = available - requiredBytes - MIN_RESERVE_BYTES
            when {
                remainingAfter < 0L -> SpaceCheckResult.DOESNT_FIT
                remainingAfter < TIGHT_BUFFER_BYTES -> SpaceCheckResult.TIGHT
                else -> SpaceCheckResult.FITS
            }
        }.getOrDefault(SpaceCheckResult.FITS)
    }
}
