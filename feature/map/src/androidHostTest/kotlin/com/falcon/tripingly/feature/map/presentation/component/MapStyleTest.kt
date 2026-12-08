package com.falcon.tripingly.feature.map.presentation.component

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MapStyleTest {

    private val hideBuildings = Regex(""""featureType": "landscape\.man_made", "stylers": \[\{"visibility": "off"}]""")

    @Test
    fun `further out than the buildings' zoom both themes hide buildings, closer in they show`() {
        for (isDark in listOf(false, true)) {
            val without = mapStyle(isDark, showsBuildings = false)
            val with = mapStyle(isDark, showsBuildings = true)
            assertTrue(hideBuildings.containsMatchIn(without))
            assertFalse(hideBuildings.containsMatchIn(with))
            // One more rule, the rest the same, still one JSON list: the rule before it gets its comma.
            assertEquals(with.count { it == '{' } + 2, without.count { it == '{' })
            assertTrue(Regex("""}\s*,\s*\n\s*\{"featureType": "landscape\.man_made", "stylers"""").containsMatchIn(without))
        }
    }
}
