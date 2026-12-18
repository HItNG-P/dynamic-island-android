package com.ajit.dynamicisland.module.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WPrefsTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun changingPlaceClearsTheOldPlacesAlerts() {
        WPrefs.setPlace(ctx, "Mumbai", 19.08, 72.88, fromLocation = false)
        WPrefs.setLastRainAlert(ctx, 123_456L)
        WPrefs.setLastAir(ctx, Aqi.Category.POOR, 200)
        WPrefs.setCached(ctx, """{"placeholder":true}""", null)

        WPrefs.setPlace(ctx, "Pune", 18.52, 73.86, fromLocation = false)

        assertEquals("Pune", WPrefs.placeName(ctx))
        assertEquals(0L, WPrefs.lastRainAlert(ctx))     // new place can alert about rain again
        val (cat, day) = WPrefs.lastAir(ctx)
        assertNull(cat)                                  // and about poor air
        assertEquals(-1, day)
        assertNull(WPrefs.cached(ctx))
    }

    @Test fun savingTheSamePlaceKeepsItsAlertMemory() {
        WPrefs.setPlace(ctx, "Mumbai", 19.08, 72.88, fromLocation = false)
        WPrefs.setLastRainAlert(ctx, 123_456L)
        WPrefs.setLastAir(ctx, Aqi.Category.POOR, 200)

        WPrefs.setPlace(ctx, "Mumbai", 19.08, 72.88, fromLocation = false)

        assertEquals(123_456L, WPrefs.lastRainAlert(ctx))
        assertEquals(Aqi.Category.POOR to 200, WPrefs.lastAir(ctx))
    }
}
