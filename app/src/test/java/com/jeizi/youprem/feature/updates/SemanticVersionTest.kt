package com.jeizi.youprem.feature.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticVersionTest {

    @Test
    fun parsesValidStableTagsWithAndWithoutVPrefix() {
        assertEquals(SemanticVersion(1, 0, 0), SemanticVersion.parse("v1.0.0"))
        assertEquals(SemanticVersion(1, 10, 2), SemanticVersion.parse("1.10.2"))
    }

    @Test
    fun rejectsPrereleaseAndMalformedTags() {
        assertNull(SemanticVersion.parse("v1.1.0-beta.1"))
        assertNull(SemanticVersion.parse("v1.1"))
        assertNull(SemanticVersion.parse("release-2026"))
        assertNull(SemanticVersion.parse(""))
        assertNull(SemanticVersion.parse(null))
    }

    @Test
    fun comparesNumericallyNotLexicographically() {
        val v190 = SemanticVersion(1, 9, 0)
        val v1100 = SemanticVersion(1, 10, 0)
        val v200 = SemanticVersion(2, 0, 0)

        assertTrue(v1100 > v190)
        assertTrue(v200 > v1100)
        assertEquals(0, SemanticVersion(1, 0, 0).compareTo(SemanticVersion(1, 0, 0)))
    }
}
