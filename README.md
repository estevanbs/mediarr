<div align="center">

<img src="assets/logo.svg" width="92" height="92" alt="Mediarr Logo" />

# Mediarr

**One native Android app for your entire self-hosted media & `*arr` stack over Tailscale.**

[![Android CI & APK Build](https://github.com/estevanbs/mediarr/actions/workflows/android-ci.yml/badge.svg)](https://github.com/estevanbs/mediarr/actions/workflows/android-ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/estevanbs/mediarr?label=release&color=7B61FF)](https://github.com/estevanbs/mediarr/releases/latest)
[![Get it on Obtainium](https://img.shields.io/badge/Obtainium-Auto--Updates-7B61FF?logo=android&logoColor=white)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/estevanbs/mediarr)
[![License: MIT](https://img.shields.io/badge/license-MIT-10B981.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-00B4D8.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5%20%7C%20Compose%20M3-A855F7.svg)](https://kotlinlang.org)

[Download Latest APK](https://github.com/estevanbs/mediarr/releases/latest/download/mediarr.apk) · [Screenshots](#screenshots) · [Supported Services](#supported-services) · [Tailscale Setup](#tailscale-setup) · [Build & Test](#building--testing) · [Contributing](CONTRIBUTING.md)

</div>

---

## Screenshots

<p align="center">
  <img src="assets/screenshots/home.png" width="18%" alt="Mediarr Unified Home Hub" />
  <img src="assets/screenshots/player.png" width="18%" alt="Built-in Media3 ExoPlayer" />
  <img src="assets/screenshots/remote.png" width="18%" alt="Jellyfin Remote Controller" />
  <img src="assets/screenshots/arr_bazarr.png" width="18%" alt="Bazarr Providers & *arr Hub" />
  <img src="assets/screenshots/downloads.png" width="18%" alt="qBittorrent Downloads" />
</p>

---

## Why Mediarr?

Managing a self-hosted media server from a phone usually means juggling 5–8 different apps, browser tabs, and ports. **Mediarr** brings **Jellyfin**, **Jellyseerr**, **Sonarr**, **Radarr**, **Bazarr**, **Prowlarr**, **Lingarr**, and your **Download Client** into a single dark-mode Material 3 app designed from day one for **Tailscale** tailnets — with built-in video playback, offline downloads, remote casting, disk-backed caching, and an embedded Web UI fallback for every service.

---

## Highlights

- **Modular & Tailscale-First** — Every service is optional; enter your Tailscale IP or MagicDNS once to auto-wire your stack, with multi-server profiles and self-signed HTTPS support.
- **Unified Search & Discovery** — Search Jellyfin and Jellyseerr together from Home, browse *Continue Watching*, *Next Up*, *Favorites*, *Collections*, clickable cast, and *Airing This Week*.
- **Full-Featured Media3 Player** — Direct Play + HLS fallback, bitrate cap, aspect ratio, screen lock, PiP, Skip Intro/Outro, auto-play next episode, customizable subtitles, and in-player Bazarr/Lingarr actions.
- **Background Offline Downloads** — Download movies, episodes, or entire TV seasons with multi-track subtitles via an Android foreground service, Wi-Fi-only guard, and auto-synced watch progress.
- **Jellyfin Remote & Cast** — Control other Jellyfin devices (seek, volume, tracks, D-Pad) and cast any title in one tap.
- **Deep `*arr` & Download Controls** — Interactive release search & grab, Bazarr provider analytics & manual subtitle picker, Lingarr AI translation, and qBittorrent / Transmission / SABnzbd monitoring.
- **Native Polish** — Disk-cached instant startup, pull-to-refresh, Home screen widget, background notifications, biometric/PIN App Lock, in-app update checker, privacy-first crash reports, and `en` / `pt-BR` localization.

---

## Supported Services

| Service | Default Port | Opt-In | Native Capabilities |
| --- | :---: | :---: | --- |
| **Jellyfin** | `8096` | Enabled | Sign-in / API key auth, library tabs, search, Continue Watching, Seasons & Episodes, **offline downloads**, **Media3 ExoPlayer**, and **Remote Control & Cast** |
| **Jellyseerr** | `5055` | Enabled | Discover (Trending / Movies / TV), Search, standard & 4K requests, Approve / Decline / Remove requests |
| **Sonarr** | `8989` | Enabled | Series library with local MediaCover posters, detail dialog (Monitored switch, Auto Search, **Interactive Releases & Grab**), Queue (Remove + Blocklist), 14-day Calendar, Lookup & Add, RSS Sync |
| **Radarr** | `7878` | Enabled | Movie library (All / Missing) with local MediaCover posters, detail dialog (Monitored switch, Auto Search, **Interactive Releases & Grab**), Queue (Remove + Blocklist), Lookup & Add, RSS Sync |
| **Bazarr** | `6767` | Enabled | Missing movie & episode subtitles, per-language search, wanted search tasks, **Provider Status / Throttling & Usage Stats (7d/30d/90d/1y) + Reset**, recent history |
| **Prowlarr** | `9696` | Enabled | Indexer list & health alerts, Test All Indexers, cross-indexer search & one-tap grab |
| **Lingarr** | `9876` | **Opt-In** | AI subtitle translation stats, live translation queue (Cancel / Retry / Remove), movie & show search with one-tap **Translate** (`pt-BR` / `pt` / `en` / `es`), library sync |
| **Download Clients** | `8080` / `9091` | Enabled | **qBittorrent** (v4 & v5), **Transmission** (RPC), and **SABnzbd** — live speeds, filter chips, Pause/Resume/Delete (with delete-files toggle), add magnet or URL |

> Every service also has a one-tap **Web UI** (`🌐`) button that opens the service inside an embedded WebView with cookie & self-signed cert support.

---

## Download & Install

### Direct APK
1. Download the latest signed **[`mediarr.apk`](https://github.com/estevanbs/mediarr/releases/latest/download/mediarr.apk)** from [GitHub Releases](https://github.com/estevanbs/mediarr/releases/latest).
2. Install on any Android 8.0+ (`API 26+`) device.
3. All releases are signed with a persistent keystore in GitHub Actions so future updates install cleanly in place without losing your configuration.

### Auto-Updates with Obtainium (Recommended)
1. Install [Obtainium](https://github.com/ImranR98/Obtainium).
2. Tap **[Add Mediarr to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/estevanbs/mediarr)** (or paste `https://github.com/estevanbs/mediarr`) to track new GitHub Releases automatically.

### Privacy
- **100% local & zero telemetry** — Mediarr talks directly to your own servers over your Tailscale/LAN connection (plus optional GitHub API checks for app updates).
- **Sanitized crash reports** — Local crash logs automatically strip Tailscale IPs, URLs, API keys, and tokens before you ever copy or share them.

---

## Tailscale Setup

1. Connect your Android phone to your tailnet in the **Tailscale** app.
2. Open **Mediarr** → tap **Settings** (or use the **Quick Tailscale Setup** card on the Home screen).
3. Enter your server's **Tailscale IP** (`100.x.y.z`) or **MagicDNS hostname** (e.g. `homeserver` or `homeserver.tailxxxx.ts.net`).
4. Expand each service you use to add its API key or credentials:
   - **Jellyfin**: Sign in with username/password (recommended) or API key.
   - **Sonarr / Radarr / Prowlarr**: *Settings → General → API Key*.
   - **Bazarr**: *Settings → General → Security → API Key*.
   - **Jellyseerr**: *Settings → General → API Key* (or local email/password).
   - **Lingarr** *(optional)*: Enable the **Lingarr** switch in Mediarr Settings, enable *API Key* in Lingarr (`:9876`), and paste the key.
   - **Downloads**: Choose qBittorrent, Transmission, or SABnzbd and enter credentials / API key.
5. Tap **Test All** to verify connectivity and latency across your stack.

> **Security Note:** Cleartext HTTP is allowed via `network_security_config.xml` because Tailscale already encrypts all peer-to-peer traffic end-to-end over WireGuard. If you use HTTPS behind a reverse proxy with a self-signed certificate, toggle **Use HTTPS by default** and **Trust self-signed certificates** in Settings.

---

## Architecture

```mermaid
flowchart LR
    UI["Jetpack Compose UI (Material 3)"] --> Cache["UiStateCache (Memory + JSON Disk)"]
    UI --> Offline["OfflineDownloadManager (.mkv + .jpg + .vtt)"]
    UI --> Player["Media3 ExoPlayer (Direct / HLS / Offline)"]
    UI --> Clients["Typed OkHttp API Clients"]
    Prefs["DataStore ServerConfig"] --> Clients
    Clients --> TS["Tailscale WireGuard Tunnel"]
    TS --> Stack["Jellyfin · Jellyseerr · Sonarr · Radarr · Bazarr · Prowlarr · Lingarr · Downloads"]
```

### Project Layout
```text
app/src/main/java/com/mediarr/app/
├── core/
│   ├── model/        # ServerConfig, ServiceType, ServiceHealth, MediaModels
│   └── network/      # HttpClientFactory (TLS / cookie jar), TailscaleMonitor
├── data/
│   ├── api/          # Jellyfin, Jellyseerr, Sonarr, Radarr, Bazarr, Prowlarr, Lingarr, DownloadClient
│   ├── offline/      # OfflineDownloadManager (cancellable streaming + local index)
│   └── preferences/  # ServerConfigRepository (DataStore + JSON backup/restore)
└── ui/
    ├── dashboard/    # Home screen, Tailscale banner, Continue Watching, Stack Grid
    ├── jellyfin/     # Watch library, Offline tab, Detail screen, ExoPlayer, Remote Control
    ├── jellyseerr/   # Discover feeds & Request management
    ├── arr/          # Sonarr, Radarr, Bazarr, Prowlarr, Lingarr panels & Detail dialogs
    ├── downloads/    # qBittorrent / Transmission / SABnzbd monitor & controls
    ├── settings/     # Tailscale host, language picker, service accordions, JSON backup
    ├── webview/      # Embedded Web UI fallback
    └── components/   # Shimmer images, skeletons, badges, directional tab transitions
```

### Tech Stack
- **Language & UI**: Kotlin 2.5, Jetpack Compose (BOM 2026.12), Material 3, Navigation Compose
- **Networking & Serialization**: OkHttp 5, Kotlinx Serialization, Coil 2
- **Video Playback**: AndroidX Media3 ExoPlayer 1.6 (Direct Play, HLS, OkHttp DataSource)
- **Persistence**: Jetpack DataStore Preferences + lightweight JSON disk cache
- **Quality & CI**: Gradle 9, AGP 9, Detekt, Android Lint, JUnit 4 + OkHttp `MockWebServer`, PITest mutation testing (`./gradlew pitestDebug`), GitHub Actions

---

## Building & Testing

### Local Gradle / Android Studio
```bash
# Run static analysis, unit tests, Android Lint, and build debug APK
./gradlew detekt testDebugUnitTest lintDebug assembleDebug
```

### Zero-Setup Docker Build (No Local Android SDK Required)
```bash
docker run --rm \
  -v "$PWD":/workspace \
  -v gradle-cache:/root/.gradle \
  -w /workspace \
  ghcr.io/cirruslabs/android-sdk:35 \
  ./gradlew detekt testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

---

## Localization

| Language | Code | Status |
| --- | :---: | --- |
| English | `en` | Complete |
| Português (Brasil) | `pt-BR` | Complete |

Want to add another language? Copy [`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml) into `values-<locale>/strings.xml` and open a PR!

---

## Contributing & Security

- Read [CONTRIBUTING.md](CONTRIBUTING.md) for development setup, code style (Detekt), and PR guidelines.
- Follow our [Code of Conduct](CODE_OF_CONDUCT.md).
- To report a security vulnerability privately, see [SECURITY.md](SECURITY.md).

## License

Licensed under the [MIT License](LICENSE).
