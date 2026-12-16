# HyperOTP · 灵动验证码

**English** | [简体中文](README.md)

![Android](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.20-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Miuix%200.9.4-4285F4?logo=jetpackcompose&logoColor=white)
![Version](https://img.shields.io/badge/version-1.2.0-267BFF)
![License](https://img.shields.io/badge/license-Apache--2.0-blue)
[![Android CI](https://github.com/FlyRenxing/hyper-otp/actions/workflows/android-ci.yml/badge.svg)](https://github.com/FlyRenxing/hyper-otp/actions/workflows/android-ci.yml)

HyperOTP is a lightweight, open-source Android utility that extracts one-time verification codes from notifications and presents them through Live Updates / dynamic island surfaces. It listens for notifications from selected apps, extracts Chinese and English OTP codes, offers one-tap copy, and prefers the official Android 16/17 Live Updates API for status-bar capsules — compatible with Xiaomi Super Island, OPPO Fluid Cloud, vivo Atomic Island, Samsung Now Bar, and Pixel Live Updates.

## Features

| Feature | Description |
| --- | --- |
| Notification listener & app picker | Built on `NotificationListenerService`; monitors OpenBubbles (`com.openbubbles.messaging`) by default and lets you search and toggle any installed app |
| Rich notification parsing | Supports `MessagingStyle`, `BigTextStyle`, and `InboxStyle`, combining title, body, and message lines |
| Deduplication | Identical app + code pairs are processed at most once within 15 seconds |
| Bilingual OTP extraction | Recognizes Chinese and English keywords, code-before/after-keyword patterns, grouped digits, and alphanumeric codes, with brand signature detection (e.g. `【支付宝】`, `[Apple]`) |
| False-positive filtering | Rejects amounts, dates, years, phone numbers, order IDs, hotlines, and other common non-OTP numbers |
| Android 16/17 Live Updates | Uses `POST_PROMOTED_NOTIFICATIONS`, `setRequestPromotedOngoing`, and `setShortCriticalText` by default on API 36+ |
| Xiaomi focus protocol | Optional `miui.focus.param` support via HyperIsland-ToolKit, with Xiaomi Focus and Hybrid channel modes |
| One-tap copy & history | Copy / dismiss actions on the capsule or notification, optional silent auto-copy, and a recent 20-code history list |
| In-app test trigger | Generate a mock OTP and preview the island / notification instantly to verify permissions and styling |
| Boot auto-start | `BootCompletedReceiver` with an in-app switch rebinds the listener after reboot or app update |
| Multi-brand keep-alive helpers | Built-in auto-start and background guidance for Xiaomi / Redmi / POCO, Huawei, Honor, OPPO / OnePlus / Realme, vivo / iQOO, Samsung, Meizu, Lenovo / Motorola, Nubia / RedMagic, Asus, and generic Android |
| Native HyperOS-style UI | Kotlin + Jetpack Compose + Miuix 0.9.4 + DataStore Preferences, with dark mode support |

## Display Modes & Compatibility

| System / Device | Default presentation | Notes |
| --- | --- | --- |
| Android 16+ (API 36+) | Live Updates | Uses the official `POST_PROMOTED_NOTIFICATIONS` API; compatible with Xiaomi Super Island, OPPO Fluid Cloud, vivo Atomic Island, Samsung Now Bar, and Pixel Live Updates |
| Xiaomi devices (HyperOS / MIUI) | Live Updates first; Xiaomi Focus or Hybrid optional | Xiaomi Focus mode writes `miui.focus.param` via HyperIsland-ToolKit |
| Android 10–15 | High-priority banner + one-tap copy | Standard notification channel with copy and dismiss actions |

### Xiaomi HyperOS 4 XMS Signature Note

On Xiaomi HyperOS 4, the system validates `miui.focus.param` focus notifications written by third-party apps with XMS signature authentication. Without a valid signature, the system may return `-300` and the focus capsule may not appear. Therefore:

- **Live Updates mode is recommended on Android 16+ devices**, because it relies on official public Android APIs rather than Xiaomi's private allowlist or XMS signature.
- Xiaomi Focus and Hybrid modes are intended for environments where the app is allowlisted or the legacy focus protocol remains compatible. You can switch modes in Settings.

## Requirements

- Android 10 or later (`minSdk 29`, `targetSdk 36`, `compileSdk 37`)
- Notification access and notification posting permission
- On Android 16+, Live Updates also requires the promoted notifications permission (`POST_PROMOTED_NOTIFICATIONS`)
- Battery optimization exemption and OEM auto-start permission are recommended

## Usage

1. Install and open HyperOTP.
2. Grant notification access and notification permission from the home screen; on Android 16+, also enable Live Updates permission.
3. Open the Apps tab and confirm OpenBubbles is selected or add other apps to monitor.
4. Configure auto-copy, boot auto-start, auto-expand capsule, dismiss-after-copy, and display mode in Settings.
5. Use the in-app test button to verify the effect, then let HyperOTP extract codes from incoming notifications.

## Build

The project uses the Gradle Wrapper, JDK 21, and Android SDK Platform 37.

```bash
./gradlew testDebugUnitTest assembleRelease
```

Release APK output:

```text
app/build/outputs/apk/release/app-release.apk
```

> Release builds in this repository are signed with the debug keystore by default for convenient sideloading. Configure your own signing key before official distribution.

## Credits

- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix): HyperOS-style Compose UI components (Miuix 0.9.4).
- [D4vidDf/HyperIsland-ToolKit](https://github.com/D4vidDf/HyperIsland-ToolKit): Xiaomi focus notification protocol builder (HyperIsland-ToolKit 0.4.5).

## License

Licensed under the [Apache License 2.0](LICENSE), Copyright 2026 FlyRenxing.
