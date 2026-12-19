package com.ajit.dynamicisland.core

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast

/**
 * Normal Battery Saver only — never the OEM "Ultra / extreme / maximum" saver.
 *
 * Why this class exists: low-battery notifications from some skins (e.g. HyperOS) expose a
 * "Battery Saver" button whose PendingIntent actually turns on Ultra Battery Saver. Because the
 * island forwards notification actions, tapping that button in Dynamic Island enabled Ultra saver.
 * The notification listener now replaces that action with [enableNormal], which:
 *
 *  1. tries the platform's power-save call only if the system lets this app use it (normally only
 *     system/privileged apps can; the call is guarded and simply falls through),
 *  2. otherwise opens the **standard Battery Saver settings screen**
 *     (`Settings.ACTION_BATTERY_SAVER_SETTINGS`), where the normal switch lives. It never sends the
 *     OEM action / voice-control intent and never touches Ultra saver.
 *
 * Android does not give ordinary apps a public API to switch normal Battery Saver on directly, so
 * on most phones the user flips the normal switch that the screen opens. A short message says so.
 */
object BatterySaver {
    const val ACTION_ID = "__battery_saver"

    private val NORMAL_ACTION = Regex(
        "(?i)^\\s*(turn on\\s+)?(the\\s+)?battery saver(\\s+mode)?\\s*$|^\\s*(turn on\\s+)?battery save(\\s+mode)?\\s*$|^\\s*enable battery saver\\s*$|^\\s*power saving(\\s+mode)?\\s*$"
    )
    private val ULTRA = Regex("(?i)\\b(ultra|extreme|super|maximum|max|turbo)\\b")
    private val LOW_WORDS = Regex("(?i)\\b(low battery|battery (level )?(is )?(low|critically low|empty)|low on battery|charge your (phone|device)|battery low)\\b")
    private val PERCENT = Regex("\\b\\d{1,3}\\s?%")
    private val SYSTEM_PREFIXES = listOf(
        "com.miui.", "com.xiaomi.", "com.samsung.", "com.sec.android.", "com.oneplus.", "com.oplus.", "com.coloros.", "com.oppo.",
        "com.vivo.", "com.bbk.", "com.huawei.", "com.honor.", "com.android.", "com.google.android.apps.turbo",
        "com.motorola.", "com.transsion.", "com.realme.", "com.asus.", "com.lenovo.", "com.zte.",
        "com.nothing.", "com.meizu.", "com.mediatek.", "com.sony.", "com.nokia.", "com.htc.", "com.lge.",
        "com.tcl.", "com.infinix.", "com.tecno.", "com.itel.",
    )

    /** Phones' own power/system packages: their "Battery Saver" action is the OEM's, not an app's. */
    fun isSystemPackage(pkg: String): Boolean = pkg == "android" || SYSTEM_PREFIXES.any { pkg.startsWith(it) }

    /** Is this notification a low-battery notice (so its "Battery saver" action is OEM-owned)? */
    fun isLowBatteryNotification(pkg: String, title: CharSequence?, text: CharSequence?): Boolean {
        val all = "${title?.toString().orEmpty()} ${text?.toString().orEmpty()}".trim()
        if (all.isEmpty()) return false
        if (!isSystemPackage(pkg)) return false
        val lower = all.lowercase()
        return LOW_WORDS.containsMatchIn(lower) ||
            (lower.contains("battery") && (PERCENT.containsMatchIn(lower) || lower.contains("remaining") || lower.contains("charge")))
    }

    /** A normal "Battery saver" action label (explicitly not "Ultra / extreme / maximum" saver). */
    fun isNormalBatterySaverAction(title: String): Boolean =
        !ULTRA.containsMatchIn(title) && NORMAL_ACTION.matches(title.trim())

    /**
     * Enable normal Battery Saver. Returns true only when the platform accepted a direct toggle;
     * otherwise the normal Battery Saver screen is opened and false is returned.
     */
    fun enableNormal(ctx: Context): Boolean {
        val app = ctx.applicationContext
        val pm = try { app.getSystemService(PowerManager::class.java) } catch (_: Exception) { null }
        if (pm?.isPowerSaveMode == true) return true
        // Private platform call; only system/privileged callers are allowed, so this usually throws
        // and we fall through (never use it for Ultra — there is no Ultra API here).
        try {
            val m = PowerManager::class.java.getMethod("setPowerSaveModeEnabled", Boolean::class.javaPrimitiveType!!)
            if (m.invoke(pm, true) as? Boolean == true) return true
        } catch (_: Throwable) {}
        val opened = openNormalSettings(app)
        if (opened) {
            try { Toast.makeText(app, "Turn on normal Battery Saver (Ultra saver stays off)", Toast.LENGTH_LONG).show() } catch (_: Exception) {}
        }
        return false
    }

    /** Open the standard Battery Saver screen; falls back to main Settings. */
    fun openNormalSettings(ctx: Context): Boolean {
        val actions = listOf(
            Settings.ACTION_BATTERY_SAVER_SETTINGS,
            Settings.ACTION_SETTINGS,
        )
        for (a in actions) if (start(ctx, Intent(a))) return true
        return false
    }

    private fun start(ctx: Context, intent: Intent): Boolean {
        val app = ctx.applicationContext
        val i = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            val pi = PendingIntent.getActivity(app, i.toUri(0).hashCode() + 7, i,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            if (Launcher.send(app, pi)) true else { app.startActivity(i); true }
        } catch (_: Exception) { false }
    }
}
