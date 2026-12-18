# Features & comparison

How this app compares with Apple's Dynamic Island (iPhone 14 Pro and later) and Google's Android 16 *Live Updates* (status-bar chips on Pixel).

| Feature | iPhone | Pixel / Android 16 | This app |
|---|:---:|:---:|:---:|
| Morphing island around the camera (rest → compact → expanded, spring animation) | ✅ | chip | ✅ |
| **Invisible at rest** (shrinks into the camera hole) | ✅ | – | ✅ + calibrate mode |
| Two activities at once (pill + side bubble), tap to swap | ✅ | – | ✅ |
| Now playing: artwork, waveform, progress, controls | ✅ | partial | ✅ any MediaSession app |
| Incoming call answer/decline, call timer | ✅ | partial | ✅ phone + VoIP (CallStyle) |
| Timers / stopwatch | ✅ | ✅ | ✅ + built-in tools |
| Turn-by-turn navigation | ✅ | ✅ | ✅ navigation notifications |
| Downloads, deliveries, rides, live sports | ✅ (Live Activities) | ✅ | ✅ progress + *Live Updates* + popular apps |
| **Every notification**, with **tap-to-preview** and **inline quick reply** | – | – | ✅ |
| Payment confirmation | ✅ Apple Pay | – | ✅ Google Wallet + UPI apps |
| Unlock animation | ✅ Face ID | – | ✅ |
| Charging / low battery | ✅ | – | ✅ with battery bar |
| Silent / vibrate, Focus | ✅ | – | ✅ ringer modes, Do Not Disturb |
| Earbuds connected + battery | ✅ AirPods | – | ✅ when earbuds report battery (AirPods, Xiaomi/Redmi Buds, Bluetooth audio); "On call" card during calls |
| Airplane mode, no data / back online, hotspot, NFC | ✅ | – | ✅ |
| Location, Data saver, Battery saver, Cast shortcuts | partial | ✅ | ✅ Toolbox; Cast card + system routes and Cast settings |
| **System Monitor** (live CPU, RAM, battery current/temp, running apps) | – | – | ✅ (Usage Access optional) |
| **Mark read** for any clearable notification | – | – | ✅ app's own read action or dismiss; Inbox history kept |
| Search Google… and AI shortcuts (Gemini, ChatGPT, Perplexity, Claude, DeepSeek, Qwen, Kimi, Doubao, Ernie) | – | – | ✅ app if installed, else the website |
| Accessibility protection when a battery saver turns it off | – | – | ✅ best-effort notice with one-tap re-enable |
| Screen & voice recording indicator | ✅ | – | ✅ red REC + timer |
| Camera / mic in-use dots | ✅ | ✅ | ✅ |
| Flashlight on | ✅ | – | ✅ tap to turn off |
| Island tools: 25+ customisable tools + any app, paged | – | – | ✅ |
| **Notification Inbox** (encrypted, until cleared, search, OTP copy) | – | – | ✅ |
| Stop duplicate pop-ups (pop-up guide, move-to-island, no double peeks) | – | – | ✅ |
| Themes, size, roundness, opacity, outline, animation speed | – | – | ✅ |
| Per-app on/off, hide content on lock screen, hide in the app's own screen | partial | partial | ✅ |
| One APK with every official feature built in | – | – | ✅ since 3.0 |
| Works offline; no ads, analytics or tracking | ✅ | ✅ | ✅ core features offline; network only for features you enable |

**Not possible on Android** (they depend on Apple's own system or Google's): Apple Watch / CarKey unlock, AirDrop, AirPlay, SharePlay, Find My, SIM alerts. Gemini's system overlay also can't be embedded by a third-party app; the island offers a one-tap Gemini shortcut instead, and AirPods/Xiaomi battery is shown only when the earbuds report it.

## Island states
<img src="screenshots/03-music-controls.webp" width="24%"/> <img src="screenshots/05-quick-reply.webp" width="24%"/> <img src="screenshots/07-split.webp" width="24%"/> <img src="screenshots/08-tools.webp" width="24%"/>
<img src="screenshots/10-themes.webp" width="24%"/>

<sub>Illustrations of the real layouts.</sub>

## The app (3.0)
Three tabs designed to Apple's Human Interface Guidelines: **Island** (status, Inbox, module tiles, your tools, pinned note, Try it), **Modules** (built-in features and any third-party modules, each with its shortcuts and a ⋯ menu; Get more from the catalog) and **Settings**. Light and dark, text follows your font size, TalkBack throughout ([ACCESSIBILITY.md](ACCESSIBILITY.md)). Long-press a module tool in the island for that module's shortcuts.

## Built-in features
Since 3.0 the official features are compiled into the single APK and listed as **Built-in** in Modules: you can turn one off or on, but there is no separate install, uninstall or update. Each runs in its own private process, and the built-in Updater updates the whole app.
- **Meeting Notes**: "Record meeting" island tool, red REC timer with live captions, Pause / Stop in the island, on-device English transcript (Moonshine Small or Tiny), playback with tap-to-jump, share / copy, and with AI Engine: automatic **AI notes** (summary, decisions, action items, open questions; 5 templates) with progress in the island. **Hindi and Hinglish** (live with Android's on-device Hindi recognizer where the phone has it, otherwise with the Speech Pack after recording) and **Import Audio File** (MP3, M4A, WAV, OGG, FLAC).
- **Speech Pack**: on-device Hindi / Hinglish speech-to-text (Meta Omnilingual ASR, Standard 365 MB or Best 1.0 GB), Devanagari for Hindi and Latin letters for English words, **Try It** on any audio file, used by Meeting Notes.
- **AI Engine**: on-device language model (Qwen3 0.6B / 1.7B or Gemma 4 E2B on LiteRT-LM), optional GPU, "Try it" box with speed. Powers Meeting Notes (notes and **Ask about this meeting** with tappable timestamps) and Smart Inbox ("Catch me up" in the Inbox or as an island tool, ✨ reply suggestions; opt-in). On phones with **Gemini Nano**, Meeting Notes can use it while on screen, with no download.
- **Calendar**: next-meeting countdown, pop-up 5 minutes before with one-tap Join (Meet, Zoom, Teams, Webex), progress while it runs.
- **Automation Bridge**: Tasker, MacroDroid or adb can show cards and tools in the island; outbound tool/event broadcasts go only to the receiving app chosen in its settings.
- **Screen Recorder**: record from the island tool or tile, 3-2-1 countdown, REC timer with Pause / Resume / Stop, sound from the microphone, the phone or both, 720p / 1080p / full resolution, MP4 in Movies › Dynamic Island, Play / Share card.
- **Weather & AQI**: Open-Meteo weather and India's AQI on the CPCB scale, a tile, an optional always-on temperature + AQI, rain-in-45-minutes and poor-air alerts. Approximate location only while its screen is open; turning it off in Modules stops all downloads.
- **Scanner**: QR codes and barcodes (ZXing, on the phone) with the right buttons (open link, join Wi-Fi, pay with UPI, call, email, add contact), and documents to one straightened PDF (page corners, Color / Grayscale / Black & White). No ML Kit and no network calls.
- **Updater** (built in, can be turned off in Modules): Software Update for the single APK from GitHub Releases: daily check, what's new, checksum and signing-key checks, Android's install prompt. It also refreshes the signed module catalogue for **Modules → Get more**.

## Tools and protections added in 3.0
- **Toolbox:** Location, Airplane mode, Hotspot, Cast, Data saver and Battery saver shortcuts, plus **System Monitor** (live CPU, RAM, battery level/current/temperature and running apps; Usage Access is optional).
- **Cast:** a card while casting, with the system routes and Cast settings. The app uses Android's `MediaRouter` only (no Google Cast SDK), so routes are whatever the system exposes.
- **Search & AI:** **Search Google…** with text input, and one-tap tools for Gemini, ChatGPT, Perplexity, Claude, DeepSeek, Qwen, Kimi, Doubao and Ernie (the app if installed, otherwise the website).
- **Earbuds & calls:** battery for AirPods, Xiaomi/Redmi Buds and Bluetooth audio when the earbuds report it, plus an "On call" card when a call runs through them.
- **Mark read:** every clearable notification gets **Mark read** — the app's own read action when it has one, otherwise the notification is dismissed. The Inbox entry stays and only its read flag changes.
- **Accessibility protection:** a 15-minute watchdog posts a one-tap "turn Accessibility back on" notice if a battery saver switched it off. Android decides; the app can't override it.

## Third-party modules
Third-party modules are still supported: separate apps with their own permissions (see [MODULES.md](MODULES.md)). Each asks for its own permissions; shortcuts appear on its card in the Modules tab and can be added to the island's tools; its icon can be hidden from the app drawer.

