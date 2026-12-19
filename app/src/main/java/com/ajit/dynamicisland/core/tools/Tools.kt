package com.ajit.dynamicisland.core.tools

import com.ajit.dynamicisland.R

/** What a tool needs beyond the core permissions. */
enum class ToolNeed { NONE, DND_ACCESS }

/**
 * A tool that can be placed in the island's tools panel.
 * Ids are stable strings saved in settings: "torch", "timer:5", "app:com.whatsapp" …
 * Phase 2 adds tools contributed by add-on modules ("mod:<module>/<tool>").
 */
class ToolDef(
    val id: String,
    val label: String,
    val icon: Int,
    val category: String,
    val need: ToolNeed = ToolNeed.NONE,
    val activeLabel: String? = null,
)

object ToolCatalog {
    const val APP_PREFIX = "app:"
    const val TIMER_PREFIX = "timer:"

    /**
     * AI / assistant apps offered as one-tap tools (F7). If the app is installed the tool opens it;
     * otherwise it opens the provider's website. No API key, no background network traffic.
     * (A system assistant overlay such as Gemini Live cannot be embedded in another app's overlay;
     * the tool opens the app/site instead.)
     */
    class AiApp(val id: String, val label: String, val pkg: String, val url: String)

    val AI_APPS: List<AiApp> = listOf(
        AiApp("gemini", "Gemini", "com.google.android.apps.bard", "https://gemini.google.com/app"),
        AiApp("chatgpt", "ChatGPT", "com.openai.chatgpt", "https://chatgpt.com"),
        AiApp("perplexity", "Perplexity", "ai.perplexity.app.android", "https://www.perplexity.ai"),
        AiApp("claude", "Claude", "com.anthropic.claude", "https://claude.ai"),
        AiApp("deepseek", "DeepSeek", "com.deepseek.chat", "https://chat.deepseek.com"),
        AiApp("qwen", "Qwen", "com.aliyun.tongyi", "https://chat.qwen.ai"),
        AiApp("kimi", "Kimi", "com.moonshot.kimichat", "https://www.kimi.com"),
        AiApp("doubao", "Doubao", "com.larus.nova", "https://www.doubao.com"),
        AiApp("ernie", "Ernie", "com.baidu.searchbox", "https://yiyan.baidu.com"),
    )

    fun aiApp(id: String): AiApp? = AI_APPS.firstOrNull { it.id == id }

    val builtIn: List<ToolDef> = listOf(
        ToolDef("torch", "Flashlight", R.drawable.ic_torch, "Everyday", activeLabel = "Light off"),
        ToolDef("screenshot", "Screenshot", R.drawable.ic_screenshot, "Everyday"),
        ToolDef("note", "Pin note", R.drawable.ic_note, "Everyday"),
        ToolDef("inbox", "Inbox", R.drawable.ic_inbox, "Everyday"),
        ToolDef("otp", "Copy OTP", R.drawable.ic_key, "Everyday"),
        ToolDef("digest", "Catch me up", R.drawable.ic_spark, "Everyday"),
        ToolDef("timer:1", "Timer 1m", R.drawable.ic_timer, "Timers"),
        ToolDef("timer:3", "Timer 3m", R.drawable.ic_timer, "Timers"),
        ToolDef("timer:5", "Timer 5m", R.drawable.ic_timer, "Timers"),
        ToolDef("timer:10", "Timer 10m", R.drawable.ic_timer, "Timers"),
        ToolDef("timer:25", "Focus 25m", R.drawable.ic_timer, "Timers"),
        ToolDef("timer:custom", "Timer…", R.drawable.ic_timer, "Timers"),
        ToolDef("stopwatch", "Stopwatch", R.drawable.ic_stopwatch, "Timers"),
        ToolDef("play", "Play / pause", R.drawable.ic_play, "Media"),
        ToolDef("next", "Next track", R.drawable.ic_next, "Media"),
        ToolDef("prev", "Previous", R.drawable.ic_prev, "Media"),
        ToolDef("volume", "Volume", R.drawable.ic_volume, "Sound"),
        ToolDef("ringer", "Ring / vibrate", R.drawable.ic_bell, "Sound"),
        ToolDef("dnd", "Do Not Disturb", R.drawable.ic_moon, "Sound", ToolNeed.DND_ACCESS),
        ToolDef("wifi", "Internet", R.drawable.ic_wifi, "Connectivity"),
        ToolDef("bt", "Bluetooth", R.drawable.ic_bluetooth, "Connectivity"),
        ToolDef("nfc", "NFC", R.drawable.ic_nfc, "Connectivity"),
        ToolDef("location", "Location", R.drawable.ic_location, "Connectivity"),
        ToolDef("airplane", "Airplane mode", R.drawable.ic_airplane, "Connectivity"),
        ToolDef("hotspot", "Hotspot", R.drawable.ic_hotspot, "Connectivity"),
        ToolDef("cast", "Cast", R.drawable.ic_cast, "Connectivity"),
        ToolDef("datasaver", "Data saver", R.drawable.ic_datasave, "Connectivity"),
        ToolDef("batterysaver", "Battery saver", R.drawable.ic_battery, "System"),
        ToolDef("sysmon", "System Monitor", R.drawable.ic_monitor, "System"),
        ToolDef("lock", "Lock screen", R.drawable.ic_lock, "System"),
        ToolDef("power", "Power menu", R.drawable.ic_power, "System"),
        ToolDef("recents", "Recent apps", R.drawable.ic_recents, "System"),
        ToolDef("split", "Split screen", R.drawable.ic_split, "System"),
        ToolDef("shade", "Notifications", R.drawable.ic_bell, "System"),
        ToolDef("qs", "Quick settings", R.drawable.ic_tune, "System"),
        ToolDef("google", "Search Google…", R.drawable.ic_search, "Search"),
    ) + AI_APPS.map { ToolDef(it.id, it.label, R.drawable.ic_spark, "AI") }

    const val DEFAULT = "torch,timer:1,timer:5,stopwatch,screenshot,note,inbox,otp,play,wifi,volume,dnd,sysmon,cast,google,location"

    fun def(id: String): ToolDef? = builtIn.firstOrNull { it.id == id }
    fun isApp(id: String) = id.startsWith(APP_PREFIX)
    fun appPackage(id: String) = id.removePrefix(APP_PREFIX)
    fun isKnown(id: String) = def(id) != null || (isApp(id) && appPackage(id).isNotBlank())
}

/** The user's tool arrangement, stored as a comma-separated list of ids. Pure Kotlin so it can be unit-tested. */
object ToolLayout {
    fun parse(raw: String?): List<String> =
        (raw ?: ToolCatalog.DEFAULT).split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun join(ids: List<String>): String = ids.distinct().joinToString(",")

    fun pages(ids: List<String>, perPage: Int): List<List<String>> =
        if (ids.isEmpty()) listOf(emptyList()) else ids.chunked(perPage.coerceIn(3, 8))

    fun move(ids: List<String>, from: Int, to: Int): List<String> {
        if (from !in ids.indices || to !in ids.indices) return ids
        val m = ids.toMutableList(); val x = m.removeAt(from); m.add(to, x); return m
    }
}
