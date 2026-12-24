<div align="center">

<img src="assets/logo.svg" width="92" height="92" alt="Mediarr Logo" />

# Mediarr

**One native Android app for your entire self-hosted media & `*arr` stack over Tailscale.**

[![Android CI & APK Build](https://github.com/estevanbs/mediarr/actions/workflows/android-ci.yml/badge.svg)](https://github.com/estevanbs/mediarr/actions/workflows/android-ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/estevanbs/mediarr?label=release&color=7B61FF)](https://github.com/estevanbs/mediarr/releases/latest)
[![License: MIT](https://img.shields.io/badge/license-MIT-10B981.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-00B4D8.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1%20%7C%20Compose%20M3-A855F7.svg)](https://kotlinlang.org)

[Download Latest APK](https://github.com/estevanbs/mediarr/releases/latest) · [Supported Services](#supported-services) · [Tailscale Setup](#tailscale-setup) · [Architecture](#architecture) · [Build & Test](#building--testing) · [Contributing](CONTRIBUTING.md)

</div>

---

## Why Mediarr?

Managing a self-hosted media server from a phone usually means juggling 5–8 different apps, browser tabs, and ports. **Mediarr** brings **Jellyfin**, **Jellyseerr**, **Sonarr**, **Radarr**, **Bazarr**, **Prowlarr**, **Lingarr**, and your **Download Client** into a single dark-mode Material 3 app designed from day one for **Tailscale** tailnets — with built-in video playback, offline downloads, remote casting, disk-backed caching, and an embedded Web UI fallback for every service.

---

## Highlights

- **Fully Modular Stack** — Every service is optional. Disable any app you don't run in Settings and Mediarr automatically hides its Dashboard card, health checks, and bottom navigation tab.
- **Unified Cross-Stack Search** — Search right from the Home screen to jump straight into movies/shows already in your Jellyfin library or open **Jellyseerr** details to request missing titles.
- **Tailscale-First Connectivity** — Enter your Tailscale IP (`100.x.y.z`) or MagicDNS hostname once to auto-wire every service on its default port, with live VPN tunnel detection, per-service latency badges, and optional custom reverse-proxy / self-signed HTTPS support.
- **Built-In Media3 ExoPlayer** — Direct Play with automatic HLS transcoding fallback, software decoder fallback, immersive fullscreen landscape rotation, Picture-in-Picture (PiP), vertical brightness/volume swipe gestures, playback speed selector, aspect ratio toggle (`Fit` / `Zoom` / `Fill`), screen lock, manual bitrate cap (`Original` / `12` / `8` / `4` / `2 Mbps`), Stats for Nerds overlay, external player handoff (VLC/MPV), remembered audio & subtitle preferences, customizable subtitle size & style (`Box` / `Outline`), **Skip Intro & Skip Outro**, **Auto-Play Next Episode** countdown, and in-player **Bazarr** (search, audio-sync, and manual candidate picker with match scores) / **Lingarr** subtitle actions.
- **Offline Downloads (Foreground Service)** — Download movies, episodes, or **entire TV seasons** (with poster art and multi-track WebVTT subtitles) via an Android foreground service with live system progress notifications, file size indicators, storage bar & Clear All, Wi-Fi-only guard, automatic offline watch progress sync back to Jellyfin, and optional auto-delete after watching.
- **Richer Media Details, Cast & Discovery** — Jellyfin **Next Up**, **Favorites (`♥`)**, and **Collections** tabs; detail screens with taglines, stream badges (`4K` / `HEVC` / `5.1` / `CC`), clickable actor filmographies, and Watched/Favorite toggles; Jellyseerr detail screens with ratings, clickable TMDB cast, YouTube trailers, and real Radarr/Sonarr servers/profiles/root folders/seasons; plus a Home **Airing This Week** calendar strip.
- **Everyday Convenience** — In-app GitHub release update checker, multi-server profile switcher, optional biometric/PIN App Lock, background WorkManager stack notifications, and an Android Home Screen status widget.
- **Jellyfin Remote Control & Cast** — Control other Jellyfin devices (TV, web browser, Android TV) via `/Sessions`: play/pause, seek bar, volume, audio & subtitle track switching, D-Pad navigation, and one-tap **Cast** from any title or episode.
- **Deep `*arr` Controls** — Monitored toggle, interactive release search & manual grab, queue deletion with blocklist option, Bazarr provider throttling & usage analytics (7d/30d/90d/1y) with one-tap reset, Prowlarr cross-indexer search, and opt-in **Lingarr** AI subtitle translation.
- **Instant Load, Pull-to-Refresh & Disk Cache** — Disk-persisted UI cache hydrates Dashboard, Jellyfin libraries, Jellyseerr feeds, and `*arr` lists immediately on cold start with shimmer placeholders, directional tab transitions, and native pull-to-refresh across every screen.
- **Multilingual UI (`en` & `pt-BR`)** — Full English and Brazilian Portuguese localization with an instant in-app language switcher (no app restart required).
- **Backup & Restore** — Export or import your full server configuration as JSON in one tap.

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

1. Download the latest signed **`mediarr.apk`** from [GitHub Releases](https://github.com/estevanbs/mediarr/releases/latest) (or grab the latest CI artifact from [Actions](https://github.com/estevanbs/mediarr/actions)).
2. Install the APK on any Android 8.0+ (`API 26+`) device.
3. Releases are signed with a persistent release keystore in GitHub Actions Secrets so future updates install cleanly in place without uninstalling or losing your settings.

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
- **Language & UI**: Kotlin 2.1, Jetpack Compose, Material 3, Navigation Compose
- **Networking & Serialization**: OkHttp 4, Kotlinx Serialization, Coil 2
- **Video Playback**: AndroidX Media3 ExoPlayer (Direct Play, HLS, OkHttp DataSource)
- **Persistence**: Jetpack DataStore Preferences + lightweight JSON disk cache
- **Quality & CI**: Detekt, Android Lint, JUnit 4 + OkHttp `MockWebServer`, PITest mutation testing (`./gradlew pitestDebug`), GitHub Actions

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
