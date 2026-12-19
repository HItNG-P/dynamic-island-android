package com.ajit.dynamicisland.sdk.speech

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import com.ajit.dynamicisland.sdk.HostVerifier
import com.ajit.dynamicisland.sdk.IslandContract
import java.io.File
import java.util.UUID

/**
 * Talks to the Speech Pack module. Checks that it's the genuine first-party app (signing certificate)
 * before sending it any audio. Callbacks arrive on the main thread.
 *
 * ```
 * SpeechClient(ctx).transcribe(file, "hi", onLine = { start, end, text -> … }, onProgress = { stage, f -> … },
 *     onDone = { … }, onError = { code, msg -> … })
 * ```
 */
class SpeechClient(context: Context) {
    private val ctx = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var engine: ISpeechEngine? = null
    private var bound = false
    private val waiting = mutableListOf<(ISpeechEngine?) -> Unit>()
    private val pending = java.util.concurrent.ConcurrentHashMap<String, (Int, String) -> Unit>()
    /** Requests cancelled before they reached the engine; the connect callback reports E_CANCELLED. */
    private val cancelled = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    companion object {
        const val CONNECT_TIMEOUT_MS = 15_000L

        /** The Speech Pack compiled into the host APK (single-APK integration), or null. */
        fun builtInEngine(ctx: Context): ComponentName? = try {
            val c = ComponentName(ctx.packageName, SpeechContract.BUILT_IN_SERVICE)
            ctx.packageManager.getServiceInfo(c, 0)
            c
        } catch (e: Exception) { null }

        fun isInstalled(ctx: Context) = builtInEngine(ctx) != null || try { ctx.packageManager.getPackageInfo(SpeechContract.ENGINE_PACKAGE, 0); true } catch (e: Exception) { false }

        /** Installed and signed by a trusted (first-party) certificate. A built-in engine is same-app. */
        fun isTrusted(ctx: Context): Boolean {
            if (builtInEngine(ctx) != null) return true
            if (!isInstalled(ctx)) return false
            val pm = ctx.packageManager
            if (IslandContract.TRUSTED_HOST_CERTS.any { hex ->
                    try { pm.hasSigningCertificate(SpeechContract.ENGINE_PACKAGE, HostVerifier.hexToBytes(hex), PackageManager.CERT_INPUT_SHA256) } catch (e: Exception) { false }
                }) return true
            return pm.checkSignatures(ctx.packageName, SpeechContract.ENGINE_PACKAGE) == PackageManager.SIGNATURE_MATCH
        }

        fun openApp(ctx: Context): Boolean = try {
            if (builtInEngine(ctx) != null) {
                ctx.startActivity(Intent().setComponent(ComponentName(ctx.packageName, SpeechContract.BUILT_IN_ACTIVITY))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
            } else {
                ctx.startActivity(ctx.packageManager.getLaunchIntentForPackage(SpeechContract.ENGINE_PACKAGE)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
            }
        } catch (e: Exception) { false }
    }

    private val timeout = Runnable {
        if (engine == null && synchronized(waiting) { waiting.isNotEmpty() }) { unbind(); flush(null) }
    }

    private val conn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            main.removeCallbacks(timeout); engine = ISpeechEngine.Stub.asInterface(service); flush(engine)
        }
        override fun onServiceDisconnected(name: ComponentName?) { engine = null; failPending() }
        override fun onBindingDied(name: ComponentName?) { engine = null; failPending(); unbind() }
        override fun onNullBinding(name: ComponentName?) { flush(null); unbind() }
    }

    private fun failPending() {
        val list = pending.values.toList(); pending.clear()
        main.post { list.forEach { it(SpeechContract.E_UNAVAILABLE, "Speech Pack stopped (the phone may be low on memory). Try again.") } }
    }

    private fun flush(e: ISpeechEngine?) { val l = synchronized(waiting) { waiting.toList().also { waiting.clear() } }; l.forEach { it(e) } }

    /** Main thread. Gives null if the Speech Pack isn't installed, isn't trusted, or doesn't answer in time. */
    fun connect(onReady: (ISpeechEngine?) -> Unit) {
        engine?.let { if (it.asBinder().isBinderAlive) { onReady(it); return } else engine = null }
        if (!isTrusted(ctx)) { onReady(null); return }
        synchronized(waiting) { waiting += onReady }
        if (!bound) {
            // Prefer the Speech Pack built into this APK; fall back to the standalone module app.
            val builtIn = builtInEngine(ctx)
            val engineIntent = if (builtIn != null) Intent(SpeechContract.ACTION_ENGINE).setComponent(builtIn)
                else Intent(SpeechContract.ACTION_ENGINE).setPackage(SpeechContract.ENGINE_PACKAGE)
            bound = try { ctx.bindService(engineIntent, conn, Context.BIND_AUTO_CREATE) } catch (e: Exception) { false }
            if (!bound) { flush(null); return }
        }
        main.removeCallbacks(timeout); main.postDelayed(timeout, CONNECT_TIMEOUT_MS)
    }

    /** Status (S_* keys) or null. Main thread; [then] on the main thread. */
    fun status(then: (Bundle?) -> Unit) = connect { e -> then(e?.let { runCatching { it.status() }.getOrNull() }) }

    fun transcribe(
        audio: File, language: String = "hi",
        onLine: (Long, Long, String) -> Unit, onProgress: (String, Float) -> Unit = { _, _ -> },
        onDone: () -> Unit, onError: (Int, String) -> Unit,
    ): String {
        val id = UUID.randomUUID().toString()
        connect { e ->
            // Cancelled before the engine connected: report E_CANCELLED now and never start the work.
            if (cancelled.remove(id)) { onError(SpeechContract.E_CANCELLED, "Cancelled"); return@connect }
            if (e == null) { onError(SpeechContract.E_UNAVAILABLE, "Speech Pack isn't installed or didn't respond"); return@connect }
            pending[id] = onError
            val cb = object : ISpeechCallback.Stub() {
                override fun onLine(requestId: String?, startMs: Long, endMs: Long, text: String?) { main.post { if (pending.containsKey(id)) onLine(startMs, endMs, text.orEmpty()) } }
                override fun onProgress(requestId: String?, progress: Bundle?) {
                    val st = progress?.getString(SpeechContract.P_STAGE) ?: SpeechContract.STAGE_TRANSCRIBING
                    val f = progress?.getFloat(SpeechContract.P_FRACTION, 0f) ?: 0f
                    main.post { if (pending.containsKey(id)) onProgress(st, f) }
                }
                override fun onDone(requestId: String?) {
                    main.post {
                        cancelled.remove(id)
                        if (pending.remove(id) != null) onDone()
                    }
                }
                override fun onError(requestId: String?, code: Int, message: String?) {
                    main.post {
                        cancelled.remove(id)
                        if (pending.remove(id) != null) onError(code, message ?: "Error $code")
                    }
                }
            }
            try {
                ParcelFileDescriptor.open(audio, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    e.transcribe(id, pfd, Bundle().apply { putString(SpeechContract.R_LANGUAGE, language) }, cb)
                }
            } catch (ex: Exception) { cancelled.remove(id); pending.remove(id); onError(SpeechContract.E_UNAVAILABLE, ex.message ?: "Speech Pack disconnected") }
        }
        return id
    }

    /**
     * Cancel a running (or still-connecting) request. The caller's onError receives E_CANCELLED
     * exactly once: immediately here when the engine was already transcribing, or from the connect
     * callback when the request had not started yet. The engine's own late E_CANCELLED callback is
     * ignored because [pending] no longer contains the id.
     */
    fun cancel(id: String) {
        cancelled += id
        val cb = pending.remove(id)
        runCatching { engine?.cancel(id) }
        cb?.invoke(SpeechContract.E_CANCELLED, "Cancelled")
    }

    private fun unbind() { if (bound) { runCatching { ctx.unbindService(conn) }; bound = false } }
    fun close() { main.removeCallbacks(timeout); pending.clear(); cancelled.clear(); engine = null; unbind() }
}
