package com.ajit.dynamicisland.core.cast

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.mediarouter.media.MediaControlIntent
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.ajit.dynamicisland.R
import com.ajit.dynamicisland.core.Colors
import com.ajit.dynamicisland.core.IslandActivity
import com.ajit.dynamicisland.core.IslandAction
import com.ajit.dynamicisland.core.IslandRepository
import com.ajit.dynamicisland.core.Kind
import java.util.Objects

/**
 * Cast support (Chromecast / TV / speaker routes) through the system MediaRouter.
 *
 * - While a remote route is selected, an island card shows "Casting to <name>" with a shortcut to
 *   the system cast settings. It disappears when casting stops.
 * - The Cast tool in the toolbox opens a panel listing the routes the system knows about plus a
 *   button for the system Cast screen. Google Cast routes appear here when the phone's Cast
 *   provider (Google Play services / the TV) publishes them; system routes work without it.
 *
 * No Cast SDK/app id and no network code of our own: this only observes the system's routes. If a
 * phone exposes no routes to apps, the panel says so and the Cast settings shortcut still works.
 */
object CastMonitor {
    const val CARD_ID = "sys:cast"
    private const val TAG = "CastMonitor"

    data class Route(val id: String, val name: String, val description: String?, val selected: Boolean)
    data class State(val casting: Boolean, val selectedName: String?, val routes: List<Route>)

    @Volatile private var app: Context? = null
    @Volatile private var router: MediaRouter? = null
    private var callback: MediaRouter.Callback? = null
    private var onChange: (() -> Unit)? = null

    fun start(ctx: Context, onChange: () -> Unit) {
        stop()
        val a = ctx.applicationContext
        app = a
        this.onChange = onChange
        val r = try { MediaRouter.getInstance(a) } catch (e: Exception) { Log.w(TAG, "no MediaRouter", e); null } ?: return
        router = r
        val selector = try {
            MediaRouteSelector.Builder()
                .addControlCategory(MediaControlIntent.CATEGORY_REMOTE_PLAYBACK)
                .addControlCategory(MediaControlIntent.CATEGORY_LIVE_AUDIO)
                .addControlCategory(MediaControlIntent.CATEGORY_LIVE_VIDEO)
                // Google Cast routes are published with this category by the Cast provider.
                .addControlCategory("com.google.android.gms.cast.CATEGORY_CAST")
                .build()
        } catch (e: Exception) { MediaRouteSelector.EMPTY }
        val cb = object : MediaRouter.Callback() {
            override fun onRouteSelected(router: MediaRouter, route: MediaRouter.RouteInfo) = publish()
            override fun onRouteUnselected(router: MediaRouter, route: MediaRouter.RouteInfo) = publish()
            override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = publish()
            override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = publish()
        }
        callback = cb
        try { r.addCallback(selector, cb, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY) } catch (e: Exception) { Log.w(TAG, "addCallback", e) }
        publish()
    }

    fun stop() {
        callback?.let { cb -> try { router?.removeCallback(cb) } catch (_: Exception) {} }
        callback = null; router = null; onChange = null
        app?.let { try { IslandRepository.remove(CARD_ID) } catch (_: Exception) {} }
        app = null
    }

    fun state(): State {
        val r = router ?: return State(false, null, emptyList())
        return try {
            val selected = r.selectedRoute
            val casting = selected != null && !selected.isDefault
            val routes = r.routes.filter { !it.isDefault }.map { route ->
                Route(route.id, route.name ?: route.id, route.description?.toString(), route.id == selected?.id)
            }.distinctBy { it.id }
            State(casting, selected?.name, routes)
        } catch (e: Exception) {
            Log.w(TAG, "state", e)
            State(false, null, emptyList())
        }
    }

    private fun publish() {
        val a = app ?: return
        try {
            val s = state()
            if (s.casting) {
                val name = s.selectedName ?: "TV or speaker"
                IslandRepository.upsert(
                    IslandActivity(
                        id = CARD_ID, kind = Kind.SYSTEM, packageName = a.packageName,
                        title = "Casting to $name", text = "Connected · Tap for cast options",
                        icon = ContextCompat.getDrawable(a, R.drawable.ic_cast), tintIcon = true,
                        accent = Colors.BLUE, compactText = "Cast",
                        onTap = { openSettings(a) },
                        actions = listOf(IslandAction("Cast settings", onClick = { openSettings(a) })),
                        contentHash = Objects.hash(name),
                    )
                )
            } else {
                IslandRepository.remove(CARD_ID)
            }
        } catch (e: Exception) { Log.w(TAG, "publish", e) }
        onChange?.invoke()
    }

    /** Open Android's system Cast screen (falls back to Wireless settings if unavailable). */
    fun openSettings(ctx: Context): Boolean {
        val app = ctx.applicationContext
        val intents = listOf(
            Intent(Settings.ACTION_CAST_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
        )
        for (i in intents) {
            try { app.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true } catch (_: Exception) {}
        }
        return false
    }
}
