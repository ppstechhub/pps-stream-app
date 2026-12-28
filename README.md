# PpsStream TV

**PpsStream TV** (`com.ppsstream.tv`) is an Android Mobile and Android TV IPTV & streaming launcher built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **AndroidX Media3 ExoPlayer**.

## Features (v3.17)
- **Default IPTV-Org Master Source:** Configured in `app/src/main/assets/default_sources.properties` (`https://iptv-org.github.io/iptv/index.m3u`). Syncs automatically on first install and can be deleted anytime in **Settings**.
- **Direct Single-Channel `.m3u8` Link Support:** Adding a single-stream URL (such as `http://.../index.m3u8`) under **Settings → Manage Sources → Add Source** automatically synthesizes a playable channel assigned to your chosen watchlist/category.
- **Local `.m3u` / `.m3u8` File Import:** Import playlists straight from device **Downloads** / local storage via **Pick Local .m3u File Instead** (supports `audio/x-mpegurl`, `application/vnd.apple.mpegurl`, `text/plain`, and `*/*`).
- **Custom Watchlists:** Create custom watchlists, see live channel counts, reorder channels Up/Down, copy/assign channels between watchlists, and remove channels directly.
- **TV-First Remote Navigation:** High-contrast dark theme (`PpsStreamDarkColorScheme`) with bright cyan/yellow focus rings across Home, Search, Live TV, Apps, Settings, and About.
- **About & User Guide Menu:** Built-in **About** tab with **About App** and **How to Use** pages.
- **Automatic APK Builds:** GitHub Actions workflow (`.github/workflows/build-apk.yml`) builds debug APKs with cached `debug.keystore` for in-place updates.

## Build with GitHub Actions
1. Push this repository to GitHub.
2. Open **Actions → Build Debug APK**.
3. Download the generated APK artifact and install it on your Android phone or Android TV.
