package com.vmapps.downloader.engine

/**
 * Safe JNI bridge into native-rust (libvm_core.so).
 * Gracefully falls back to Kotlin implementations when the native library is not bundled.
 */
object RustCoreBridge {

    val isNativeLoaded: Boolean = runCatching {
        System.loadLibrary("vm_core")
        true
    }.getOrDefault(false)

    private external fun nativeEngineVersion(): String
    private external fun nativeParseMagnetName(magnet: String): String
    private external fun nativeIsAdBlocked(url: String): Boolean

    fun engineStatus(): String = if (isNativeLoaded) {
        runCatching { nativeEngineVersion() }.getOrDefault("Rust Core active")
    } else {
        "Kotlin Engine active (Rust plugin optional)"
    }

    fun parseMagnetDisplayName(magnetUrl: String): String {
        if (isNativeLoaded) {
            runCatching { return nativeParseMagnetName(magnetUrl) }
        }
        return magnetUrl
            .substringAfter("dn=", "magnet-transfer")
            .substringBefore('&')
            .replace('+', ' ')
            .ifBlank { "magnet-transfer" }
    }

    fun isAdBlocked(url: String): Boolean {
        if (isNativeLoaded) {
            runCatching { return nativeIsAdBlocked(url) }
        }
        return SimpleAdBlocker.isBlocked(url)
    }
}
