package com.ajit.dynamicisland.core.modules

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/**
 * Official modules that are compiled into this APK (single-APK integration). They keep their
 * original logical package ids (used for card ids, prefs and tool ids, so existing data and
 * third-party-module expectations stay stable), but their Android components live in the host
 * app's package and run in private processes (":ai", ":voice", …).
 *
 * They are always installed and enabled by default; the Modules tab can turn them off/on, but
 * cannot uninstall or update them separately. Third-party modules still come through the normal
 * PackageManager/certificate path in [ModuleRegistry.discover].
 */
object BuiltIns {
    class Spec(
        val pkg: String,
        val label: String,
        val description: String,
        val service: String,
        val mainActivity: String,
        val settingsActivity: String,
        val iconRes: Int,
        val permissions: List<String>,
    )

    private const val P = "com.ajit.dynamicisland.module"

    val ALL: List<Spec> = listOf(
        Spec(
            "$P.ai", "AI Engine",
            "An on-device language model for Meeting Notes summaries and Smart Inbox. Runs offline; the internet is only used to download a model.",
            "$P.ai.AiModule", "$P.ai.MainActivity", "$P.ai.MainActivity",
            com.ajit.dynamicisland.module.ai.R.mipmap.ic_launcher_ai,
            listOf("android.permission.INTERNET", "android.permission.POST_NOTIFICATIONS"),
        ),
        Spec(
            "$P.automation", "Automation Bridge",
            "Lets Tasker, MacroDroid, Automate or any app with your secret key show cards in the island, and adds two tools that trigger your automations.",
            "$P.automation.AutomationModule", "$P.automation.SettingsActivity", "$P.automation.SettingsActivity",
            com.ajit.dynamicisland.module.automation.R.mipmap.ic_launcher_automation,
            emptyList(),
        ),
        Spec(
            "$P.calendar", "Calendar",
            "Counts down to your next meeting, pops up a few minutes before with a one-tap Join for Google Meet, Zoom, Teams and Webex links, and shows progress while the meeting runs.",
            "$P.calendar.CalendarModule", "$P.calendar.SettingsActivity", "$P.calendar.SettingsActivity",
            com.ajit.dynamicisland.module.calendar.R.mipmap.ic_launcher_calendar,
            listOf("android.permission.READ_CALENDAR"),
        ),
        Spec(
            "$P.scanner", "Scanner",
            "Scan QR codes and barcodes from the island: open links, join Wi-Fi, pay with UPI, add contacts. Scan documents into a straightened PDF. Everything is read on your phone.",
            "$P.scanner.ScannerModule", "$P.scanner.MainActivity", "$P.scanner.MainActivity",
            com.ajit.dynamicisland.module.scanner.R.mipmap.ic_launcher_scanner,
            listOf("android.permission.CAMERA"),
        ),
        Spec(
            "$P.screen", "Screen Recorder",
            "Record your screen from the island: a 3-2-1 countdown, a red REC timer with Pause and Stop, sound from the microphone, the phone or both, and Play or Share when it's saved. Videos stay on your phone in Movies › Dynamic Island.",
            "$P.screen.ScreenModule", "$P.screen.MainActivity", "$P.screen.MainActivity",
            com.ajit.dynamicisland.module.screen.R.mipmap.ic_launcher_screen,
            listOf("android.permission.RECORD_AUDIO", "android.permission.POST_NOTIFICATIONS"),
        ),
        Spec(
            "$P.speech", "Speech Pack",
            "Hindi and Hinglish speech-to-text on your phone for Meeting Notes, on phones whose Android has no offline Hindi. Uses Meta's Omnilingual ASR; audio and text never leave the phone.",
            "$P.speech.SpeechModule", "$P.speech.MainActivity", "$P.speech.MainActivity",
            com.ajit.dynamicisland.module.speech.R.mipmap.ic_launcher_speech,
            listOf("android.permission.INTERNET", "android.permission.POST_NOTIFICATIONS"),
        ),
        Spec(
            "$P.updater", "Updater",
            "Keeps Dynamic Island up to date from GitHub Releases. Checks once a day, tells you what's new, and installs only when you confirm.",
            "$P.updater.UpdaterModule", "$P.updater.MainActivity", "$P.updater.MainActivity",
            com.ajit.dynamicisland.module.updater.R.mipmap.ic_launcher_updater,
            listOf("android.permission.INTERNET", "android.permission.REQUEST_INSTALL_PACKAGES", "android.permission.POST_NOTIFICATIONS"),
        ),
        Spec(
            "$P.voice", "Meeting Notes",
            "Record meetings from the island, or import audio, and get an on-device transcript in English, Hindi or Hinglish, then AI notes (summary, decisions, action items). Audio, transcripts and notes stay on your phone.",
            "$P.voice.VoiceModule", "$P.voice.MainActivity", "$P.voice.MainActivity",
            com.ajit.dynamicisland.module.voice.R.mipmap.ic_launcher_voice,
            listOf("android.permission.RECORD_AUDIO", "android.permission.POST_NOTIFICATIONS", "android.permission.INTERNET"),
        ),
        Spec(
            "$P.weather", "Weather",
            "The weather and India's air quality index (CPCB scale) in your island: a tile, an optional always-on temperature, and alerts before rain and when the air turns poor. Data from Open-Meteo.",
            "$P.weather.WeatherModule", "$P.weather.MainActivity", "$P.weather.MainActivity",
            com.ajit.dynamicisland.module.weather.R.mipmap.ic_launcher_weather,
            listOf("android.permission.ACCESS_COARSE_LOCATION", "android.permission.INTERNET", "android.permission.POST_NOTIFICATIONS"),
        ),
    )

    val packages: Set<String> = ALL.map { it.pkg }.toSet()

    fun isBuiltIn(pkg: String): Boolean = pkg in packages

    fun spec(pkg: String): Spec? = ALL.firstOrNull { it.pkg == pkg }

    /** Component for a class that belongs to a built-in module (its package is the host app). */
    fun componentFor(app: Context, pkg: String, cls: String): ComponentName {
        val fq = if (cls.startsWith(".")) pkg + cls else cls
        return ComponentName(if (isBuiltIn(pkg)) app.packageName else pkg, fq)
    }

    fun permissions(ctx: Context, spec: Spec): List<Pair<String, Boolean>> {
        val pm = ctx.packageManager
        return spec.permissions.map { name ->
            val label = try { pm.getPermissionInfo(name, 0).loadLabel(pm).toString() } catch (_: Exception) { name.substringAfterLast('.') }
            label to (ContextCompat.checkSelfPermission(ctx, name) == PackageManager.PERMISSION_GRANTED)
        }
    }
}
