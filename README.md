# PiGradient App

<!-- PROJECT: PiGradient -->
<!-- TITLE: PiGradient App -->
<!-- KEYWORDS: Android, AirGradient, Raspberry Pi, Air Quality, Home Screen Widget, Local LAN -->
<!-- LANGUAGES: Kotlin, XML -->
<!-- TECHNOLOGY: Jetpack Compose, Material 3, Jetpack Glance, WorkManager, DataStore, OkHttp, Moshi -->
<!-- FONT: Plus Jakarta Sans, JetBrains Mono -->
<!-- COLOR: #111318, #181B22, #2563EB, #60A5FA, #10B981 -->

[About](#about) | [Key Features](#key-features) | [Usage](#usage) | [Security](#security) | [Related](#related)

## Status

<!-- STATUS -->
**Prototype**

## About
<!-- DESCRIPTION START -->
PiGradient App is a read-only Android companion application and home-screen widget suite for monitoring an AirGradient ONE sensor hosted by a local-LAN PiGradient Raspberry Pi gateway. It connects directly over local HTTP or Tailscale without Google Play Services, Firebase, or third-party cloud telemetry.
<!-- DESCRIPTION END -->

## Key Features

- **Read-only LAN & VPN telemetry**: Polls `GET /api/v1/system`, `/api/v1/live`, `/api/v1/widget`, `/api/v1/history`, and streams 1 Hz updates over SSE (`GET /api/v1/stream`) via OkHttp and Moshi, with a 40-second SSE idle watchdog and offline-state handoff so the app and widgets never show stale readings as current.
- **Adaptive 3-tab Material 3 UI**: Uses a bottom navigation bar on phones and a navigation rail at widths `>= 600dp` across `Live`, `Widgets`, and `Config` tabs.
- **Live tab**: Displays PM2.5 AQI, CO2 NDIR, climate (temperature, humidity, comfort label, dew point, heat index), and TVOC/NOx cards alongside an interactive scrubbable history chart (`5m`, `15m`, `1h`, `6h`, `24h`, `7d`, `30d`).
- **Widgets tab**: Provides a live size-preview studio (`1x1` Micro, `2x1` Compact, `4x1` Standard, `4x2` Detailed), wallpaper brightness test toggle, launcher pinning via `AppWidgetManager.requestPinAppWidget`, and direct links into `WidgetConfigActivity` for each placed widget and new-widget defaults.
- **Home-screen Glance widgets (`PiGradientWidget`)**: Adapts across `1x1` through `4x2` sizes (including 2-row telemetry and 1-hour CO2/AQI trends on `4x2`) with launcher corner-safe padding, bitmap-outlined light text, and per-widget customization via `WidgetConfigActivity` (presets, up to 6 ordered fields including **Worst** air-quality status across AQI/VOC/CO₂, `Solid`/`Frosted`/`Transparent` backgrounds, `Auto`/`Light Text`/`Light + Border`/`Dark Text` contrast modes).
- **Config tab**: Manages gateway URL setup, `°F`/`°C` units, battery-safe 15-minute WorkManager sync vs. opt-in 5-second Wi-Fi foreground streaming (`LiveWidgetStreamService`), and opt-in threshold notifications (`CO2 >= 1400 ppm` or `PM2.5 AQI >= 101` with a 30-minute cooldown).

## Usage

### Requirements

- Android 7.0+ device or emulator (`minSdk = 24`, `targetSdk = 36`)
- JDK 21 (or Android Studio JBR) and Android SDK (`platforms;android-36.1`, `build-tools;36.0.0`)
- A PiGradient gateway reachable on LAN or Tailscale

### Building

Run the Robolectric/JVM unit tests and build the debug APK (`app/build/outputs/apk/debug/app-debug.apk`):

```sh
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

On Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

### Installing

Install onto a connected Android device with USB debugging enabled:

```sh
./gradlew installDebug
```

Or install the built APK directly with `adb`:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Configuration

Preferences are stored locally in DataStore (`pigradient_settings`):

| Setting | Default | Description |
| --- | --- | --- |
| `gateway_base_url` | `""` | User-configured gateway base URL (`http://...` or `https://...`). |
| `temperature_unit` | `f` | Display temperature unit (`f` or `c`). |
| `live_widget_mode` | `false` | Enables the 5-second Wi-Fi foreground SSE stream instead of 15-minute WorkManager polling. |
| `alerts_enabled` | `false` | Enables local notifications when `CO2 >= 1400 ppm` or `PM2.5 AQI >= 101` (30-minute cooldown). |
| `widget_instance_<id>` | `WORST,CO2,TEMP,TVOC` | Per-widget fields (up to 6), header/refresh/footer toggles, background style, and contrast mode. `WORST` surfaces the highest-severity lane of AQI, VOC/NOx and CO₂ (ties break AQI → VOC → CO₂); widget header status also reflects this worst lane. |

## Security

- Strictly read-only client: sends only `GET` requests and makes no hardware configuration writes.
- `network_security_config.xml` enables cleartext HTTP (`cleartextTrafficPermitted="true"`) so local LAN IP addresses and `.local` mDNS hostnames work without TLS. Use only on a trusted private network or behind a VPN/Tailscale tunnel.
- Contains no Firebase, Google Play Services, or external analytics SDKs.

## Related

- [PiGradient Tray](https://github.com/LeHuman/PiGradient-Tray) — desktop tray companion in the PiGradient project.
