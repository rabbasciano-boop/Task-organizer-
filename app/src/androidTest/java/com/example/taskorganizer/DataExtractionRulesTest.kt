package com.example.taskorganizer

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.xmlpull.v1.XmlPullParser

class DataExtractionRulesTest {
    // Keystore keys never migrate, so copied data would be unreadable; settings, PIN hash and sign-in state must not leave the phone either.
    private val allDomains = setOf(
        "root", "file", "database", "sharedpref", "external",
        "device_root", "device_file", "device_database", "device_sharedpref"
    )

    @Test fun cloudBackupAndDeviceTransferExcludeEveryDomain() {
        val parser = InstrumentationRegistry.getInstrumentation().targetContext.resources.getXml(R.xml.data_extraction_rules)
        val excluded = mutableMapOf<String, MutableSet<String>>()
        val included = mutableListOf<String>()
        var section: String? = null
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            when (parser.name) {
                "cloud-backup", "device-transfer" -> section = parser.name
                "exclude" -> if (parser.getAttributeValue(null, "path") == ".") {
                    excluded.getOrPut(section!!) { mutableSetOf() } += parser.getAttributeValue(null, "domain")
                }
                "include" -> included += "$section:${parser.getAttributeValue(null, "domain")}"
            }
        }
        assertEquals(emptyList<String>(), included)
        assertEquals(allDomains, excluded["cloud-backup"].orEmpty())
        assertEquals(allDomains, excluded["device-transfer"].orEmpty())
    }
}
