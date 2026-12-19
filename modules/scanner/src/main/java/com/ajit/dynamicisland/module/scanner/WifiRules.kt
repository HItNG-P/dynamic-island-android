package com.ajit.dynamicisland.module.scanner

/**
 * The limits Android's WifiNetworkSuggestion.Builder enforces. Checked before building the suggestion
 * so a malformed Wi-Fi QR code shows a message instead of throwing IllegalArgumentException.
 * Pure Kotlin, unit-tested without a phone.
 */
object WifiRules {
    /**
     * Why [w] can't be offered to Android's "Save this network?" sheet, or null if the SSID and
     * passphrase should pass. WEP has no passphrase rule here: apps can't add WEP networks, so the
     * password is only copied and the SSID never reaches the builder.
     */
    fun rejectReason(w: Payload.Wifi): String? {
        if (w.ssid.isEmpty()) return "the Wi-Fi name is empty"
        if (w.ssid.toByteArray(Charsets.UTF_8).size > 32) return "the Wi-Fi name is longer than 32 bytes"
        if (w.security == "WEP") return null
        val password = w.password ?: return null
        // Android requires 8–63 printable ASCII characters for WPA2/WPA3 passphrases.
        if (password.length !in 8..63 || password.any { it.code !in 0x20..0x7e }) return "the password must be 8–63 characters"
        return null
    }
}
