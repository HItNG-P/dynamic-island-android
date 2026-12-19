package com.ajit.dynamicisland.module.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EventTargetTest {
    @Test fun acceptsAutomationAppPackages() {
        assertEquals("net.dinglisch.android.taskerm", EventTarget.parse(" net.dinglisch.android.taskerm "))
        assertEquals("com.arlosoft.macrodroid", EventTarget.parse("com.arlosoft.macrodroid"))
        assertEquals("com.llamalab.automate", EventTarget.parse("com.llamalab.automate"))
        assertEquals("com.example.my_app2", EventTarget.parse("com.example.my_app2"))
        assertEquals("a.b", EventTarget.parse("a.b"))
    }

    @Test fun rejectsAnythingThatIsNotAPackage() {
        assertNull(EventTarget.parse(null))
        assertNull(EventTarget.parse(""))
        assertNull(EventTarget.parse("   "))
        assertNull(EventTarget.parse("tasker"))
        assertNull(EventTarget.parse("net.dinglisch.android.taskerm/evil"))
        assertNull(EventTarget.parse("net.dinglisch.android.taskerm; rm -rf"))
        assertNull(EventTarget.parse("net..tasker"))
        assertNull(EventTarget.parse(".net.tasker"))
        assertNull(EventTarget.parse("net.tasker."))
        assertNull(EventTarget.parse("1net.tasker"))
        assertNull(EventTarget.parse("net.task-er"))
    }
}
