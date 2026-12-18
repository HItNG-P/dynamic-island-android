# Single-APK + bug-fix + feature roadmap

Status: in progress · Branch: `feat/single-apk-all-in-one` · Base: `f9173d6` (v2.4.2)

This is the working plan for the request to (a) debug every reported finding, (b) add the
requested features, and (c) merge every official module into the main app so there is one APK.
It is written to stay readable by both humans and coding agents. Task IDs are stable and can be
used in commits / PR notes.

## 0. Baseline (verified by reading the repo)

- Host app `com.ajit.dynamicisland` (`app/`), SDK (`module-sdk/`), 9 application modules
  (`ai`, `automation`, `calendar`, `scanner`, `screen`, `speech`, `updater`, `voice`, `weather`)
  and one library module (`nano`).
- Modules are separate apps today: separate `applicationId`, launcher activity-alias, manifests,
  resources and Application classes (`AiEngineApp`, `SpeechApp`). The host finds them through
  `ACTION_MODULE` + certificate checks, binds them over AIDL and renders their cards/tiles/tools.
- Cross-module coupling: Meeting Notes (`voice`) binds the AI Engine (`AiEngineService`,
  `ACTION_AI_ENGINE`) and Speech Pack (`SpeechService`, `ACTION_SPEECH_ENGINE`) through
  `module-sdk` clients; the host also uses `AiClient` for Catch me up / Smart replies and the
  Updater for self-updates, the signed catalogue and pending-update display.
- Permissions held only by modules today: INTERNET, ACCESS_NETWORK_STATE, RECEIVE_BOOT_COMPLETED,
  REQUEST_INSTALL_PACKAGES, POST_NOTIFICATIONS, RECORD_AUDIO, CAMERA, READ_CALENDAR,
  ACCESS_COARSE_LOCATION, FOREGROUND_SERVICE + types. The host itself is deliberately offline
  today ("no INTERNET permission") and several strings/docs/onboarding pages say so.
- Resource names duplicated across app + modules: shared `hig_*` colours, `Theme.Module`,
  identical drawables, plus a handful of **differing** drawables (`ic_bell`, `ic_bolt`,
  `ic_check` fillType only, `ic_close`, `ic_moon`, `ic_play`, `ic_timer`, `ic_wifi`,
  `ic_launcher*`). Values duplicates are byte-identical except `themes.xml`, whose shared styles
  are identical. Launcher icons/aliases of modules are not needed once the screens are opened
  from the main app.
- SharedPreferences: one cross-module collision — `"usage"` is used by both
  `AiEngineService` and `SpeechService`. All other names are unique. File dirs audited: AI
  `models/`, `prepared/`, `diagnostics.log`; Speech `models/` (same dir name as AI but different
  file names; keep separate or prefix); Updater `catalog/`, cache `updates/`; Voice
  `recordings/`; Scanner cache `scan-pages/`; all safe. Scanner/Screen use MediaStore with
  `OWNER_PACKAGE_NAME = ctx.packageName`; after the merge that becomes the host package — keep.
- Build environment: JDK 17 is installed at `C:\Program Files\Microsoft\jdk-17.0.20.1+1`;
  Android SDK at `%LOCALAPPDATA%\Android\Sdk` has `platforms/android-36`, `android-37.0`,
  `android-37.1` and `build-tools/35.0.0`, `36.0.0`, but **not `platforms/android-35`**
  (compileSdk is 35). Gradle 8.11.1 wrapper is cached; AGP 2.7.x deps and several module
  dependencies are not in the Gradle cache, so one online dependency resolution is required.
  No build has been run yet (per user: build tools will be supplied later).

## 1. Decisions

- **D1 — one APK, source-level merge.** Official modules become Android **library modules**
  included by `:app` (one Gradle build, one APK, one signing config, one Application class).
  No APK merging/splicing. They keep their package namespaces and screens so code and UI stay
  recognisable.
- **D2 — process isolation inside the APK.** Each built-in module keeps its own private
  `android:process` (`:ai`, `:voice`, `:speech`, `:screen`, `:scanner`, `:weather`,
  `:calendar`, `:automation`, `:updater`). This preserves crash/memory isolation of the native
  runtimes and, critically, lets the AI Engine restart its process when LiteRT gets stuck
  without killing the island/overlay. The host still talks to them through the existing
  AIDL/card contract; built-in services are not exported and not discovered through
  PackageManager approval.
- **D3 — built-ins are always installed; external modules stay supported.** A `builtIn` flag
  on `ModuleInfo` drives discovery/approval/UI. Built-ins are enabled by default, shown in
  Modules as "Built-in", can be turned off/on, cannot be uninstalled or "updated" as modules.
  Third-party modules remain supported through the existing signed-catalogue/approval path.
  Launcher aliases/icons of built-in modules are removed; their screens are opened from the
  Modules tab (same UI as today's module cards).
- **D4 — single APK needs network permissions.** INTERNET and the other module permissions move
  into the app manifest; the old "no INTERNET permission / nothing leaves the phone" claims must
  be updated everywhere (Onboarding, Settings, README, docs site, PRIVACY, AGENTS, store copy)
  to the truthful statement: no ads/analytics/tracking, network only for user-enabled features
  (model downloads, weather, update checks, catalogue). Do not hide this change.
- **D5 — UI stays as-is.** No redesign. Additions appear in the existing Toolbox ("Add tools"),
  the existing expanded island cards/panels and the existing Modules/Settings pages.
  The Inbox (history/log of all notifications) is never removed, cleared or narrowed; the new
  Mark-as-Read feature only flips read state and dismisses the system notification.
- **D6 — honest limits.** Items that the OS does not allow are implemented as far as Android
  permits and documented; they are not simulated. See §5.

## 2. Bug-fix list (B01–B38 + follow-ups from review)

Every item from the review report, mapped to an area and acceptance test. Tests are pure-Kotlin
JUnit where possible; device-only behaviour gets a manual check in the verification matrix.

### Host / core
| ID | Bug | Files | Acceptance |
|---|---|---|---|
| B04 | Reply/tool input removes `primary` instead of the replied activity; `inputFor` check is dead because `endInput()` nulls it first | `app/.../ui/IslandOverlay.kt` | capture target id before `endInput`; remove target only; regression test for target selection helper if extracted |
| B05 | A new non-call peek steals an expanded incoming-call (sticky) peek; the later collapse loses the call card | `IslandOverlay.kt` (`onPeek`, `collapse`) | guard protects sticky call; unit-test the decision predicate |
| B06 | OTP regex matches zip/promo/code numbers and leaves the real OTP unmasked in Smart Inbox prompts | `core/inbox/Otp.kt`, `core/ai/SmartInbox.kt` | add cases to `CoreLogicTest`/`SmartInboxTest`; real OTP wins and is masked; 10-digit boundary |
| B07 | Catch me up stale load thread can run `summarise` for a restarted run / double release gate | `core/ai/CatchUp.kt` | run token/generation; callbacks ignored when stale; test in `CatchUpTest` |
| B13 | `detach()` leaves `digestListener` registered; old overlay kept alive and keeps upserting `sys:digest` | `IslandOverlay.kt` | unregister + reset in `detach()`; test listener removal helper |
| B14 | Catch Me Up card (`Kind.LIVE`) hidden when user turns off Live Updates | `IslandOverlay.isVisible`, `Prefs.kindEnabled` | own-app cards bypass feature toggle; test predicate |
| B15 | Inbox de-dupe map survives notification removal → identical re-post with same key is never stored | `core/inbox/InboxStore.kt`, `service/IslandNotificationListener.kt` | clear key on remove; test dedupe lifecycle |
| B16 | Unchecked `getParcelableArrayList<Bundle>` casts from module bundles crash host | `core/modules/ModuleRegistry.kt` | safe per-element reads; test malformed bundle |
| B21 | Inbox search/filter reloads race; stale result overwrites newer query | `InboxActivity.kt` | cancel previous job / generation check; test adapter race helper |
| B22 | `styleFor("Send")` matches substring `end` → destructive red | `core/NotificationParser.kt` | word/exact matching; test cases |
| B23 | `latestOtp` applies 40-row limit before the 15-minute window | `core/inbox/InboxStore.kt` | SQL time filter before limit; test |
| B35 | Bubble TalkBack text omits "Touch and hold…" when exactly 2 activities | `core/IslandStack.kt` | always include hint when long-press works; test |
| B36 | Compact swipe hides the activity but docs say "shrink back"; `dismissed` map never pruned | `IslandOverlay.kt`, `screens/SettingsPages.kt`, docs | align behaviour and copy; prune dismissed ids |
| B37 | Unverified module can be "reviewed and turned on" while dev mode is off, then stays blocked | `screens/ModulesTab.kt` | block approval path (or enable dev mode flow) with clear explanation |

### Modules
| ID | Bug | Files | Acceptance |
|---|---|---|---|
| B01 | Scanner Join Wi-Fi crashes on invalid password/SSID | `modules/scanner/.../Actions.kt`, `Payload.kt` | validation + `runCatching` + toast; unit tests |
| B02 | Screen recorder audio read error spins at 100 % CPU and loses the whole recording | `modules/screen/.../Capture.kt` | negative read → drop audio, mux video; testable helper |
| B03 | Speech Pack cancel deadlocks `TRANSCRIBING` | `voice/RecorderService.kt`, `module-sdk/speech/SpeechClient.kt` | cancel completes state + closes client; test |
| B08 | `AndroidStt.check` can call back twice → two recorder threads; executor leak | `voice/AndroidStt.kt` | atomic single answer + executor shutdown; test |
| B09 | `LlmEngine.queued` non-atomic → model never unloaded; cancelled queued job lingers; double notify on restart | `ai/LlmEngine.kt` | atomic counter / derive from jobs; cancel removes queued job; restart clears; tests |
| B10 | Updater KeyMismatch hidden as "Up to date" | `updater/Updater.kt` | keep failed state & message; test |
| B11 | APK copied into installer session on main thread (ANR risk) | `updater/Updater.kt` | move session write/commit to worker; state updates on main |
| B12 | Updater stuck in CONFIRM if background confirm launch blocked | `updater/Updater.kt` | fail/retry or notification fallback; test decision |
| B17 | Update announcement marked before notification permission check | `updater/CheckJob.kt` | mark only after successful delivery attempt; test |
| B38 | CheckJob never calls `jobFinished` when `Updater.check` returns early | `updater/CheckJob.kt`, `Updater.kt` | callback always delivered / job finished; test |
| B18 | Automation reply text broadcast without protection | `automation/AutomationModule.kt`, `SettingsActivity.kt` | explicit/package-targeted or permission-protected event; update docs/example |
| B19 | Calendar recurring event peeks only once (`eventId` key) | `calendar/CalendarModule.kt` | key by eventId+begin, prune; test |
| B20 | Calendar join-link spoofing (`evilzoom.us`) | `calendar/Meetings.kt` | host-aware matching; test |
| B24 | Modules tab update check compares versionName | `updater/CatalogSync.kt`, `app/.../ModuleUpdates.kt` | include versionCode; compare codes |
| B25 | Weather place change keeps old alert throttles | `weather/WPrefs.kt`, `Weather.kt` | clear alert memory on place change; test |
| B27 | Model row change during import/record picks wrong/missing model | `voice/MainActivity.kt`, `RecorderService.kt` | capture model at plan time or lock selection; test |
| B28 | Permission flow: no auto-start after mic grant; POST_NOTIFICATIONS skipped when mic already granted | `voice/MainActivity.kt`, `Ui.kt` | request all missing perms and start after grant; test helper |
| B29 | Busy start/summarize/import requests silently dropped | `voice/RecorderService.kt`, callers | queue or report error; test |
| B30 | Q&A ignores Devanagari questions (first windows only) | `voice/Qa.kt` | Unicode tokenizer; test |
| B31 | Cancel ignored for Gemini Nano path | `voice/Brain.kt`, `nano/Nano.kt` | cancellation propagated; test/limitation |
| B32 | AI notes overwrite user-renamed imported title | `voice/RecorderService.kt` | only adopt AI title when still default/filename |
| B33 | `Diag` shares non-thread-safe `SimpleDateFormat` + unsynchronised runs | `ai/Diag.kt` | thread-safe formatter + sync; test |
| B34 | `ensurePlayer` leaks MediaPlayer on failure | `voice/TranscriptActivity.kt` | release in catch |
| B26 | `ModuleRegistry.stop()` keeps receiver/`started` | `app/.../ModuleRegistry.kt` | unregister/reset; align with built-ins |

Also from review follow-ups:
- B39: `Updater.onInstallResult` / state machine edge cases covered by B10–B12.
- B40: `InboxStore`/`latestOtp` and `SmartInbox.mask` boundary cases covered by B06/B15/B23.

## 3. Feature specs

### F1 — Accessibility survives Ultra Battery Saver (best effort, D6)
- Android does not let an ordinary app force an accessibility service to stay enabled; OEM
  "Max/Ultra battery saver" can disable it. Implement a watchdog:
  - New `AccessibilityGuard` (app): on service `onUnbind/onInterrupt` and via a periodic
    `JobService` (15–30 min, persisted, rescheduled on boot), check `Setup.accessibility(ctx)`;
    if disabled, post a high-priority notification "Dynamic Island was turned off by battery
    saver — tap to re-enable" with a PendingIntent to `ACTION_ACCESSIBILITY_SETTINGS` and a
    second action for battery optimisation / keep-alive tips.
  - Add "Accessibility protection" section to Onboarding → Keep it running and Settings →
    Keep it running, with OEM-specific steps (Samsung/MIUI/HyperOS etc.) and a "Battery
    Saver / Ultra saver" explanation.
  - Keep the accessibility service alive across settings toggles; never call `disableSelf()`.
  - Acceptance: after simulated disable, notification appears within one job interval; tap
    opens accessibility settings; battery-saver transitions are logged to Diagnostics.
  - Limit documented in UI copy ("Android decides; this offers one-tap return + guidance").

### F2/F6 — Earbuds support (AirPods, Xiaomi, generic) + in-call state
- New `core/earbuds/EarbudsMonitor`:
  - Permission: `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` (neverForLocation); runtime request in
    onboarding/settings; graceful fallback if denied.
  - Connected devices: `BluetoothAdapter.getProfileConnectionState`/A2DP + ACL + `AudioManager`
    devices (`TYPE_BLUETOOTH_SCO`, `TYPE_BLE_HEADSET`). In-call: `AudioManager.mode` in
    `MODE_IN_CALL`/`MODE_IN_COMMUNICATION` (and SCO active) → island glimpse/card "Call via
    AirPods / earbuds" with call timer; separate from CALL notifications (don't duplicate).
  - Battery: (a) hidden `BluetoothDevice.getBatteryLevel()` (existing); (b) GATT Battery
    Service 0x180F/0x2A19 for LE earbuds (Xiaomi and others); (c) AirPods: BLE manufacturer
    advertisement parser (Apple Continuity) for L/R/case + charging, best effort; cache per
    address; update on ACL/connect/disconnect/BLE callback; no pairing or audio capture.
  - Show in existing system glimpse (`SystemEventMonitor`) and a new "Earbuds" island card /
    System Monitor row; allowed toggle in Settings → What shows; label Apple AirPods / Xiaomi
    Redmi/POCO Buds generically.
  - Acceptance: unit tests for parser with captured sample packets; on-device test matrix
    AirPods + at least one Xiaomi/Redmi earbud; documented models that don't advertise.

### F3 — Universal Mark as Read (Inbox untouched)
- NotificationListenerService bridge (`NotificationActions`): expose active SBN keys and
  `cancelNotification(key)`; mark Inbox row read without deleting it.
- On notification parse: keep a flag `clearable`/`hasReadAction`; if the notification offers an
  action titled /mark.*read|read/i, route "Mark read" to that action's PendingIntent; otherwise
  "Mark read" calls `cancelNotification(key)` (best effort; Android has no generic read API)
  and marks the matching Inbox entry read.
- Expose:
  - expanded island card: add "Mark read" for MESSAGE/GENERIC/LIVE/PROGRESS non-ongoing
    notifications (works for every app, not only SMS);
  - Inbox rows: long-press / row menu "Mark as read" (and existing read dot) that also dismisses
    the live system notification when still present.
- Do not remove or truncate Inbox entries, DB, filters, search, or logs. Update only `read=1`.
- Acceptance: tests for action selection; manual matrix with SMS, WhatsApp-like messaging,
  Gmail-style notification with explicit Mark as read action, generic app; Inbox row remains.

### F4 — Toolbox + Cast
- Add built-in tools (ToolCatalog, ToolLayout defaults unchanged):
  - Location → `Settings.ACTION_LOCATION_SOURCE_SETTINGS` (or `Settings.Panel` if present);
  - Airplane mode → `Settings.Panel.ACTION_AIRPLANE_MODE`? (verify availability) / settings;
  - Hotspot → `Settings.ACTION_TETHER_SETTINGS` / Wi-Fi hotspot settings;
  - Cast → see below;
  - Data Saver, Auto-rotate, Battery Saver (open settings/panel, best effort);
  - keep existing BT/NFC/Wi-Fi/volume/ringer/DND/QS/shade, add missing "Bluetooth settings"
    long-press or separate item if needed.
- Cast support:
  - Use `androidx.mediarouter` (`MediaRouter` + `MediaRouteSelector`) to observe selected
    routes and available routes; show a cast card/glimpse when a remote route is selected
    (name, "Casting", actions: open cast settings / disconnect if allowed) and a Toolbox
    "Cast" panel listing discovered routes and opening the system cast settings
    (`Settings.ACTION_CAST_SETTINGS`, `MediaRouter` route selector).
  - If Google Cast routes are not exposed without Play-services Cast SDK, document that and
    still support system MediaRouter routes + Cast settings; verify on device with a TV.
  - Acceptance: unit tests for route state formatting; manual: start casting, island shows
    state; Toolbox Cast opens list/settings.

### F5 — System Monitor tool
- New `core/sysmon/SystemMonitor` + island panel (`SYS_ID`) opened from Toolbox tool "System
  Monitor" (and a Settings/Island tab entry if consistent):
  - CPU: sample `/proc/stat` deltas; if unreadable, show per-app/own fallback and explain
    restriction; never crash; no root.
  - RAM: `ActivityManager.MemoryInfo` (used/total/available), own app memory.
  - Running apps: `UsageStatsManager.queryEvents` with user-granted PACKAGE_USAGE_STATS (link
    to Usage Access settings) + foreground app; fallback to `getRunningAppProcesses` (own) and
    Accessibility foreground; show clear "grant Usage Access" hint.
  - Battery: level, charging state, temperature, voltage, current (mA, charge/discharge) via
    `BatteryManager`/sticky intent, health; show rate sign.
  - Refresh 1 s while panel open; pause when not visible; 1 Hz ticker integrated with overlay;
    panel rows: CPU %, RAM used/total, Battery %, current (charging/discharging), temp, running
    apps list.
  - "Instantly" = live updates while open; tile also could show in Island tab. Tests for
    formatting/delta math.

### F7/F8 — Search & AI engines + Gemini
- Add tools (Toolbox catalog, category "Search" / "AI"), each launches installed app or safe
  HTTPS URL, with fallback:
  - Google Search (`ACTION_WEB_SEARCH` / `https://www.google.com/search?q=`), plus a text-input
    "Search…" tool if it fits the existing input pattern;
  - ChatGPT (`com.openai.chatgpt` / `https://chatgpt.com`), Gemini (`com.google.android.apps.bard`
    / `https://gemini.google.com`), Perplexity, Claude, DeepSeek, Qwen, Kimi, Doubao, Ernie —
    detect installed package via PackageManager, else open web URL; add query if the provider
    supports a URL parameter (e.g., Google, ChatGPT `?q=`), otherwise launch app.
  - Keep all existing AI Engine integration. No API keys, no background network calls.
- Gemini overlay request: an ordinary Android app cannot embed Gemini's system assistant
  overlay/bottom sheet inside its own accessibility overlay; that UI is owned by Google Play
  services/AICore and only the system may host it. Implement: one-tap Gemini tool (app or web),
  optional "Gemini Live" quick action, and clearly explain the platform limitation in the final
  report. Do not fake a Gemini bubble. (If the user only wants the Gemini app to be reachable
  from the island, that is delivered via the tool.)

## 4. Single-APK merge tasks (M1–M16)

| ID | Task | Notes / acceptance |
|---|---|---|
| M1 | Convert 9 official modules from `com.android.application` to `com.android.library` in their own `build.gradle.kts`; remove applicationId/signing/buildTypes; keep namespace, dependencies, test config, native ABI filters | `./gradlew :app:assembleDebug` produces only app APK; module APKs no longer produced |
| M2 | Module manifests: strip `<application>` attrs, remove `.Launcher` aliases and module launcher icons; add `android:process=":module"` on every component of that module; set internal components `exported=false` (keep Automation `CommandReceiver` exported+key; keep providers/read as needed); keep module permissions (merged into app) | merged manifest has one app, no duplicate authorities, components in expected processes |
| M3 | App manifest: add merged permissions + runtime permission requests (camera, mic, notifications, calendar, location, bluetooth scan/connect, install packages, FGS types, boot); add `android:name=".IslandApp"`; keep existing services/permissions; add earbuds/guard permissions | manifest merger clean; permissions appear; runtime flows in onboarding/settings |
| M4 | Application consolidation: `IslandApp : Application`; move AI init (`Diag.init`, crashed-load check, `LlmEngine.restartProcess`) to run only in `:ai`; remove `AiEngineApp`/`SpeechApp` from manifests; ensure no duplicate Application | AI crash recovery kills only `:ai`; other processes start cleanly |
| M5 | Resources: remove module launcher assets; rename differing shared drawables per module (`ic_bell`, `ic_bolt`, `ic_close`, `ic_moon`, `ic_play`, `ic_timer`, `ic_wifi`; `ic_check` fillType harmless) and update references; verify shared `hig_*`/`Theme.Module` identical; resolve any duplicate-resource build errors; keep module UI pixel-identical | no resource merge error; module screens unchanged |
| M6 | ModuleRegistry: built-in discovery + `ModuleInfo.builtIn`; built-ins auto-approved/enabled, trust SAME_DEVELOPER, logical package ids retained (`com.ajit.dynamicisland.module.<x>`), component resolution uses `app.packageName` for built-ins, `Conn.uid = Process.myUid()`, `tellModule` works for built-ins, `autoEnable` silent for built-ins, `openModule/openSettings/openModuleActivity` handle built-ins; third-party module flow unchanged | Modules tab lists built-ins as installed/enabled without external apps; turning a built-in off stops its service; external modules still work |
| M7 | SDK engine discovery: `AiClient`/`SpeechClient` prefer an in-app engine (`ACTION_AI_ENGINE` / `ACTION_SPEECH_ENGINE` in own package) and fall back to external module package; `isInstalled/isTrusted/openEngineApp` aware of built-in; `HostVerifier.isTrustedCaller` allows own UID; add tests | AI/speech work from voice/host with no separate app; external modules still supported |
| M8 | Cross-module fixes: `ModuleRegistry.sendAction`/conn map, automation example/instructions (component now in main app), updater release tooling (only app APK in `update.json`), `PendingFile`, `Repo.pending`, `Catalog`/Get more filter built-ins, `ModuleUpdates` skip built-ins, updater self-update path, catalog/docs empty of built-in modules | updater self-updates main app; no "install module" prompts for built-ins |
| M9 | Storage/prefs migration: rename `usage` collision (e.g. `ai_usage`, `speech_usage`); namespace AI/Speech model dirs if needed (`models/ai`, `models/speech`); shared MediaStore paths unaffected; document that old separate module data is not imported | unit/static checks; no cross-process prefs collisions |
| M10 | Build config: app dependencies on module projects + camera/zxing/onnx/moonshine/litertlm/mlkit + mediarouter; ABI filters (arm64-v8a for native libs; decide 32-bit story); packaging legacy JNI; ProGuard rules for modules/TTS/MLKit; R8 keep rules; versionName bump (e.g. 3.0.0) and versionCode; update `jitpack.yml` if needed | release APK builds, size reported; no runtime class-not-found |
| M11 | Tests: move/keep module tests (they run as library tests); fix tests that assume own package/application; add tests for built-ins/engine discovery/features/bugs; keep screenshot tests paths; ensure `./gradlew testDebugUnitTest` runs app + modules | all unit tests pass; screenshot verify where feasible |
| M12 | Build scripts/CI: settings.gradle stays; root build; CI builds app only (or libraries), no module APK artifacts; update `tools/check_release.py`, `collect_release.py`, `gen_catalog.py`, `gen_docs.py`, `build_site.py` to the new layout | CI scripts pass once Python available |
| M13 | Docs/claims: README, docs/features.json (regenerate), website pages, PRIVACY, SECURITY, AGENTS, CHANGELOG, ROADMAP, screenshots, onboarding/settings strings: single APK, built-in features, internet disclosure, new tools/features, limitations | generated docs up to date; no false "no internet" claim |
| M14 | Runtime permission UX: camera (Scanner), record audio/notifications (Voice), calendar, location (Weather), Bluetooth scan/connect (earbuds), install packages (Updater), notification runtime request; central helper / onboarding; don't break existing onboarding | first-use prompts reachable and justified |
| M15 | `templates/module-template` + docs/modules/AGENT_GUIDE + SDK docs: still valid for third-party modules; adjust any assumptions about official modules being separate; keep green | docs build; template unchanged/compiles if possible |
| M16 | Verification (after tools): build debug + release, unit tests, lint, install on device, smoke every module + feature + bug regression; measure APK size/startup; fix stragglers | verification matrix signed off |

## 5. Platform limitations (will be stated in UI/docs/report; not simulated)

1. **Ultra Battery Saver vs accessibility** — apps cannot prevent the OS/OEM from disabling an
   accessibility service; we add watchdog + one-tap re-enable notification + guidance.
2. **AirPods/Xiaomi battery** — no public Android API; AirPods use the undocumented Apple
   Continuity BLE advertisement (implemented as a best-effort parser in `AirPodsBle`, using the
   community-documented layout; values outside sane ranges show as unknown), Xiaomi models vary
   (some expose GATT Battery Service / Android's hidden battery level, some not). We implement
   best-effort parsers/GATT and display only what the device reports; no fake values. In-call
   state comes from AudioManager, which is public.
3. **Gemini in the island** — Google's Gemini overlay is a system/assistant surface; a normal
   app cannot host or merge it into its own overlay. We provide launch/web tools; no fake UI.
4. **Generic Mark as Read** — Android exposes no cross-app read API. We either fire the app's
   own "Mark as read" notification action (when present) or dismiss the notification
   (`cancelNotification`); apps may or may not mark their own conversation read. Inbox entry is
   always marked read and kept.
5. **System Monitor limits** — `/proc/stat` and other-process CPU may be restricted by newer
   Android/OEM SELinux; running apps need Usage Access. Show fallback + permission hint.
6. **Data migration** — settings/recordings of previously installed separate module APKs cannot
   be read by the merged app (Android app sandbox); users keep the old apps or reconfigure.
7. **Third-party module SDK** — remains supported; official modules are no longer distributed
   as separate APKs (release manifest/catalog updated).

## 6. Build tool requirements (for the user to provide)

See `docs/plans/build-tools.md` (generated separately) for exact list/commands. Summary:
JDK 17 (present), Android SDK `platforms;android-35` (missing), build-tools 35.0.0 (present),
Gradle 8.11.1 (cached), network/offline cache for uncached Gradle dependencies.

## 7. Execution order

1. P0: branch/plan/tool list (this doc) — done.
2. P1: fix B01–B40 in parallel batches; add/adjust tests.
3. P3 (architecture) can start before P1 finishes where files are disjoint (build files,
   manifests, app manifest/Application/resources/registry/SDK); keep module source bug fixes
   separate from ModuleRegistry/SDK edits by ownership.
4. P2 features on top of the merged architecture (so one UI/build).
5. P4 verification once the user supplies tools; fix compile/test issues; iterate.
6. P5 final report + docs/screenshots + review.

Definition of done: one installable APK; all modules/features work without separate apps; all
B items fixed + tested; current UI and Inbox history intact; docs/CI consistent; build/tests
green (when tools exist); limitations explicitly reported.
