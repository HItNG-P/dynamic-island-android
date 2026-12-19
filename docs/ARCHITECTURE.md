# How it works

```
NotificationListenerService ──► NotificationParser ─┐
MediaSessionManager ─────────► MediaTracker ────────┤
Broadcasts / Camera / Audio ─► SystemEventMonitor ──┼─► IslandRepository (StateFlow) ─► IslandOverlay
IslandTools / Demo ─────────────────────────────────┘                                  (accessibility overlay window)

Built-in features (compiled into the APK, one private process each)
  :ai  AI Engine      :voice Meeting Notes   :speech Speech Pack   :screen Screen Recorder
  :weather Weather    :scanner Scanner       :calendar Calendar     :automation Automation Bridge
  :updater Updater
    │ IslandModuleService over AIDL (same contract as third-party modules)
    └──► ModuleRegistry (cards, tools, tiles) ──► IslandRepository
```

| File | Role |
|---|---|
| `core/Model.kt` | `IslandActivity` (what to show), `Kind` (priority), `IslandAction` (buttons, inline input) |
| `core/IslandStack.kt` | Which activity is in the island, which in the circle, how many behind the "+N" badge; tap-to-cycle order (pure Kotlin, unit-tested) |
| `core/modules/BuiltIns.kt` | The official features compiled into this APK: their components, labels and permissions (since 3.0; no separate module APKs) |
| `core/modules/ModuleRegistry.kt` | Finds modules (built-in and installed), checks who signed them, binds them, and turns their cards/tools/tiles into island content |
| `core/modules/Catalog.kt` | "Get more" list: bundled copy, or the newer signed catalogue the Updater downloaded (verified with the app's own key) |
| `core/IslandRepository.kt` | Single in-process source of truth: activities, peeks, camera/mic/torch flags, auto-expiry |
| `core/NotificationParser.kt` | Classifies notifications: call (CallStyle), payment, recording, live updates, navigation, timer, progress, message (MessagingStyle + RemoteInput quick reply), generic |
| `core/MediaTracker.kt` | Follows every active `MediaSession` and publishes the one playing |
| `core/SystemEventMonitor.kt` | Battery, ringer, DND, Bluetooth + earbud battery, headset, in-call, airplane, network, hotspot, NFC, unlock, torch, camera availability, audio recording |
| `core/earbuds/` | Earbuds battery (Android battery level, Bluetooth Battery Service, AirPods) and in-call state |
| `core/cast/` | System media routes (`MediaRouter`) for the Cast card and Toolbox panel |
| `core/sysmon/` | System Monitor: CPU, RAM, battery current/temperature, running apps |
| `core/AccessibilityGuard.kt` | Periodic check that a battery saver didn't disable Accessibility; notification with one-tap re-enable |
| `service/NotificationActions.kt` | Active notification keys and `cancelNotification` for "Mark read" (uses the app's own read action when present, otherwise dismisses) |
| `core/IslandTools.kt` | Built-in timer, stopwatch, flashlight, pinned note, quick switches and search/AI shortcuts |
| `ui/IslandOverlay.kt` | The island: geometry from the real camera cutout and status-bar height, state machine (HIDDEN/IDLE/COMPACT/EXPANDED), spring animation, gestures, inline-input focus, launching apps |
| `ui/ContentBinder.kt` | Builds compact, expanded and tools content |
| `ui/Theme.kt` | Theme palettes |
| `service/IslandAccessibilityService.kt` | Hosts the overlay; tracks the foreground app via window-state events only |
| `service/IslandNotificationListener.kt` | Feeds notifications and media sessions to the parser |
| `MainActivity.kt` | Onboarding, brand-aware keep-alive help, demos, settings, Diagnostics |

## Design decisions
- **One APK, many processes.** Since 3.0 the official features are Android library modules compiled into `app/`. Each keeps its own `android:process` (`:ai`, `:voice`, `:speech`, …) for crash and memory isolation — the AI Engine can restart its process when LiteRT gets stuck without taking the island down — and talks to the host through the same AIDL/card contract as a third-party module. Built-in components are not exported; third-party modules remain separate apps.
- **Accessibility overlay** (`TYPE_ACCESSIBILITY_OVERLAY`) is the only way for a normal app to draw over the status bar and lock screen without "display over other apps". The service subscribes only to `typeWindowStateChanged` and has `canRetrieveWindowContent=false`.
- **Geometry from the system:** the camera hole comes from `Display.getCutout()`, sanity-checked against the status-bar height, because some skins pad the cutout rectangle. The resting island equals the hole. Larger shapes grow from the camera centre inside a fixed window, so the window isn't re-laid-out every frame.
- **Heuristics off by default:** some skins misreport status-bar visibility to overlays, so "hide in full screen" is opt-in and guarded.
- **Network only for enabled features:** no ads, analytics or tracking. The `INTERNET` permission (added in 3.0 with the built-in features) is used only for model downloads (AI Engine, Speech Pack, Meeting Notes), weather and geocoding (Open-Meteo), update checks/downloads (GitHub) and the signed module catalogue (project website), and only when those features are on. Everything else — notifications, media, calls, timers, tools, earbuds, Inbox — works offline.
- **Diagnostics built in:** the settings screen shows service state, the last notification and how it was classified, why the island is hidden, and the computed geometry.

## Adding a new activity type
1. Add a branch in `NotificationParser.parse()` (or publish from a monitor) that returns an `IslandActivity` with a `Kind`.
2. If it needs a new look, extend `ContentBinder.bindCompact()` / `buildExpanded()`.
3. Add a toggle in `Prefs` + `MainActivity` and a **demo** in `Demo.kt`, so it can be tested without waiting for a real event.
