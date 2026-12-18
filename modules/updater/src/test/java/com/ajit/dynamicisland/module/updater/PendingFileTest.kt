package com.ajit.dynamicisland.module.updater

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test

class PendingFileTest {
    @Test fun updatesJsonCarriesTheVersionCode() {
        val apps = listOf(
            Release.App("com.ajit.dynamicisland.module.voice", "Meeting Notes", 5, "1.4.0", "Voice-v1.4.0.apk", "a".repeat(64), 10),
            Release.App("com.ajit.dynamicisland", "Dynamic Island", 17, "1.10.0", "DynamicIsland-v1.10.0.apk", "b".repeat(64), 20),
        )
        val arr = JSONArray(PendingFile.json(apps))
        assertEquals(2, arr.length())
        assertEquals("com.ajit.dynamicisland.module.voice", arr.getJSONObject(0).getString("package"))
        assertEquals("Meeting Notes", arr.getJSONObject(0).getString("name"))
        assertEquals(5L, arr.getJSONObject(0).getLong("versionCode"))
        assertEquals("1.4.0", arr.getJSONObject(0).getString("versionName"))
        assertEquals(17L, arr.getJSONObject(1).getLong("versionCode"))
        assertEquals("1.10.0", arr.getJSONObject(1).getString("versionName"))
    }
}
