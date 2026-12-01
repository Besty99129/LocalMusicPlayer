package com.example.music.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionsTest {

    @Test
    fun comparesNumericallyNotAlphabetically() {
        assertTrue(Versions.isNewer("0.10.0", "0.9.9"))
        assertFalse(Versions.isNewer("0.9.9", "0.10.0"))
    }

    @Test
    fun ignoresTagPrefixAndSuffix() {
        assertEquals(0, Versions.compare("v1.2.3", "1.2.3"))
        assertEquals(0, Versions.compare("1.2.3-debug", "1.2.3"))
    }

    @Test
    fun missingPartsCountAsZero() {
        assertEquals(0, Versions.compare("1.2", "1.2.0"))
        assertTrue(Versions.isNewer("1.2.1", "1.2"))
    }

    @Test
    fun sameVersionIsNotNewer() {
        assertFalse(Versions.isNewer("0.3.0", "0.3.0"))
    }
}
