package com.ajit.dynamicisland.core.sysmon

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Process
import android.os.SystemClock
import android.text.format.Formatter
import com.ajit.dynamicisland.core.IslandDebug
import java.io.File
import kotlin.math.abs

/**
 * Live device monitor for the "System Monitor" island tool: CPU, RAM, battery level/current/temperature
 * and recently used apps. Best effort: Android restricts some signals, so fields can be null and the
 * panel explains what to grant (Usage Access) instead of inventing numbers.
 *
 * CPU: deltas of /proc/stat between two samples (1 s apart while the panel is open). If an OEM hides
 * /proc/stat it shows "Unavailable" rather than a fake value.
 * Running apps: UsageStatsManager (needs Usage Access) + the foreground app the accessibility service
 * reports; without access it lists only that foreground app and offers a shortcut to Usage Access.
 */
object SystemMonitor {
    data class Snapshot(
        val cpuPercent: Float?,
        val ramUsed: Long,
        val ramTotal: Long,
        val batteryPercent: Int?,
        val charging: Boolean,
        /** Positive while charging, negative while discharging (mA); null when the device doesn't report it. */
        val currentMa: Int?,
        val tempC: Float?,
        val health: String?,
        val runningApps: List<String>,
        val foreground: String?,
        val usageAccess: Boolean,
    )

    private var lastCpuTotal = 0L
    private var lastCpuIdle = 0L
    private var haveCpuSample = false

    @Synchronized
    fun sample(ctx: Context): Snapshot {
        val am = ctx.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mem)
        val total = mem.totalMem.coerceAtLeast(0L)
        val avail = mem.availMem.coerceAtLeast(0L)
        val used = (total - avail).coerceAtLeast(0L)

        val bat = battery(ctx)
        val access = hasUsageAccess(ctx)
        val fg = IslandDebug.foreground?.takeIf { it.isNotBlank() && it != "-" }
        val apps = runningApps(ctx, access, fg)

        return Snapshot(
            cpuPercent = cpu(),
            ramUsed = used,
            ramTotal = total,
            batteryPercent = bat.level,
            charging = bat.charging,
            currentMa = bat.currentMa,
            tempC = bat.tempC,
            health = bat.health,
            runningApps = apps,
            foreground = fg?.let { label(ctx, it) },
            usageAccess = access,
        )
    }

    /** Tests only. */
    @Synchronized
    fun resetForTest() { haveCpuSample = false; lastCpuTotal = 0; lastCpuIdle = 0 }

    // ------------------------------------------------------------------ CPU

    private fun cpu(): Float? {
        return try {
            val line = File("/proc/stat").bufferedReader().use { it.readLine() } ?: return null
            val nums = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (nums.size < 4) return null
            // user, nice, system, idle, iowait, irq, softirq, steal (guest time is already in user/nice)
            val idle = nums.getOrElse(3) { 0L } + nums.getOrElse(4) { 0L }
            val total = nums.take(8).sum()
            if (!haveCpuSample) {
                haveCpuSample = true; lastCpuTotal = total; lastCpuIdle = idle
                return null
            }
            val dt = total - lastCpuTotal
            val di = idle - lastCpuIdle
            lastCpuTotal = total; lastCpuIdle = idle
            if (dt <= 0) null else ((dt - di).toFloat() * 100f / dt).coerceIn(0f, 100f)
        } catch (_: Exception) {
            null
        }
    }

    // ------------------------------------------------------------------ battery

    private class Bat(val level: Int?, val charging: Boolean, val currentMa: Int?, val tempC: Float?, val health: String?)

    private fun battery(ctx: Context): Bat {
        val i = try { ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) } catch (_: Exception) { null }
        val level = i?.let { b ->
            val lv = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (lv < 0 || scale <= 0) null else (lv * 100 / scale).coerceIn(0, 100)
        }
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val temp = i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE }?.let { it / 10f }
        val health = when (i?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> null
        }
        val bm = ctx.getSystemService(BatteryManager::class.java)
        val raw = try { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) } catch (_: Exception) { null }
        // Some devices report the sign inverted; normalise to "positive = charging" using the status.
        val ma = raw?.takeIf { it != Int.MIN_VALUE && it != 0 }?.let { ua ->
            val a = abs(ua) / 1000
            if (charging) a else -a
        }
        return Bat(level, charging, ma, temp, health)
    }

    // ------------------------------------------------------------------ running apps

    private fun hasUsageAccess(ctx: Context): Boolean {
        return try {
            val ops = ctx.getSystemService(AppOpsManager::class.java) ?: return false
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) { false }
    }

    private fun runningApps(ctx: Context, access: Boolean, foregroundPkg: String?): List<String> {
        val out = LinkedHashMap<String, String>()
        foregroundPkg?.let { out[it] = label(ctx, it) }
        if (access) {
            try {
                val usm = ctx.getSystemService(UsageStatsManager::class.java)
                val now = System.currentTimeMillis()
                val stats = usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 15 * 60_000L, now).orEmpty()
                    .filter { it.lastTimeUsed >= now - 15 * 60_000L }
                    .sortedByDescending { it.lastTimeUsed }
                for (s in stats) {
                    if (out.size >= 6) break
                    if (s.packageName in out) continue
                    // Apps that can't be opened from the launcher are mostly system services; skip them.
                    if (ctx.packageManager.getLaunchIntentForPackage(s.packageName) == null && s.packageName != foregroundPkg) continue
                    out[s.packageName] = label(ctx, s.packageName)
                }
            } catch (_: Exception) {}
        }
        return out.values.toList().take(6)
    }

    private fun label(ctx: Context, pkg: String): String = try {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) { pkg }

    fun formatBytes(ctx: Context, bytes: Long): String = Formatter.formatShortFileSize(ctx, bytes)
}
