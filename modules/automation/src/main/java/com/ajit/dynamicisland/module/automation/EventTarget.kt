package com.ajit.dynamicisland.module.automation

/**
 * Rules for the one app that receives island events (tool taps, card buttons and typed replies).
 * Events are sent as explicit, package-targeted broadcasts so no other app can listen for the text.
 */
object EventTarget {
    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

    /** A valid Android package name from [input] (trimmed), or null if it isn't one. */
    fun parse(input: String?): String? = input?.trim()?.takeIf { PACKAGE.matches(it) }
}
