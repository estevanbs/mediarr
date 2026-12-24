# Mediarr

[![Android CI & APK Build](https://github.com/estevanbs/mediarr/actions/workflows/android-ci.yml/badge.svg)](https://github.com/estevanbs/mediarr/actions/workflows/android-ci.yml)

A unified native Android app (Kotlin + Jetpack Compose + Media3 ExoPlayer) for accessing and managing your self-hosted media & *arr stack over **Tailscale**.

## Download APK

- Grab the latest signed release APK (`mediarr.apk`) from [GitHub Releases](https://github.com/estevanbs/mediarr/releases), or download the latest CI build artifact (`mediarr-apk`) from the [Actions](https://github.com/estevanbs/mediarr/actions) tab.
- Releases are signed with a persistent keystore stored in GitHub Actions Secrets so future versions upgrade smoothly in place without uninstalling.

## Supported Services

| Service | Default Port | Native Features |
| --- | --- | --- |
| **Jellyfin** | `8096` | Sign-in, library browsing, search, Continue Watching, Seasons/Episodes, built-in **Media3 ExoPlayer** (Direct Play / HLS transcode, VTT subtitles, resume sync), plus **Remote Control & Cast to other Jellyfin devices** (playback, seek, volume, audio/subs, TV D-Pad) |
| **Jellyseerr** | `5055` | Discover (Trending / Movies / TV), Search, one-tap 4K/standard media requests, Approve / Decline / Remove requests |
| **Sonarr** | `8989` | Series library, episode progress, download queue, 14-day calendar, series lookup & add, series search & RSS sync |
| **Radarr** | `7878` | Movie library (All / Missing), download queue, movie lookup & add, movie search & RSS sync |
| **Bazarr** | `6767` | Wanted movie & episode subtitles, per-language subtitle search, wanted search tasks, **provider status/throttling & usage stats (7d/30d/90d/1y) + one-tap provider reset**, recent history |
| **Prowlarr** | `9696` | Indexer overview & health warnings, Test All Indexers, cross-indexer search & one-tap grab |
| **Downloads** | `8080` / `9091` | Supports **qBittorrent** (v4 & v5), **Transmission** (RPC), and **SABnzbd** — live speeds, pause/resume/delete, add magnet/URL |

Every service also includes a one-tap **Web UI** fallback inside the app for advanced configuration.

## Tailscale Setup

1. Ensure the **Tailscale** Android app is connected to your tailnet.
2. Open Mediarr → **Settings** (or use the Dashboard Quick Setup card).
3. Enter your server PC's **Tailscale IP** (`100.x.y.z`) or **MagicDNS hostname** (e.g. `my-pc` or `my-pc.tailxxxx.ts.net`).
4. Add your API keys / credentials for each service you use (custom ports and full reverse-proxy URL overrides are supported per service).
5. Tap **Test All** to verify connectivity and latency across your stack.

> Cleartext HTTP is enabled via `network_security_config.xml` because Tailscale already encrypts peer-to-peer traffic over WireGuard. If you front your services with self-signed HTTPS, toggle **Trust self-signed certificates** in Settings.

## Building

### With Android Studio / Local Gradle
```bash
./gradlew testDebugUnitTest assembleDebug
```
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Contributing & Security

- Read [CONTRIBUTING.md](CONTRIBUTING.md) for local/Docker setup, project structure, and PR guidelines.
- Please follow our [Code of Conduct](CODE_OF_CONDUCT.md).
- To report a security issue privately, see [SECURITY.md](SECURITY.md).

## License

Licensed under the [MIT License](LICENSE).
