package com.vmapps.downloader.engine

/**
 * Boost Mode coordinates Wi-Fi + mobile data usage with a strict cellular safety cap.
 * Disabled by default so users never spend mobile data unexpectedly.
 */
data class BoostModeState(
    val enabled: Boolean = false,
    val mobileDataLimitMb: Long = 500L,
    val mobileDataUsedMb: Long = 0L
) {
    val canUseMobileData: Boolean
        get() = enabled && mobileDataUsedMb < mobileDataLimitMb

    val remainingMobileMb: Long
        get() = (mobileDataLimitMb - mobileDataUsedMb).coerceAtLeast(0L)
}
