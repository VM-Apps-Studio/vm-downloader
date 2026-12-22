# Keep Room entities and OkHttp rules
-dontwarn okhttp3.**

# Keep youtubedl-android & FFmpeg classes for release minify builds
-keep class com.yausername.** { *; }
-dontwarn com.yausername.**
-dontwarn org.apache.commons.**
