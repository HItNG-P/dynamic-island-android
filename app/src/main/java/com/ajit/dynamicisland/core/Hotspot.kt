package com.ajit.dynamicisland.core

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hotspot on/off from the island.
 *
 * Android has no public, third-party API for toggling the phone's Wi-Fi hotspot:
 * `ConnectivityManager.startTethering` needs TETHER_PRIVILEGED, and `TetheringManager` only became
 * public in API 36 (`@RequiresPermission(TETHER_PRIVILEGED)`). So this tries the platform tethering
 * manager through reflection (works on builds that allow it, e.g. API 36+ with the permission) and,
 * if the system refuses, opens the **Wi-Fi hotspot settings screen** with one toast. It never fakes
 * a toggle. The hotspot card shows "Turn off" which calls [set] and falls back to the settings page.
 *
 * Settings deep link order: `com.android.settings.WIFI_TETHER_SETTINGS` (AOSP Wi-Fi hotspot page),
 * `android.settings.TETHER_SETTINGS` (Tethering & portable hotspot), `android.settings.WIFI_HOTSPOT_SETTINGS`
 * (some OEM builds), then the general Wireless settings as a last resort.
 */
object Hotspot {
    private const val TETHERING_WIFI = 0

    @Volatile var on: Boolean = false
        private set
    @Volatile var known: Boolean = false
        private set

    private val main = Handler(Looper.getMainLooper())

    /** Updated from `WIFI_AP_STATE_CHANGED` broadcasts (SystemEventMonitor). */
    fun update(state: Boolean) {
        known = true
        on = state
    }

    /** Toolbox toggle: turn off when known-on, otherwise try to turn on; settings fallback. */
    fun toggle(ctx: Context) {
        val want = !(known && on)
        set(ctx, want) { ok ->
            if (ok) {
                try { Toast.makeText(ctx.applicationContext, if (want) "Hotspot turning on…" else "Hotspot turning off…", Toast.LENGTH_SHORT).show() } catch (_: Exception) {}
            } else {
                openSettings(ctx, notify = true)
            }
        }
    }

    /**
     * Try to switch Wi-Fi hotspot on/off. [then] runs on the main thread with true only if the
     * platform accepted the request; false means "open the hotspot settings screen instead".
     */
    fun set(ctx: Context, enable: Boolean, then: (Boolean) -> Unit = {}) {
        val app = ctx.applicationContext
        if (Build.VERSION.SDK_INT < 33) { then(false); return }
        val settled = AtomicBoolean(false)
        fun finish(ok: Boolean) {
            if (settled.compareAndSet(false, true)) main.post {
                if (ok) update(enable)
                then(ok)
            }
        }
        try {
            // Some older/OEM builds still allow the classic hidden Wi-Fi AP switch; try it first.
            try {
                val wm = ctx.getSystemService(android.net.wifi.WifiManager::class.java)
                val m = android.net.wifi.WifiManager::class.java.getMethod("setWifiApEnabled",
                    android.net.wifi.WifiConfiguration::class.java, Boolean::class.javaPrimitiveType!!)
                if (m.invoke(wm, null, enable) as? Boolean == true) { finish(true); return }
            } catch (_: Throwable) {}
            val tmClass = Class.forName("android.net.TetheringManager")
            val tm = try {
                Context::class.java.getMethod("getSystemService", Class::class.java).invoke(ctx, tmClass)
            } catch (_: Throwable) { null } ?: ctx.getSystemService("tethering")
                ?: run { finish(false); return }
            val requestClass = Class.forName("android.net.TetheringManager\$TetheringRequest")
            val builderClass = Class.forName("android.net.TetheringManager\$TetheringRequest\$Builder")
            val builder = builderClass.getConstructor(Int::class.javaPrimitiveType!!).newInstance(TETHERING_WIFI)
            val request = builderClass.getMethod("build").invoke(builder)
            val executor = ContextCompat.getMainExecutor(app)

            if (enable) {
                val cbClass = Class.forName("android.net.TetheringManager\$StartTetheringCallback")
                val cb = callback(cbClass) { name ->
                    when (name) {
                        "onTetheringStarted" -> finish(true)
                        "onTetheringFailed" -> finish(false)
                    }
                }
                tmClass.getMethod("startTethering", requestClass, java.util.concurrent.Executor::class.java, cbClass)
                    .invoke(tm, request, executor, cb)
            } else {
                val cbClass = Class.forName("android.net.TetheringManager\$StopTetheringCallback")
                val cb = callback(cbClass) { name ->
                    when (name) {
                        "onStopTetheringSucceeded" -> finish(true)
                        "onStopTetheringFailed" -> finish(false)
                    }
                }
                tmClass.getMethod("stopTethering", requestClass, java.util.concurrent.Executor::class.java, cbClass)
                    .invoke(tm, request, executor, cb)
            }
            // If the platform never calls back (hidden API blocked on some builds), fall back.
            main.postDelayed({ finish(false) }, 3500)
        } catch (_: Throwable) {
            finish(false)
        }
    }

    /** Tiny Proxy so no compile-time dependency on API-36 TetheringManager is needed. */
    private fun callback(iface: Class<*>, onEvent: (String) -> Unit): Any = Proxy.newProxyInstance(
        iface.classLoader, arrayOf(iface),
        object : InvocationHandler {
            override fun invoke(proxy: Any?, method: Method, args: Array<out Any?>?): Any? = when (method.name) {
                "onTetheringStarted", "onTetheringFailed", "onStopTetheringSucceeded", "onStopTetheringFailed" -> {
                    onEvent(method.name); null
                }
                "toString" -> "HotspotCallback"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.firstOrNull()
                else -> null
            }
        }
    )

    /** Open the Wi-Fi hotspot settings page (not the general Wireless page whenever a deeper link exists). */
    fun openSettings(ctx: Context, notify: Boolean = false): Boolean {
        val app = ctx.applicationContext
        val actions = listOf(
            "com.android.settings.WIFI_TETHER_SETTINGS",
            "android.settings.TETHER_SETTINGS",
            "android.settings.WIFI_HOTSPOT_SETTINGS",
            Settings.ACTION_WIRELESS_SETTINGS,
            Settings.ACTION_SETTINGS,
        )
        val pm = app.packageManager
        for (a in actions) {
            val i = Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val matches = try { pm.resolveActivity(i, 0) != null } catch (_: Exception) { false }
            if (!matches) continue
            val ok = try {
                val pi = PendingIntent.getActivity(app, a.hashCode(), i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                if (Launcher.send(app, pi)) true else { app.startActivity(i); true }
            } catch (_: Exception) { false }
            if (ok) {
                if (notify) try { Toast.makeText(app, "Opening Wi-Fi hotspot settings", Toast.LENGTH_SHORT).show() } catch (_: Exception) {}
                return true
            }
        }
        return false
    }
}
