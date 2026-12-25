# PpsStream TV

A lightweight **Android Mobile & Android TV** app built with **Kotlin**, **Jetpack Compose**, and **Media3 ExoPlayer** for streaming public free-to-air live TV playlists (`.m3u` / `.m3u8`) across **Telugu, Hindi, English, and Cartoon** categories, paired with a customizable **Streaming Apps** hub.

Designed with **no `gradle-wrapper.jar` committed**—GitHub Actions bootstraps the Gradle wrapper and builds the debug APK automatically.

---

## Features

- **Collapsible Left Navigation Rail (TV & Mouse Friendly)**
  - Collapsed icon rail (`72 dp`) expands on mouse hover or D-pad focus to show **Home, Search, Live TV, Apps, and Settings**.
- **Home Screen Layout**
  - **Section 1:** Primary **Live TV** card + companion **TV Settings** card for source setup.
  - **Section 2:** **Recently Watched Streaming** (automatically capped at the top 5 most recently opened apps).
  - **Section 3:** **All Streaming Apps** grid with an **Add App** dialog (supports Android package names for direct launch and fallback web URLs).
- **Live TV Player (Short Window & Full Screen)**
  - Powered by **Media3 / ExoPlayer** with HLS (`.m3u8`) support.
  - **Short View Mode:** 16:9 embedded player, category tabs (`All`, `Telugu`, `Hindi`, `English`, `Cartoon`), scrollable channel list, and a quick **TV Settings** button.
  - **Full Screen Mode:** Landscape immersive mode with system bars and navigation rail hidden. Press **OK / Enter / D-pad Center** (or tap on mobile) to reveal the floating **Short View** and channel controls (auto-hides after 4 seconds).
  - **Fast Channel Switching:** Use **Up / Down** arrows or type channel numbers (**0–9**) to jump directly to a channel.
- **TV Settings & Source Setup**
  - Configure playlists via **M3U/M3U8 URL**, pasted **QR payload (URL or JSON)**, or a **local `.m3u` file** from device storage.
  - Local caching via app storage (`filesDir`) and persistence via **Preferences DataStore + `kotlinx.serialization`**.
- **Mobile + Android TV Ready**
  - Declares both `LAUNCHER` and `LEANBACK_LAUNCHER` intent filters with `touchscreen` and `leanback` marked `required="false"`.

---

## Project Structure

```text
PpsStreamTV/
├── .gitignore
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── .github/workflows/build-apk.yml
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/values/strings.xml
        └── java/com/ppsstream/tv/
            ├── MainActivity.kt
            ├── model/Models.kt
            ├── parser/M3uParser.kt
            ├── data/DataStores.kt
            └── ui/
                ├── components/
                │   ├── TvAppShell.kt
                │   ├── AddStreamingAppDialog.kt
                │   └── TvSettingsDialog.kt
                └── screens/Screens.kt
