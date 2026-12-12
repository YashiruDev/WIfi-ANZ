# WiFi Survey (WiFi-ANZ)

An Android application for Wi-Fi site surveys. It scans nearby access points, tags readings with GPS location, stores them in a local Room database, and includes a troubleshooter for connection diagnostics (signal strength, latency/loss, TCP reachability, speed test).

> **Project type:** personal development project. Not validated against production wireless deployments.

## Features

- Nearby access-point scanning (SSID, BSSID, RSSI) via `WifiManager`.
- GPS-tagged scan records organised into survey projects (Room + DAO + repository pattern).
- Wi-Fi troubleshooter: current link info, ping-style latency/loss, speed test.
- Jetpack Compose UI with Material 3, MVVM (`SurveyViewModel`).

## Architecture

| Package | Responsibility |
|---------|----------------|
| `com.example.scanner` | Wi-Fi scanning, troubleshooting, speed test |
| `com.example.location` | Location tracking |
| `com.example.data` | Room entities, DAO, database, repository |
| `com.example.ui` | Compose screens, view model, theme |

## Getting started

Requirements: Android Studio (recent stable), JDK 17, an Android 7.0+ (API 24) device or emulator. Wi-Fi scanning needs a physical device and location permission.

1. Open the project in Android Studio and let Gradle sync.
2. Copy `.env.example` to `.env` if you use any optional keys.
3. Run the `app` configuration. Unit tests: `./gradlew test` (from Android Studio's Gradle wrapper).

## Privacy and security

Scan data is stored only on the device. No credentials are committed; see [SECURITY.md](SECURITY.md).

## Roadmap

- Heat-map visualisation of survey readings.
- CSV/PDF export of survey reports.
- CI workflow once a Gradle wrapper is added to the repository.

## License

MIT - see [LICENSE](LICENSE).
