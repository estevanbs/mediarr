# Contributing to Mediarr

Thank you for your interest in contributing to **Mediarr**! Bug reports, new service integrations, UI improvements, localization, and tests are all welcome.

## Development Setup

### Option A: Android Studio (Recommended)
1. Install **Android Studio** with **JDK 17** and **Android SDK 35** (`compileSdk = 35`, `minSdk = 26`).
2. Clone your fork and open the project root in Android Studio.
3. Run tests and build:
   ```bash
   ./gradlew detekt testDebugUnitTest lintDebug assembleDebug
   ```

### Option B: Docker (No local JDK or Android SDK needed)
```bash
docker run --rm \
  -v "$(pwd):/workspace" \
  -v mediarr-gradle-cache:/root/.gradle \
  -w /workspace \
  ghcr.io/cirruslabs/android-sdk:35 \
  ./gradlew testDebugUnitTest lintDebug assembleDebug --no-daemon
```
The resulting debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Project Structure

```text
app/src/main/java/com/mediarr/app/
├── core/
│   ├── model/         # ServiceType, ServerConfig, ServiceHealth, MediaModels DTOs
│   └── network/       # HttpClientFactory (OkHttp + cookies + TLS), TailscaleMonitor
├── data/
│   ├── api/           # REST clients (Jellyfin, Jellyseerr, Sonarr, Radarr, Bazarr, Prowlarr, Downloaders)
│   └── preferences/   # DataStore persistence for ServerConfig
└── ui/
    ├── theme/         # Material 3 dark theme
    ├── components/    # Reusable Compose UI components
    ├── dashboard/     # Unified dashboard & health grid
    ├── jellyfin/      # Library browser, detail, Media3 player, Remote Control & Cast
    ├── jellyseerr/    # Discover & media requests
    ├── arr/           # Sonarr, Radarr, Bazarr, Prowlarr hub
    ├── downloads/     # qBittorrent, Transmission, SABnzbd manager
    ├── settings/      # Tailscale & per-service configuration + JSON backup/restore
    └── webview/       # In-app WebView fallback
```

## Contribution Workflow

1. **Fork** the repository and create a feature branch from `main`:
   ```bash
   git checkout -b feat/your-feature-name
   ```
2. **Make your changes**, keeping commits focused and clear.
3. **Add or update unit tests** in `app/src/test/java/com/mediarr/app/`:
   - For API clients or new service integrations, add deterministic `MockWebServer` tests covering request headers, query params, and JSON parsing.
4. **Verify locally** before opening a PR:
   ```bash
   ./gradlew detekt testDebugUnitTest lintDebug
   ```
5. **Open a Pull Request** targeting `main`:
   - Describe what changed and why.
   - Include screenshots or short screen recordings for UI changes (please avoid copyrighted titles or blur media posters in screenshots).
   - Never commit personal Tailscale IPs, server URLs, API keys, passwords, or keystores.

## Code Guidelines

- Follow standard Kotlin and Jetpack Compose conventions.
- Use `kotlinx.serialization` with `ApiJson.instance` (`ignoreUnknownKeys = true`) so minor upstream API changes in \*arr / Jellyfin versions don't crash the app.
- Keep all service URLs and credentials strictly configurable at runtime via `ServerConfig`.
- Ensure changes work cleanly with Android edge-to-edge insets (`WindowInsets`) and do not introduce lint errors or Kotlin deprecation warnings.

## Code of Conduct

All contributors are expected to follow our [Code of Conduct](CODE_OF_CONDUCT.md).
