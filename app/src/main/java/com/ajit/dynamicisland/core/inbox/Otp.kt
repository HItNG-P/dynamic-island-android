package com.ajit.dynamicisland.core.inbox

/**
 * Finds one-time passwords in notification text. Pure Kotlin (unit-tested).
 *
 * A code counts when it follows an OTP label ("OTP", "verification code", "passcode"…) or a bare
 * "code"/"PIN" that is not a zip, postal, promo, coupon, area or country code. The whole digit run
 * is read first, so a 10-digit order or phone number is rejected instead of being cut to 8 digits.
 */
object Otp {
    private const val MIN_DIGITS = 4
    private const val MAX_DIGITS = 8
    /** How far after a label a code may start. */
    private const val MAX_GAP = 30
    /** "482913 is your OTP": how far between the code and the phrase. */
    private const val MAX_CODE_GAP = 25
    /** "is your OTP": how far between the phrase and the label. */
    private const val MAX_KEY_GAP = 20

    /** Labels that always mean a one-time code. */
    private const val SPECIFIC =
        "otp|o\\.t\\.p\\.?|one[- ]?time[- ]?(?:password|passcode|code|pin)|passcode|verification (?:code|pin)|" +
            "verify code|security code|login code|sign[- ]?in code|auth(?:entication)? code|2fa code|two[- ]factor code"
    /** In "482913 is your …", a bare "verification" is enough too. */
    private val SPECIFIC_AFTER = SPECIFIC + "|verification"
    /** Labels that can also mean something else: postal code, promo code, area code… */
    private const val GENERIC = "pin|code"

    // Words that turn a bare "code"/"PIN" into something other than a one-time password.
    private val NOT_OTP_CONTEXT = setOf(
        // postal, phone and location codes
        "zip", "zipcode", "postal", "post", "pin", "area", "country", "dial", "dialling", "dialing", "calling",
        "phone", "mobile", "isd", "std", "region", "state", "language", "locale", "currency",
        // offers and referrals
        "promo", "promotional", "coupon", "discount", "offer", "voucher", "gift", "redeem", "referral", "refer",
        "invite", "invitation", "reward", "rewards", "membership", "loyalty", "cashback", "deal", "sale",
        // orders, products, tracking and bookings
        "order", "tracking", "track", "product", "item", "sku", "model", "serial", "batch", "parcel", "shipment",
        "ticket", "booking", "reservation", "confirmation", "reference", "ref", "flight", "pnr", "locker",
    )

    private val specificKeyThenCode = Regex("(?i)\\b($SPECIFIC)\\b")
    private val specificCodeThenKey =
        Regex("(?i)\\b(is your|is the|as your|as)\\b[^0-9]{0,$MAX_KEY_GAP}\\b($SPECIFIC_AFTER)\\b")
    private val genericKeyThenCode = Regex("(?i)\\b($GENERIC)\\b")
    private val genericCodeThenKey =
        Regex("(?i)\\b(is your|is the|as your|as)\\b[^0-9]{0,$MAX_KEY_GAP}\\b($GENERIC)\\b")

    /** "482913 or 112233": another code right after one, with a comma, slash, "or"/"and" or a space. */
    private val CHAIN_SEP = Regex("(?i)\\s*(?:or|and)\\b\\s*|\\s*[/&+,]\\s*|\\s+")

    /** The same separators, read backwards from the code that was just found. */
    private val BACK_SEP = Regex("(?i)\\s*(?:or|and)\\b\\s*$|\\s*[/&+,]\\s*$|\\s+$")

    private val WORD = Regex("[A-Za-z]+")

    private data class Run(val start: Int, val end: Int, val digits: String, val valid: Boolean)
    private data class Hit(val start: Int, val end: Int, val digits: String, val rank: Int)

    /** One-time codes in [text], best first (a specific OTP label beats a bare "code"/"PIN"). */
    fun extract(text: CharSequence?): String? = hits(text)?.minWithOrNull(compareBy<Hit> { it.rank }.thenBy { it.start })?.digits

    /** Every one-time code in [text], in the order they appear. */
    fun extractAll(text: CharSequence?): List<String> {
        val all = hits(text) ?: return emptyList()
        return all.sortedBy { it.start }.map { it.digits }.distinct()
    }

    fun looksLikeOtp(text: CharSequence?) = extract(text) != null

    /**
     * Replaces every one-time code with [replacement], keeping the rest of the text as it was.
     * The whole matched form is replaced, so "829-114" goes too, not just the digits.
     */
    fun mask(text: String, replacement: String = "••••"): String {
        val all = hits(text) ?: return text
        if (all.isEmpty()) return text
        val spans = ArrayList<IntRange>()
        for (h in all.sortedBy { it.start }) {
            val r = h.start until h.end
            val last = spans.lastOrNull()
            if (last != null && r.first <= last.last + 1) spans[spans.lastIndex] = last.first..maxOf(last.last, r.last)
            else spans += r
        }
        val sb = StringBuilder(text)
        for (r in spans.asReversed()) sb.replace(r.first, r.last + 1, replacement)
        return sb.toString()
    }

    private fun hits(text: CharSequence?): List<Hit>? {
        val s = text?.toString() ?: return null
        if (s.isBlank()) return null
        val out = ArrayList<Hit>()
        // "OTP: 482913", "verification code 829-114"…
        for (m in specificKeyThenCode.findAll(s)) keyThenCode(s, m.groups[1]!!.range, 0, false, out)
        // "482913 is your OTP"…
        for (m in specificCodeThenKey.findAll(s)) codeThenKey(s, m.groups[1]!!.range, m.groups[2]!!.range, 0, false, out)
        // "code 482913", "PIN 4821", unless it is a zip/promo/area/order code…
        for (m in genericKeyThenCode.findAll(s)) keyThenCode(s, m.groups[1]!!.range, 1, true, out)
        // "482913 is your code"…
        for (m in genericCodeThenKey.findAll(s)) codeThenKey(s, m.groups[1]!!.range, m.groups[2]!!.range, 1, true, out)
        if (out.isEmpty()) return out
        // "verification code 4821" is found by both the specific and the generic pass: one span, best rank.
        val bySpan = LinkedHashMap<Pair<Int, Int>, Hit>()
        for (h in out) {
            val key = h.start to h.end
            val old = bySpan[key]
            if (old == null || h.rank < old.rank) bySpan[key] = h
        }
        return bySpan.values.toList()
    }

    /** "OTP 482913": reads the code after [key], skipping a longer number or a count like "10 mins". */
    private fun keyThenCode(s: String, key: IntRange, rank: Int, generic: Boolean, out: MutableList<Hit>) {
        if (generic) {
            val word = s.substring(key).lowercase()
            if (excludedBefore(s, key.first) || (word == "pin" && wordAfter(s, key.last + 1) == "code")) return
        }
        val keyEnd = key.last + 1
        val limit = minOf(s.length, keyEnd + MAX_GAP + 1)
        var from = keyEnd
        var fallback: Run? = null
        var guard = 0
        while (from < limit && guard++ < 8) {
            var i = from
            while (i < limit && !s[i].isDigit()) i++
            if (i >= limit) break
            val run = runAt(s, i)
            val gapExcluded = hasNotOtpWord(s.substring(from, i))
            // A bare "code" followed by "for order 12345" is an order number, not a code.
            if (generic && gapExcluded) { from = maxOf(run.end, i + 1); continue }
            if (run.valid) {
                if (!gapExcluded) {
                    out += Hit(run.start, run.end, run.digits, rank)
                    chain(s, run.end, rank, out)
                    chainBack(s, run.start, rank, out)
                    return
                }
                // "OTP for order 12345 is 482913": keep 12345 only when no cleaner code follows it.
                if (fallback == null) fallback = run
            }
            from = maxOf(run.end, i + 1)
        }
        // An OTP label is strong enough to accept the only code in reach, e.g. "OTP for order: 482913".
        val fb = fallback ?: return
        out += Hit(fb.start, fb.end, fb.digits, rank)
        chain(s, fb.end, rank, out)
        chainBack(s, fb.start, rank, out)
    }

    /** "482913 is your OTP": finds the code before the phrase and [key]. */
    private fun codeThenKey(s: String, anchor: IntRange, key: IntRange, rank: Int, generic: Boolean, out: MutableList<Hit>) {
        if (generic) {
            val word = s.substring(key).lowercase()
            if (excludedBefore(s, key.first) || (word == "pin" && wordAfter(s, key.last + 1) == "code")) return
        }
        var best: Run? = null
        var i = maxOf(0, anchor.first - MAX_CODE_GAP - 32)
        while (i < anchor.first) {
            if (!s[i].isDigit() || (i > 0 && s[i - 1].isDigit())) { i++; continue }
            val run = runAt(s, i)
            if (run.end <= anchor.first) {
                if (run.valid && anchor.first - run.end <= MAX_CODE_GAP && (best == null || run.end > best.end)) best = run
                i = maxOf(run.end, i + 1)
            } else i++
        }
        val hit = best ?: return
        out += Hit(hit.start, hit.end, hit.digits, rank)
        chainBack(s, hit.start, rank, out)
    }

    /** "OTP 482913 or 112233": codes listed after the first one. */
    private fun chain(s: String, from: Int, rank: Int, out: MutableList<Hit>) {
        var at = from
        var guard = 0
        while (at < s.length && guard++ < 4) {
            val sub = s.substring(at, minOf(s.length, at + 20))
            val m = CHAIN_SEP.find(sub)
            if (m == null || m.range.first != 0) return
            val start = at + m.value.length
            if (start >= s.length || !s[start].isDigit()) return
            val run = runAt(s, start)
            if (!run.valid) return
            out += Hit(run.start, run.end, run.digits, rank)
            at = run.end
        }
    }

    /** "482913 or 112233 is your OTP": codes listed before the one next to the phrase. */
    private fun chainBack(s: String, start: Int, rank: Int, out: MutableList<Hit>) {
        var at = start
        var guard = 0
        while (at > 0 && guard++ < 4) {
            val subStart = maxOf(0, at - 20)
            val sub = s.substring(subStart, at)
            val m = BACK_SEP.find(sub) ?: break
            if (m.range.last != sub.length - 1) break
            val end = subStart + m.range.first
            if (end <= 0 || !s[end - 1].isDigit()) break
            val prev = runEndingAt(s, end) ?: break
            if (!prev.valid || hasNotOtpWord(s.substring(maxOf(0, prev.start - 20), prev.start))) break
            out += Hit(prev.start, prev.end, prev.digits, rank)
            at = prev.start
        }
    }

    /** The run that ends exactly at [end]; the full run, not a tail of it ("1234 5678" is 8 digits). */
    private fun runEndingAt(s: String, end: Int): Run? {
        if (end <= 0 || !s[end - 1].isDigit()) return null
        var best: Run? = null
        var i = maxOf(0, end - 20)
        while (i < end) {
            if (!s[i].isDigit() || (i > 0 && s[i - 1].isDigit())) { i++; continue }
            val run = runAt(s, i)
            if (run.end == end && (best == null || run.start < best.start)) best = run
            i = maxOf(run.end, i + 1)
        }
        return best
    }

    /**
     * Reads the whole number at [start]: digits, hyphen groups ("829-114") and space groups
     * ("123 456", "1234 5678", "123 45678"). A space only joins when the group before it is 3–4
     * digits and another group of 3+ digits follows, so a count ("482913 10 mins") stays separate
     * while a 10-digit number ("123 4567890") is still read whole and rejected.
     */
    private fun runAt(s: String, start: Int): Run {
        var i = start
        val lens = ArrayList<Int>()
        var last = digitsAt(s, i)
        lens += last
        i += last
        var hyphen = false
        while (i < s.length) {
            if (s[i] == '-' && i + 1 < s.length && s[i + 1].isDigit()) {
                hyphen = true
                last = digitsAt(s, i + 1)
                lens += last
                i += 1 + last
            } else if (s[i] == ' ' && i + 1 < s.length && s[i + 1].isDigit()) {
                val next = digitsAt(s, i + 1)
                if (last in 3..4 && next >= 3) {
                    last = next
                    lens += last
                    i += 1 + next
                } else break
            } else break
        }
        val digits = s.substring(start, i).filter { it.isDigit() }
        var ok = digits.length in MIN_DIGITS..MAX_DIGITS
        // "829-114": hyphen groups are code-sized; a phone-like "1-800-1234" or "1234-56" is not a code.
        if (ok && hyphen && lens.any { it !in 3..5 }) ok = false
        // A comma or a decimal point right after the run means it is part of a bigger number (12,345).
        if (ok && i + 1 < s.length && (s[i] == ',' || s[i] == '.') && s[i + 1].isDigit()) ok = false
        // A run that continues an earlier number (the "345" of "12,345") is not a code on its own.
        if (ok && start >= 2 && (s[start - 1] == ',' || s[start - 1] == '.') && s[start - 2].isDigit()) ok = false
        return Run(start, i, digits, ok)
    }

    private fun digitsAt(s: String, from: Int): Int {
        var i = from
        while (i < s.length && s[i].isDigit()) i++
        return i - from
    }

    private fun hasNotOtpWord(text: String): Boolean = WORD.findAll(text).any { it.value.lowercase() in NOT_OTP_CONTEXT }

    private fun excludedBefore(s: String, start: Int): Boolean = wordBefore(s, start)?.let { it in NOT_OTP_CONTEXT } == true

    /** The word just before [end], skipping spaces and punctuation. */
    private fun wordBefore(s: String, end: Int): String? {
        var i = end - 1
        while (i >= 0 && !s[i].isLetterOrDigit()) i--
        if (i < 0 || !s[i].isLetter()) return null
        val e = i + 1
        while (i >= 0 && s[i].isLetter()) i--
        return s.substring(i + 1, e).lowercase()
    }

    /** The word just after [start], skipping spaces and punctuation. */
    private fun wordAfter(s: String, start: Int): String? {
        var i = start
        while (i < s.length && !s[i].isLetterOrDigit()) i++
        if (i >= s.length || !s[i].isLetter()) return null
        val b = i
        while (i < s.length && s[i].isLetter()) i++
        return s.substring(b, i).lowercase()
    }
}
