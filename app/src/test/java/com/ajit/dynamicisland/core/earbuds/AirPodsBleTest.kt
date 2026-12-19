package com.ajit.dynamicisland.core.earbuds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AirPodsBleTest {
    private fun pkt(
        productHi: Int = 0x02, productLo: Int = 0x20,
        status: Int = 0x00, levels: Int = 0x8A, flags: Int = 0x76,
    ) = byteArrayOf(0x07, 0x19, 0x01, productHi.toByte(), productLo.toByte(), status.toByte(), levels.toByte(), flags.toByte())

    @Test fun readsLeftRightCaseAndCharging() {
        val i = AirPodsBle.parse(pkt())!!
        assertEquals("AirPods", i.model)
        assertEquals(80, i.left)
        assertEquals(100, i.right)
        assertEquals(60, i.case)
        assertTrue(i.leftCharging)
        assertTrue(i.rightCharging)
        assertTrue(i.caseCharging)
        assertTrue(i.anyBattery)
        assertEquals("L 80%⚡ · R 100%⚡ · Case 60%⚡", i.summary())
        assertEquals("80/100/60", i.compact())
    }

    @Test fun statusSwapBitSwapsEarbudsAndTheirCharging() {
        // swap bit 0x20 set; only first earbud charging (0x20), case not charging
        val i = AirPodsBle.parse(pkt(status = 0x20, levels = 0x8A, flags = 0x26))!!
        assertEquals(100, i.left)
        assertEquals(80, i.right)
        assertFalse(i.leftCharging)  // second earbud's charging flag moves to the left
        assertTrue(i.rightCharging)
        assertFalse(i.caseCharging)
    }

    @Test fun unknownNibblesAreNotInvented() {
        // 0xF nibbles (15) mean "unknown"; 0x0E = 100 %
        val i = AirPodsBle.parse(pkt(levels = 0xEF, flags = 0x0E))!!
        assertEquals(100, i.left)
        assertNull(i.right)
        assertEquals(100, i.case)
        assertFalse(i.anyBattery && i.right != null)
    }

    @Test fun recognisesModelFromProductId() {
        assertEquals("AirPods Pro 2", AirPodsBle.parse(pkt(productHi = 0x24, productLo = 0x20))!!.model)
        assertEquals("AirPods Pro", AirPodsBle.parse(pkt(productHi = 0x0E, productLo = 0x20))!!.model)
    }

    @Test fun rejectsOtherManufacturerData() {
        assertNull(AirPodsBle.parse(null))
        assertNull(AirPodsBle.parse(byteArrayOf(0x07, 0x19, 0x01)))
        assertNull(AirPodsBle.parse(byteArrayOf(0x10, 0x19, 0x01, 0x02, 0x20, 0x00, 0x8A.toByte(), 0x76)))
    }
}
