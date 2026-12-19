package com.ajit.dynamicisland

import android.app.Application
import android.os.Handler
import android.os.Looper
import com.ajit.dynamicisland.module.ai.Diag
import com.ajit.dynamicisland.module.ai.LlmEngine

/**
 * One Application for the single-APK app.
 *
 * Built-in modules run in private processes (":ai", ":voice", …) inside this same APK. The AI
 * Engine still needs its own startup work (diagnostics directory, crashed-load cleanup and the
 * "restart me" hook used when LiteRT gets stuck) and that must only run in the ":ai" process —
 * killing the process there must never take the island down with it.
 */
class IslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val process = currentProcessName()
        if (process.endsWith(":ai")) initAiEngine()
        // Main process only: keep the accessibility-protection check scheduled (persisted; cheap).
        if (!process.contains(":")) {
            com.ajit.dynamicisland.core.AccessibilityGuard.schedule(this)
        }
    }

    private fun currentProcessName(): String = try {
        Application.getProcessName()
    } catch (_: Exception) {
        ""
    }

    private fun initAiEngine() {
        Diag.init(this)
        Thread { Diag.checkCrashedLoad(this) }.start()
        LlmEngine.restartProcess = {
            // Give the error replies a moment to reach the apps waiting for them, then start clean.
            // A bound service is restarted by Android the next time the host binds to it.
            Handler(Looper.getMainLooper()).postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, 1500)
        }
    }
}
