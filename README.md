# VM Downloader (`vm-downloader`) — v1.3.0 (All 4 Phases Complete)

एक हल्का, तेज़, स्मार्ट और मॉडर्न Android डाउनलोडर ऐप (`com.vmapps.downloader`)।

## कुल 4 फ़ेज़ (सभी पूरे)

- **Phase 1 — Core MVP:** `Kotlin` + `Jetpack Compose` + `Material 3` (EN/HI, 4 टैब्स), `DownloadEngine`, `OkHttp` रिज्यूमेबल डाउनलोडर, `Room` + `DataStore`, `QuickShareActivity`, `ForegroundService` व रीस्टार्ट रिकवरी।
- **Phase 2 — Smart Experience:** `BrowserScreen` (`WebView`, प्राइवेट मोड, ऐड-ब्लॉकिंग, 1-टैप **Found Tray**), `SortByTypeManager`, `YtDlpVideoExtractor`, `SubtitleAndLyricsHelper`, बैकअप/रिस्टोर और स्टैट्स।
- **Phase 3 — Power Engine:** `native-rust/` (`vm-core` JNI क्रेट), `RustCoreBridge`, `DiscoverScreen` (सर्च/RSS/मैग्नेट), `RssFeedParser` और `BoostModeController`।
- **Phase 4 — Production Polish:** `AppUpdater` (GitHub Releases API, `arm64-v8a` प्राथमिकता), स्थायी कीस्टोर साइनिंग (`signingConfigs`), `useLegacyPackaging = true` (`yt-dlp`/QuickJS सपोर्ट हेतु), और GitHub Actions में Release + Debug APK बिल्ड।

## Termux शिप कमांड

```bash
ship-app vm-downloader latest:vm-downloader -m "feat: Phase 4 Production Polish (v1.3.0)"
```
