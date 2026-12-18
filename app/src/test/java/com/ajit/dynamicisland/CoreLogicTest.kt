package com.ajit.dynamicisland

import com.ajit.dynamicisland.core.PeekDedupe
import com.ajit.dynamicisland.core.inbox.Otp
import com.ajit.dynamicisland.core.tools.ToolCatalog
import com.ajit.dynamicisland.core.tools.ToolLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {

    // ---- OTP detection (real-world message shapes) ----
    @Test fun otpKeyThenCode() {
        assertEquals("482913", Otp.extract("482913 is your OTP for login. Do not share it with anyone."))
        assertEquals("4821", Otp.extract("Your verification code is 4821"))
        assertEquals("829114", Otp.extract("Use code 829-114 to sign in"))
        assertEquals("123456", Otp.extract("OTP: 123456. Valid for 10 mins - HDFC Bank"))
        assertEquals("907112", Otp.extract("Dear customer, 907112 is the OTP for your transaction of Rs 2,499"))
    }

    @Test fun otpIgnoresNonCodes() {
        assertNull(Otp.extract("Your order #4567 has been shipped"))
        assertNull(Otp.extract("Meeting at 10:30 tomorrow"))
        assertNull(Otp.extract("Paid ₹349 to Blinkit"))
        assertNull(Otp.extract(null))
    }

    @Test fun otpIgnoresBareCodeAndPinThatMeanSomethingElse() {
        assertNull(Otp.extract("Your zip code is 400001"))
        assertNull(Otp.extract("Your postal code is 400001"))
        assertNull(Otp.extract("Your PIN code is 400001"))
        assertNull(Otp.extract("Your promo code is 12345"))
        assertNull(Otp.extract("Use coupon code 12345 at checkout"))
        assertNull(Otp.extract("Your area code is 415-555"))
        assertNull(Otp.extract("Your country code is 441 234"))
        assertNull(Otp.extract("Your order code 123456 has shipped"))
        assertNull(Otp.extract("Your tracking code is 123456"))
    }

    @Test fun otpPrefersTheRealOtpOverAnotherCode() {
        assertEquals("482913", Otp.extract("Your zip code is 400001 and your OTP is 482913"))
        assertEquals("482913", Otp.extract("Promo code 12345. OTP: 482913"))
        assertEquals("482913", Otp.extract("Use code 12345678, OTP 482913"))
        assertEquals("482913", Otp.extract("Your PIN code is 400001. Your verification code is 482913"))
        // An order number before the real OTP is not the OTP.
        assertEquals("482913", Otp.extract("Your OTP for order 12345 is 482913"))
        assertEquals("112233", Otp.extract("Your OTP for order 482913 is 112233"))
        assertEquals("482913", Otp.extract("Your OTP for order: 482913"))
        // Still accepted when there is no OTP label: "code"/"PIN" is a one-time code on its own.
        assertEquals("4821", Otp.extract("Your code is 4821"))
        assertEquals("4821", Otp.extract("Your PIN is 4821"))
        assertEquals("4821", Otp.extract("Enter the 6-digit code 4821"))
    }

    @Test fun otpReadsTheWholeDigitRunBeforeAcceptingIt() {
        // A 10-digit number must not be cut to its first 8 digits.
        assertNull(Otp.extract("Your code is 1234567890"))
        assertNull(Otp.extract("Your OTP is 1234567890"))
        assertNull(Otp.extract("Your verification code is 123456789"))
        assertNull(Otp.extract("Use code 1-800-1234 now"))
        assertEquals("12345678", Otp.extract("Your verification code is 12345678"))
        // "10 mins" is a count, not part of the code; "10" is not a code either (too short).
        assertEquals("482913", Otp.extract("Your OTP is 482913 10 mins"))
        assertEquals("482913", Otp.extract("Your OTP is 482913, valid for 10 minutes"))
        assertEquals("482913", Otp.extract("Your OTP is 482913, order 123456"))
        // A space-formatted code is read as one code.
        assertEquals("123456", Otp.extract("Your OTP is 123 456"))
        assertEquals("12345678", Otp.extract("Your OTP is 1234 5678"))
    }

    @Test fun otpFindsEveryCodeInAText() {
        assertEquals(listOf("482913", "112233"), Otp.extractAll("Your OTP is 482913 or 112233"))
        assertEquals(listOf("482913", "112233"), Otp.extractAll("Your OTP is 482913. Your backup code is 112233."))
        assertEquals(listOf("829114", "482913"), Otp.extractAll("Use code 829-114 or OTP 482913"))
        assertEquals(emptyList<String>(), Otp.extractAll("Your promo code is 12345"))
        assertEquals("482913", Otp.extract("Your OTP is 482913. Your backup code is 112233."))
    }

    // ---- Tool layout ----
    @Test fun layoutParsesDefaultAndDedupes() {
        assertEquals(ToolLayout.parse(ToolCatalog.DEFAULT), ToolLayout.parse(null))
        assertEquals(listOf("torch", "note"), ToolLayout.parse(" torch, note ,torch,, "))
    }

    @Test fun layoutPagesAndMove() {
        val ids = (1..10).map { "t$it" }
        assertEquals(listOf(6, 4), ToolLayout.pages(ids, 6).map { it.size })
        assertEquals(listOf(8, 2), ToolLayout.pages(ids, 20).map { it.size }) // clamped to 8
        assertEquals(listOf("b", "a", "c"), ToolLayout.move(listOf("a", "b", "c"), 0, 1))
        assertEquals(listOf("a", "b"), ToolLayout.move(listOf("a", "b"), 0, 5)) // out of range: unchanged
    }

    @Test fun catalogKnowsDefaults() {
        ToolLayout.parse(null).forEach { assertTrue("unknown default tool $it", ToolCatalog.isKnown(it)) }
        assertTrue(ToolCatalog.isKnown("app:com.whatsapp"))
    }

    // ---- Peek de-duplication ----
    @Test fun dedupeSignatureIgnoresCaseAndSpaces() {
        assertEquals(
            PeekDedupe.signature("com.whatsapp", " Priya ", "Dinner at 7?"),
            PeekDedupe.signature("com.whatsapp", "priya", "dinner at 7? "),
        )
    }
}
