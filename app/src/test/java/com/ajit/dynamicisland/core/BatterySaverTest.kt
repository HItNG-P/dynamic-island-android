package com.ajit.dynamicisland.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatterySaverTest {
    @Test fun recognisesNormalBatterySaverLabelsOnly() {
        for (t in listOf("Battery saver", "Battery Saver", "BATTERY SAVER", "Turn on Battery Saver", "Battery save mode", "Power saving mode")) {
            assertTrue("expected normal: $t", BatterySaver.isNormalBatterySaverAction(t))
        }
        for (t in listOf("Ultra battery saver", "Ultra Battery Saver", "Extreme battery saver", "Maximum battery saver", "Turn on Ultra battery saver", "Battery saver settings", "Battery", "Battery saver on")) {
            assertFalse("expected NOT normal: $t", BatterySaver.isNormalBatterySaverAction(t))
        }
    }

    @Test fun identifiesLowBatterySystemNotifications() {
        assertTrue(BatterySaver.isLowBatteryNotification("com.miui.powerkeeper", "Battery level low", "19% remaining"))
        assertTrue(BatterySaver.isLowBatteryNotification("com.miui.securitycenter", "Low battery", "10% remaining"))
        assertTrue(BatterySaver.isLowBatteryNotification("com.android.settings", null, "Battery is at 5%. Charge your phone"))
        assertTrue(BatterySaver.isLowBatteryNotification("com.samsung.android.lool", "Battery low", null))
        assertTrue(BatterySaver.isLowBatteryNotification("android", "Low battery", "19% remaining"))
    }

    @Test fun ignoresThirdPartyBatteryNotifications() {
        // A shiny battery-monitor app is not the OEM's low-battery notice: never hijack its buttons.
        assertFalse(BatterySaver.isLowBatteryNotification("com.example.batterymonitor", "Battery level low", "19% remaining"))
        assertFalse(BatterySaver.isLowBatteryNotification("com.whatsapp", "Low battery", "19%"))
        assertFalse(BatterySaver.isLowBatteryNotification("com.miui.powerkeeper", "Charging", "80%"))
        assertFalse(BatterySaver.isLowBatteryNotification("com.miui.powerkeeper", null, null))
    }
}
