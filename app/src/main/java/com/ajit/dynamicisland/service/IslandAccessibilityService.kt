package com.ajit.dynamicisland.service

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.content.res.Configuration
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.ajit.dynamicisland.core.IslandRepository
import com.ajit.dynamicisland.core.IslandTools
import com.ajit.dynamicisland.core.Prefs
import com.ajit.dynamicisland.core.SystemEventMonitor
import com.ajit.dynamicisland.ui.IslandOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Hosts the island window. An accessibility overlay is the only way for a normal app to draw
 * on top of the status bar / lock screen and to know which app is in the foreground.
 * We only listen to window-state changes; no screen content is read.
 */
class IslandAccessibilityService : AccessibilityService() {

    private lateinit var prefs: Prefs
    private var overlay: IslandOverlay? = null
    private var monitor: SystemEventMonitor? = null
    private var earbuds: com.ajit.dynamicisland.core.earbuds.EarbudsMonitor? = null
    private var scope: CoroutineScope? = null
    private val ignoredPackages = mutableSetOf("com.android.systemui")

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            Prefs.ISLAND_ON -> applyOnOff()
            Prefs.NOTE -> {}
            Prefs.EARBUDS -> { earbuds?.refresh(); overlay?.onSettingsChanged() }
            else -> overlay?.onSettingsChanged()
        }
    }

    /** The master switch: remove the island window when off, put it back when on. The service keeps running so this is instant. */
    private fun applyOnOff() {
        if (prefs.islandOn) {
            if (overlay == null) overlay = IslandOverlay(this, prefs) { performGlobalAction(it) }.also { it.attach() }
        } else {
            overlay?.detach(); overlay = null
        }
        IslandToggleTile.refresh(this)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        running = true
        prefs = Prefs(this)
        // The service is back: clear any "was turned off by battery saver" notice and keep the watchdog scheduled.
        com.ajit.dynamicisland.core.AccessibilityGuard.cancelNotification(this)
        com.ajit.dynamicisland.core.AccessibilityGuard.schedule(this)
        try {
            getSystemService(InputMethodManager::class.java)?.inputMethodList?.forEach { ignoredPackages += it.packageName }
        } catch (_: Exception) {}

        if (prefs.islandOn) overlay = IslandOverlay(this, prefs) { performGlobalAction(it) }.also { it.attach() }
        IslandToggleTile.refresh(this)
        monitor = SystemEventMonitor(this, prefs).also { it.start() }
        // Earbuds (AirPods / Xiaomi / generic Bluetooth audio): battery card + in-call card.
        earbuds = com.ajit.dynamicisland.core.earbuds.EarbudsMonitor(this, prefs).also { it.start() }
        IslandTools.restore(this)
        com.ajit.dynamicisland.core.modules.ModuleRegistry.start(this)
        // Cast status card + route list for the Cast tool (system MediaRouter; best effort).
        com.ajit.dynamicisland.core.cast.CastMonitor.start(this) { overlay?.refresh() }

        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
            s.launch { IslandRepository.activities.collect { overlay?.refresh() } }
            s.launch { IslandRepository.peeks.collect { overlay?.onPeek(it) } }
            s.launch { com.ajit.dynamicisland.core.inbox.InboxStore.version.collect { overlay?.onInboxChanged() } }
            s.launch { com.ajit.dynamicisland.core.modules.ModuleRegistry.tools.collect { overlay?.onSettingsChanged() } }
            s.launch {
                combine(IslandRepository.cameraInUse, IslandRepository.micInUse, IslandRepository.torchOn) { a, b, c -> Triple(a, b, c) }
                    .collect { overlay?.refresh() }
            }
        }
        prefs.sp.registerOnSharedPreferenceChangeListener(prefListener)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in ignoredPackages) return
        overlay?.setForeground(pkg)
    }

    override fun onInterrupt() {}

    /** Best effort: if the system/battery saver unbound us while Accessibility is now off, offer one-tap return. */
    override fun onUnbind(intent: android.content.Intent?): Boolean {
        com.ajit.dynamicisland.core.AccessibilityGuard.onServiceStopped(this)
        return super.onUnbind(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlay?.onSettingsChanged()
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        running = false
        try { prefs.sp.unregisterOnSharedPreferenceChangeListener(prefListener) } catch (_: Exception) {}
        scope?.cancel(); scope = null
        com.ajit.dynamicisland.core.cast.CastMonitor.stop()
        com.ajit.dynamicisland.core.modules.ModuleRegistry.stop()
        earbuds?.stop(); earbuds = null
        monitor?.stop(); monitor = null
        overlay?.detach(); overlay = null
        com.ajit.dynamicisland.core.AccessibilityGuard.onServiceStopped(this)
    }

    companion object {
        @Volatile var running = false
            private set
    }
}
