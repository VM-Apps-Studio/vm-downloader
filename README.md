# VM Downloader (`vm-downloader`)

A fast, lightweight, modular Android downloader app built with **Kotlin**, **Jetpack Compose**, and **Material 3** (`com.vmapps.downloader`).

## Version
- Current version: `v1.4.0` (`versionCode = 8`)

## Key Features
- **Downloads:** Smart link detection (video, audio, image, cloud links, files, and magnet links), resumable `OkHttp` transfers, expired link replacement, and free-space admission checks.
- **Quick Share:** Share any supported link directly to VM Downloader to queue it in the background.
- **Background Service:** `ForegroundService` with Pause/Resume/Stop controls, boot recovery, and network/power governance (`Wi-Fi only`, `Charging only`).
- **Built-in Browser:** Lightweight `WebView` with Private Mode, ad-blocking toggle, and a 1-tap Found Tray for detected media/file links.
- **Discover & Power Engine:** Search/RSS feed queue, `BoostModeController`, and optional `native-rust` (`vm-core`) JNI bridge with Kotlin fallback.
- **Hybrid In-App Auto-Update:** Checks `VM-Apps-Studio/vm-app-releases/versions.json` on launch and via Settings (`Check for Updates`), sanitizes release notes, caches validated APKs in `cacheDir/updates/`, and resumes install automatically after returning from `Install unknown apps` settings.

## CI/CD Workflows
- `.github/workflows/build-apk.yml` — Unit tests + Debug/Release APK builds.
- `.github/workflows/publish-release.yml` — Node 24 Actions (`checkout@v6`, `setup-java@v5`, `setup-gradle@v6`) publishing release APKs and updating `versions.json` in `VM-Apps-Studio/vm-app-releases` using `RELEASES_TOKEN`.

## Release Steps (Termux)
```bash
ship-app vm-downloader latest:vm-downloader -m "feat: add hybrid in-app auto-updater (v1.4.0)"
```
