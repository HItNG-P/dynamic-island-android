package com.ajit.dynamicisland.module.scanner

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WifiRulesTest {
    private fun wifi(
        ssid: String = "Home",
        password: String? = "password1",
        security: String = "WPA",
        hidden: Boolean = false,
    ) = Payload.Wifi("WIFI:S:$ssid;P:${password ?: ""};;", ssid, password, security, hidden)

    @Test fun acceptsWhatAndroidAccepts() {
        assertNull(WifiRules.rejectReason(wifi()))
        assertNull(WifiRules.rejectReason(wifi(password = "a".repeat(8))))
        assertNull(WifiRules.rejectReason(wifi(password = "a".repeat(63))))
        assertNull(WifiRules.rejectReason(wifi(password = "p@ss w0rd!")))
        assertNull(WifiRules.rejectReason(wifi(password = "password1", security = "WPA3")))
        assertNull(WifiRules.rejectReason(wifi(ssid = "a".repeat(32))))
        assertNull(WifiRules.rejectReason(wifi(ssid = "é".repeat(16))))            // 32 UTF-8 bytes
        assertNull(WifiRules.rejectReason(wifi(password = null, security = "Open")))
    }

    @Test fun rejectsShortOrLongPasswords() {
        assertNotNull(WifiRules.rejectReason(wifi(password = "1234567")))         // 7 characters
        assertNotNull(WifiRules.rejectReason(wifi(password = "a".repeat(64))))    // 64 characters
        assertNotNull(WifiRules.rejectReason(wifi(password = "pässwörd")))        // non-ASCII
        assertNotNull(WifiRules.rejectReason(wifi(password = "pass\u0001word")))  // control character
    }

    @Test fun rejectsNamesAndroidCannotTake() {
        assertNotNull(WifiRules.rejectReason(wifi(ssid = "")))
        assertNotNull(WifiRules.rejectReason(wifi(ssid = "a".repeat(33))))
        assertNotNull(WifiRules.rejectReason(wifi(ssid = "é".repeat(17))))         // 34 UTF-8 bytes
    }

    @Test fun wepPasswordIsCopiedNotSuggested() {
        // Short WEP keys are fine: they never reach WifiNetworkSuggestion.Builder.
        assertNull(WifiRules.rejectReason(wifi(password = "abcde", security = "WEP")))
    }

    @Test fun scannedCodeWithShortPasswordIsRejectedBeforeAndroid() {
        val w = Payload.parse("WIFI:T:WPA;S:Home;P:123;;") as Payload.Wifi
        assertNotNull(WifiRules.rejectReason(w))
    }
}
