<div align="center">

# Dynamic Island for Android

**An open-source, privacy-first Dynamic Island for any Android 12+ phone with a punch-hole or notch.**
Music, calls, timers, message previews with quick reply, live scores, deliveries, payments, charging and more.
At rest it shrinks into your camera hole and disappears.

[![XERJ Corpus Hub contributor](https://hub.xerj.org/contributors/ajitpal/badge.svg)](https://hub.xerj.org/contributors/ajitpal)

[**Website**](https://ajitpal.github.io/dynamic-island-android/) ·
[**Download APK**](https://github.com/ajitpal/dynamic-island-android/releases/latest) ·
[Install guide](docs/INSTALL.md) ·
[Features](docs/FEATURES.md) ·
[How it works](docs/ARCHITECTURE.md) ·
[Privacy](PRIVACY.md)

![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![No ads · no tracking](https://img.shields.io/badge/ads%20%26%20tracking-none-success)
![License: MIT](https://img.shields.io/badge/License-MIT-blue)

<img src="docs/screenshots/01-resting.webp" width="19%" alt="Invisible at rest"/> <img src="docs/screenshots/02-music.webp" width="19%" alt="Now playing"/> <img src="docs/screenshots/04-message-preview.webp" width="19%" alt="Message preview"/> <img src="docs/screenshots/06-call.webp" width="19%" alt="Incoming call"/> <img src="docs/screenshots/09-live-updates.webp" width="19%" alt="Live updates"/>

<sub>The island (illustrations).</sub>

<img src="docs/screenshots/app/app-01-island.png" width="19%" alt="Island tab"/> <img src="docs/screenshots/app/app-02-modules.png" width="19%" alt="Modules tab with shortcuts"/> <img src="docs/screenshots/app/app-03-settings.png" width="19%" alt="Settings tab"/> <img src="docs/screenshots/app/app-06-welcome.png" width="19%" alt="Welcome"/> <img src="docs/screenshots/app/app-10-modules-dark.png" width="19%" alt="Modules tab, dark"/>

<sub>The app (rendered from code on every build). Real-device captures from contributors are welcome; see <a href="docs/screenshots/README.md">docs/screenshots</a>.</sub>

</div>

---

## Why this exists

The iPhone's Dynamic Island is a great idea: a small, living glimpse of what your phone is doing. Pixel phones have *Live Updates* chips, and some Android skins have their own islands, but most Android phones get nothing, or an app full of ads that needs network access.

This app aims to be the clean alternative:
- **Open source** (MIT): read every line.
- **One APK, everything built in:** the official features (AI Engine, Meeting Notes, Speech Pack, Screen Recorder, Weather & AQI, Scanner, Calendar, Automation Bridge, Updater) ship inside the app, each in its own private process. No add-on APKs to install.
- **No ads, no analytics, no tracking, no accounts.** The network is used only by features you enable: model downloads, weather, update checks and the signed module catalogue.
- Works across brands: Xiaomi / Redmi / POCO, Samsung, OnePlus, OPPO, realme, vivo, iQOO, Motorola, Nothing, Pixel and more.

## Features at a glance

<!-- GEN:features -->
| | |
|---|---|
| 📦 **One APK, everything built in** | All official modules ship inside the app: AI Engine (on-device LLM), Meeting Notes + Speech Pack, Screen Recorder, Weather & AQI, Scanner, Calendar, Automation Bridge, Updater and Gemini Nano — no add-on APKs to install. Third-party modules stay supported |
| 🖥️ **System Monitor** | A toolbox panel with live CPU, RAM, battery level/current/temperature and running apps (Usage Access optional), refreshed every second |
| 🎧 **Earbuds & calls** | AirPods, Xiaomi/Redmi Buds and other Bluetooth audio: battery when the earbuds report it, plus an "On call" card when a call runs through them |
| ✅ **Mark read anywhere** | Every clearable notification gets a Mark read action (the app's own read action when it has one, otherwise dismiss); the Inbox history is kept and only its read flag changes |
| 📺 **Cast and quick switches** | Toolbox shortcuts for Location, Airplane mode, Hotspot, Cast, Data saver and Battery saver; the Hotspot card has Turn off and opens the exact hotspot page, and a Cast card appears while casting |
| 🔎 **Search & AI shortcuts** | Search Google from the island, or jump to Gemini, ChatGPT, Perplexity, Claude, DeepSeek, Qwen, Kimi, Doubao and Ernie (app if installed, else the website) |
| 🔋 **Accessibility protection** | Some battery savers switch Accessibility off; a 15-minute watchdog posts a one-tap "turn it back on" notification (Android decides — the app can't override it) |
| 🔋 **Battery Saver, never Ultra** | The Battery Saver action on low-battery notices and the island's Battery Saver tool only target normal Battery Saver (or open the normal Battery Saver screen); the OEM Ultra Battery Saver is never triggered |
| ⬇️ **One-tap updates** | The built-in Updater checks GitHub Releases once a day and installs the single APK after your confirmation; modules update with the app |
| 🫥 **Invisible at rest** | Shrinks to exactly your camera hole, with a calibrate mode for a pixel-perfect fit |
| 🎵 **Now playing** | Any music or video app: artwork colour, animated bars, seek progress, play/pause/skip |
| 💬 **Preview, then decide** | Tap to read the full notification in the island; quick reply inline (with ✨ suggested replies), or open the app |
| 📞 **Calls** | Answer or decline in the island (phone, WhatsApp, Telegram…), then a live call timer |
| ⏱ **Timers & stopwatch** | From your Clock app or the island's own tools |
| 🏏 **Live updates** | Navigation, deliveries, rides and live scores from any app (Android 16 Live Updates supported) |
| 💳 **Payments** | Confirmation glimpse for Google Wallet and UPI apps (GPay, PhonePe, Paytm, BHIM, CRED) |
| ⚡ **System glimpses** | Charging, low battery, silent/vibrate, DND, earbuds + battery, airplane mode, offline / back online, hotspot, NFC, unlock, flashlight |
| 🔴 **Recording** | Screen and voice recording with a red REC timer, camera/mic in-use dots |
| 🫧 **Three at once** | Several activities run together: one in the island, the next in a circle beside it with a +1 badge. Tap to switch, touch and hold to see them all |
| 🔋 **Info pill** | Optional: when nothing is running, a small pill shows what you choose beside the camera (time, battery, date, next alarm, unread count or network) |
| 🧰 **Island tools** | Long-press the empty island: 25+ tools you choose and arrange, any app, and shortcuts from your modules |
| 📥 **Notification Inbox** | Every notification kept (encrypted, on-device) until you clear it: search, filters, OTP copy, ✨ Catch me up |
| 🚫 **No double pop-ups** | Turn off system banners per app, or move notifications into the island; never pops twice |
| 🎨 **Make it yours** | 7 themes, width, height, roundness, opacity, glow outline, animation speed, pop-up width and text size |
| 📱 **Simple app** | A short first-run setup, then three tabs (Island, Modules, Settings) laid out the way iPhone settings are |
| ⏻ **On/off switch** | Turn the island off and on from the app or a Quick Settings tile; your Inbox keeps working |
| ♿ **Accessible** | Large-text ready, 48 dp touch targets, TalkBack labels, respects reduced motion and your "time to take action" setting |
| 🙈 **Polite** | Hides an app's activity while that app is open, hides message text on the lock screen, per-app on/off |
| 🎙 **Meeting Notes** (built-in) | Record a meeting from the island or import an audio file: REC timer, live captions, on-device transcript in English, Hindi or Hinglish, playback, AI notes (summary, decisions, action items) and Ask about this meeting. |
| 🗣 **Speech Pack** (built-in) | Hindi and Hinglish speech-to-text on your phone (Meta's Omnilingual ASR) for Meeting Notes, when the phone's own speech recognition can't do Hindi offline. Hindi in Devanagari, English words in Latin letters. Offline after a one-time download. |
| ✨ **AI Engine** (built-in) | A small language model on your phone (Qwen3 or Gemma 4 via LiteRT-LM, or Gemini Nano where available) for meeting notes, Catch me up and reply suggestions. Offline after a one-time download. |
| 📅 **Calendar** (built-in) | Next meeting countdown, a pop-up 5 minutes before with one-tap Join (Meet, Zoom, Teams, Webex), progress while it runs. |
| 🔗 **Automation Bridge** (built-in) | Tasker, MacroDroid or adb can show cards and tools in the island, protected by a secret key. Outbound tool/event broadcasts go only to the receiving app you choose in its settings. |
| ⏺️ **Screen Recorder** (built-in) | Record your screen from the island: 3-2-1 countdown, red REC timer with Pause and Stop, sound from the microphone, the phone or both, then Play or Share. Saved to Movies › Dynamic Island, never uploaded. |
| 🌤️ **Weather & AQI** (built-in) | The weather and India's air quality index (CPCB scale) in your island: a tile, an optional always-on temperature and AQI, and alerts before rain and when the air turns poor. Data from Open-Meteo; location only while you look. |
| 🔳 **Scanner** (built-in) | Scan QR codes and barcodes from the island: open links, join Wi-Fi, pay with UPI (the payee is shown first), call, email or add contacts. Scan documents into one straightened PDF in Color, Grayscale or Black & White. Read on your phone, no Google ML Kit; the scanner makes no network calls. |
| ⬇️ **Updater** (built-in) | Keeps Dynamic Island up to date from GitHub Releases: checks once a day, shows what's new, and installs only after you tap Update and confirm. Also refreshes the signed module catalogue between releases. Off in Modules means no checks at all. |
<!-- /GEN:features -->

Full list and the iPhone / Pixel comparison: **[docs/FEATURES.md](docs/FEATURES.md)**.

### Gestures
| Gesture | Action |
|---|---|
| Tap | Preview the full content (or open the app; set this in Behaviour) |
| Long-press / swipe down | Expand · music controls |
| Empty island: swipe down / long-press | **Inbox** / **your tools** (swipe sideways for more pages) |
| Swipe up or sideways | Shrink back to the pill (the activity keeps running) |
| Tap the side bubble | Switch between two running activities |
| Tap the empty pill | Bring back shrunk activities |

## Modules: built in, plus third-party add-ons

Since 3.0 every official feature is **built into the single APK**. They are listed in the app's **Modules** tab as **Built-in**: you can turn one off or on, but there is nothing to install, uninstall or update separately, and the built-in Updater updates the whole app. Their shortcuts appear in the island's tools and on the Modules tab.

Third-party modules are still supported: a module is a separate app with its own permissions that adds cards, island tools and a tile through the module SDK. Anyone can [build a module](docs/MODULES.md), with or without an AI coding agent ([agent guide](docs/modules/AGENT_GUIDE.md)).

<!-- GEN:modules -->
| Built-in feature | What it adds | Shortcuts it puts in the island and the app | Permissions |
|---|---|---|---|
| 🎙 **Meeting Notes** | Record a meeting from the island or import an audio file: REC timer, live captions, on-device transcript in English, Hindi or Hinglish, playback, AI notes (summary, decisions, action items) and Ask about this meeting. | Record meeting, Import audio, Recordings, Ask last meeting | Microphone, Notifications, Internet (one-time model download) |
| 🗣 **Speech Pack** | Hindi and Hinglish speech-to-text on your phone (Meta's Omnilingual ASR) for Meeting Notes, when the phone's own speech recognition can't do Hindi offline. Hindi in Devanagari, English words in Latin letters. Offline after a one-time download. | Speech Pack, Try it on an audio file | Notifications, Internet (model download only) |
| ✨ **AI Engine** | A small language model on your phone (Qwen3 or Gemma 4 via LiteRT-LM, or Gemini Nano where available) for meeting notes, Catch me up and reply suggestions. Offline after a one-time download. | AI Engine, Try AI | Notifications, Internet (model download only) |
| 📅 **Calendar** | Next meeting countdown, a pop-up 5 minutes before with one-tap Join (Meet, Zoom, Teams, Webex), progress while it runs. | Next meeting, Open (settings) | Calendar |
| 🔗 **Automation Bridge** | Tasker, MacroDroid or adb can show cards and tools in the island, protected by a secret key. Outbound tool/event broadcasts go only to the receiving app you choose in its settings. | Two automation tools you name, Open (settings) | None |
| ⏺️ **Screen Recorder** | Record your screen from the island: 3-2-1 countdown, red REC timer with Pause and Stop, sound from the microphone, the phone or both, then Play or Share. Saved to Movies › Dynamic Island, never uploaded. | Record screen, Recordings | Microphone (only for sound), Notifications |
| 🌤️ **Weather & AQI** | The weather and India's air quality index (CPCB scale) in your island: a tile, an optional always-on temperature and AQI, and alerts before rain and when the air turns poor. Data from Open-Meteo; location only while you look. | Weather, Forecast & AQI | Internet (Open-Meteo only), Approximate location (optional, only while open) |
| 🔳 **Scanner** | Scan QR codes and barcodes from the island: open links, join Wi-Fi, pay with UPI (the payee is shown first), call, email or add contacts. Scan documents into one straightened PDF in Color, Grayscale or Black & White. Read on your phone, no Google ML Kit; the scanner makes no network calls. | Scan Code, Scan Document, Scans | Camera (only while scanning) |
| ⬇️ **Updater** | Keeps Dynamic Island up to date from GitHub Releases: checks once a day, shows what's new, and installs only after you tap Update and confirm. Also refreshes the signed module catalogue between releases. Off in Modules means no checks at all. | Software Update | Internet (GitHub and the project website only), Install apps (you confirm each), Notifications |
<!-- /GEN:modules -->

## Install (2 minutes)

1. Download the single **APK** (`DynamicIsland-v3.0.0.apk` or newer) from [Releases](https://github.com/ajitpal/dynamic-island-android/releases/latest) and open it. If Play Protect warns about an unknown developer, tap *More details → Install anyway*. Everything is included; there are no module APKs to install.
2. **Android 13+:** Android blocks notification and accessibility access for apps installed from a file. Try the toggle once, then go to *App info → ⋮ → Allow restricted settings*.
3. In the app, turn on **Notification access** and the **Accessibility service**, and allow any feature permissions you want (camera, microphone, calendar, location, Bluetooth, notifications) when prompted.
4. Follow **"Keep it running"** for your phone brand (the app detects it).
5. Tap the **Try it** chips to see every state.
6. **Stay up to date:** the **built-in Updater** checks GitHub Releases once a day and installs the new APK after you confirm; turning it off in **Modules** stops all checks. You can also download new versions from [Releases](https://github.com/ajitpal/dynamic-island-android/releases/latest) yourself.

Step-by-step guides per brand, plus an ADB alternative: **[docs/INSTALL.md](docs/INSTALL.md)**.

## Privacy and network

- **No ads, no analytics, no crash reporters, no tracking, no accounts.** Nothing you type, say, scan, record or receive is sent to the project or anyone else.
- **Network use is limited to features you enable**, and only when they are used:
  - AI Engine, Speech Pack and Meeting Notes download their on-device models once from their hosts (Hugging Face, Moonshine AI) — audio, transcripts, prompts and answers stay on the phone.
  - Weather & AQI fetches the weather and air quality from Open-Meteo.
  - The built-in Updater checks GitHub Releases daily for new versions, downloads the new APK only when you tap Update, and refreshes the signed module catalogue from the project website.
  - Google Search and AI shortcuts open the app or website you chose; nothing is sent by the island itself.
- **Everything else stays on the device:** notifications and Inbox (encrypted), recordings, scans, calendar, settings and diagnostics.
- Because these features are now inside the app, the APK declares the **INTERNET** permission. The island still works fully offline: reading notifications, media, timers, tools, earbuds and the Inbox never need the network.

See [PRIVACY.md](PRIVACY.md) for the full policy.

## Permissions, honestly

| Permission | Why |
|---|---|
| Notification access | Read notifications and media sessions **on the device** to show them in the island, reply, control playback, and mark notifications read |
| Accessibility service | Draw the island **above the status bar and lock screen**, and know which app is open (to hide its own activity). **No screen content is read** (`canRetrieveWindowContent=false`). |
| **Internet, network state** | Features you turn on only: AI/speech model downloads, weather from Open-Meteo, update checks/downloads from GitHub, the signed module catalogue. No ads, analytics or tracking. |
| Camera | Scanner only while a scan screen is open |
| Microphone | Meeting Notes while recording; Screen Recorder when you choose a sound option |
| Calendar | Next meeting and its Join pop-up |
| Approximate location (optional) | Weather, only while its screen is open; never in the background |
| Bluetooth (optional) | Earbuds name and battery; in-call state comes from Android's audio mode |
| Usage access (optional) | System Monitor's running-apps list; only if you grant it in Android settings |
| Notifications | Recording, update announcements and download/update progress, the Accessibility protection notice |
| Install apps | Built-in Updater only; Android asks you to confirm every update (and only apps signed with the project's release key are accepted) |
| Request uninstall | **Uninstall** in a third-party module's ⋯ menu. Android shows its own confirmation; the built-in features can't be uninstalled separately. |
| Boot completed, foreground services | Resume the updater's daily check and the accessibility watchdog after a reboot; keep long recordings and downloads running |

**Third-party modules** ask for their own permissions, only if you install them. See [PRIVACY.md](PRIVACY.md).

## Build from source

```bash
git clone https://github.com/ajitpal/dynamic-island-android.git
cd dynamic-island-android
./gradlew assembleDebug            # → app/build/outputs/apk/debug/app-debug.apk (one APK, everything included)
```
Project layout: `app/` (the island, with all built-in features compiled in), `modules/*` (library modules built into the app), `module-sdk/` (library for third-party module developers), `templates/module-template/` (standalone template for a third-party module), `catalog/` (listed third-party modules), `tools/` (docs and catalog generators), `docs/` (website and guides).
Requires JDK 17+ and the Android SDK (or just open the folder in Android Studio).
Release signing is optional: create `keystore.properties` (git-ignored) with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`.
Without it, release builds fall back to the debug key.

Stack: Kotlin 2.4 · AGP 8.7 · minSdk 31 / targetSdk 35 · coroutines · Material 3 · no Compose · LiteRT-LM and ML Kit for AI (with Gemini Nano where available), ONNX Runtime for speech, CameraX + ZXing for scanning.

## Contributing

Ideas, bug reports and device reports are very welcome. The most useful thing you can send is a **Diagnostics** screenshot from the bottom of the app's screen together with your phone model. See [CONTRIBUTING.md](CONTRIBUTING.md).

Good first issues: real-device screenshots, translations, three simultaneous activities, a home-screen widget.
What's next, including the add-on module platform: **[ROADMAP.md](ROADMAP.md)**.

## How it was built

This app was designed and built by [Ajit Kumar Pal](https://github.com/ajitpal) in a few short iterations with an AI pair-programmer (Claude), and tested on a real POCO M8. The story, including what went wrong and how each problem was fixed, is in the accompanying blog post.

## License

[MIT](LICENSE) © 2026 Ajit Kumar Pal. "Dynamic Island" is used descriptively; this project is not affiliated with Apple, Google or any phone maker.
