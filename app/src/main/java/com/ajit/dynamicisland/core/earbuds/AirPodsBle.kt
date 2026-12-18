package com.ajit.dynamicisland.core.earbuds

/**
 * Parser for AirPods battery data in Apple's BLE "proximity pairing" advertisement
 * (manufacturer id 0x004C, payload starting 0x07 0x19).
 *
 * The format is reverse-engineered by the community (Apple does not document it):
 *  - bytes 3..4: product id (big-endian), e.g. 0x0220 = AirPods 1st gen
 *  - byte 5: status; bit 0x20 swaps left/right
 *  - byte 6: high nibble = first earbud battery, low nibble = second earbud battery
 *  - byte 7: low nibble = case battery; bits 0x20 / 0x10 / 0x40 = first / second / case charging
 *  - battery nibbles are 0..14, each step 10 % (15 and above mean "unknown")
 *
 * The levels only appear while the AirPods advertise; not every model/firmware broadcasts them.
 * Values outside the documented ranges are reported as null ("not reported"), never guessed.
 */
object AirPodsBle {
    const val APPLE_MANUFACTURER_ID = 0x004C
    private val HEADER = byteArrayOf(0x07, 0x19)

    data class Info(
        val model: String,
        val left: Int?,
        val right: Int?,
        val case: Int?,
        val leftCharging: Boolean,
        val rightCharging: Boolean,
        val caseCharging: Boolean,
    ) {
        val anyBattery: Boolean get() = left != null || right != null || case != null
        /** e.g. "L 80% · R 100% · Case 60%" (unknown parts omitted). */
        fun summary(): String = buildList {
            left?.let { add("L $it%" + if (leftCharging) "⚡" else "") }
            right?.let { add("R $it%" + if (rightCharging) "⚡" else "") }
            case?.let { add("Case $it%" + if (caseCharging) "⚡" else "") }
        }.joinToString(" · ")
        /** Compact form for the pill / right of the camera, e.g. "80/100/60". */
        fun compact(): String = listOf(left, right, case).joinToString("/") { it?.toString() ?: "–" }
    }

    private val MODELS = mapOf(
        0x0220 to "AirPods", 0x0F20 to "AirPods 2", 0x1320 to "AirPods 3",
        0x0E20 to "AirPods Pro", 0x1420 to "AirPods Pro 2", 0x2401 to "AirPods Pro 2", 0x2420 to "AirPods Pro 2",
        0x2720 to "AirPods Pro 3",
    )

    fun parse(data: ByteArray?): Info? {
        if (data == null || data.size < 8) return null
        if (data[0] != HEADER[0] || data[1] != HEADER[1]) return null
        val productId = (u(data[3]) shl 8) or u(data[4])
        val status = u(data[5])
        val levels = u(data[6])
        val flags = u(data[7])
        val swap = status and 0x20 != 0
        val first = percent(levels shr 4)
        val second = percent(levels and 0x0F)
        val case = percent(flags and 0x0F)
        val firstCharging = flags and 0x20 != 0
        val secondCharging = flags and 0x10 != 0
        val caseCharging = flags and 0x40 != 0
        return Info(
            model = MODELS[productId] ?: "AirPods",
            left = if (swap) second else first,
            right = if (swap) first else second,
            case = case,
            leftCharging = if (swap) secondCharging else firstCharging,
            rightCharging = if (swap) firstCharging else secondCharging,
            caseCharging = caseCharging,
        )
    }

    private fun u(b: Byte): Int = b.toInt() and 0xFF
    private fun percent(nibble: Int): Int? = if (nibble in 0..14) (nibble * 10).coerceAtMost(100) else null
}
