# Build tools / environment checklist

Checked on 2026-12-18 on the Windows machine (`C:\Users\HITMAN\Documents\dynamic-island-android`).
No build was run (per instruction: tools are supplied later). This is exactly what is present and
what is still needed.

## Present on this machine

| Requirement | Status / location |
|---|---|
| JDK 17 (required by AGP 8.7.3 / Gradle 8.11.1; config targets Java 17) | **Installed**: `C:\Program Files\Microsoft\jdk-17.0.20.1+1` (verify with `...\bin\java.exe -version`). Do **not** use the default `java` on PATH (it is JDK 8) or Android Studio's JBR (JDK 25). |
| Android SDK root | `C:\Users\HITMAN\AppData\Local\Android\Sdk` (`ANDROID_HOME` is currently **not** set; `local.properties` can point to it) |
| Android SDK Platform-Tools | present |
| Android SDK cmdline-tools | `cmdline-tools\latest` present (`sdkmanager.bat` available) |
| Android SDK Build-Tools | `35.0.0` and `36.0.0` present (project needs 35.0.0) |
| Android SDK platforms | `android-36`, `android-37.0`, `android-37.1` present |
| Gradle wrapper distribution | `gradle-8.11.1-bin` is already in `%USERPROFILE%\.gradle\wrapper\dists` |
| Kotlin Gradle plugin | `2.4.21` is already in the Gradle cache |
| JDK 21 (alternative) | `C:\Program Files\Microsoft\jbr-21.0.11` (Gradle 8.11.1 supports it; JDK 17 is the tested target) |

## Needed (please install / provide)

1. **Android SDK Platform 35** (`platforms;android-35`) — project has `compileSdk = 35`; only
   API 36/37 are installed. Install via Android Studio → SDK Manager → *Android 15 (API 35)*, or:
   ```powershell
   $sdk = "$env:LOCALAPPDATA\Android\Sdk"
   & "$sdk\cmdline-tools\latest\bin\sdkmanager.bat" "platforms;android-35"
   ```
   (Accept licenses if asked.)

2. **Network access to Google Maven + Maven Central for the first Gradle sync** — several
   artifacts are not in the local Gradle cache, including:
   - `com.android.tools.build:gradle:8.7.3` (AGP; cached versions are 8.9.2 / 9.x — alternatively
     we can bump AGP to 8.9.2 to use the cache, but 8.7.3 is what the repo pins)
   - `com.google.ai.edge.litertlm:litertlm-android:0.18.1` (AI Engine native runtime)
   - `ai.moonshine:moonshine-voice:0.1.5` (Meeting Notes)
   - `com.microsoft.onnxruntime:onnxruntime-android:1.29.0` (Speech Pack)
   - `com.google.mlkit:genai-prompt:1.0.0-beta5` (Gemini Nano)
   - `com.google.android.material:material:1.12.0`, `androidx.appcompat:appcompat:1.7.0`,
     `androidx.core:core-ktx:1.13.1`, `androidx.recyclerview:recyclerview:1.3.2`,
     `androidx.lifecycle:lifecycle-runtime-ktx:2.8.6`, `androidx.camera:*:1.4.2` (some cached),
     `com.google.zxing:core:3.5.3`, `androidx.mediarouter:mediarouter` (new, for Cast support),
     `org.json:json:20260719`, `org.robolectric:robolectric:4.17`,
     `io.github.takahirom.roborazzi:roborazzi:1.77.0`, `androidx.test:core-ktx:1.6.1`,
     `androidx.test.ext:junit:1.2.1`, `junit:junit:4.13.2`.
   - Easiest: let the first `./gradlew` run online (or run it once with internet to populate
     `%USERPROFILE%\.gradle\caches`, after which `--offline` works).
   - If downloads must be done manually, the equivalent of "sync dependencies" is:
     `./gradlew :app:dependencies --configuration debugRuntimeClasspath` (with network).

3. Nothing else is strictly required for building/testing. For runtime smoke tests: an Android
   12+ arm64 device with USB debugging (or an emulator with API 35/36 images, which would be an
   extra SDK download).

## Commands once installed

```powershell
# One-time local config (already created, git-ignored)
# local.properties:
#   sdk.dir=C\:\\Users\\HITMAN\\AppData\\Local\\Android\\Sdk

$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.20.1+1"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

# Build + tests + lint (CI equivalent; app + library modules)
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug --no-daemon

# Release APK (single APK for the merged app; add keystore.properties first)
.\gradlew.bat :app:assembleRelease --no-daemon

# Screenshots (optional)
.\gradlew.bat :app:testDebugUnitTest -Pscreenshots=record --no-daemon
```

## Notes

- `local.properties` (git-ignored) is created with `sdk.dir` pointing at the existing SDK; adjust
  if the SDK moves.
- The build may need a few GB of free disk space for Gradle caches, native AARs and build outputs.
- After merging the modules into `:app`, only `:app` produces an APK; module APKs from
  `modules/*/build/outputs/apk` will no longer be generated.
- Native libraries (`litertlm`, `moonshine`, `onnxruntime`, `mlkit`) are arm64-v8a; the merged
  APK will carry arm64-v8a only unless 32-bit builds are added explicitly. Emulator testing would
  need an arm64 image or a separate x86_64 build decision (not planned).
