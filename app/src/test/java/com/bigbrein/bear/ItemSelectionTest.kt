package com.bigbrein.bear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ItemSelectionTest {
    @Test fun formatsRanges() {
        assertEquals("1-3,7,9-10", ItemSelection.format(setOf(10, 1, 3, 2, 7, 9)))
        assertEquals("", ItemSelection.format(emptySet()))
    }

    @Test fun parsesRangesAndClampsToCount() {
        assertEquals(setOf(1, 2, 3, 7), ItemSelection.parse("1-3, 7", 20))
        assertEquals(setOf(18, 19, 20), ItemSelection.parse("18-", 20))
        assertEquals(setOf(19, 20), ItemSelection.parse("19-2000000000", 20))
        assertEquals(emptySet<Int>(), ItemSelection.parse("50", 20))
        assertEquals(emptySet<Int>(), ItemSelection.parse("50-", 20))
    }

    @Test fun rejectsInvalidText() {
        for (bad in listOf("", ",", "abc", "0", "5-2", "-3", "1-2-3", "99999999999")) {
            assertNull(bad, ItemSelection.parse(bad, 20))
        }
    }

    @Test fun roundTrips() {
        val items = setOf(1, 4, 5, 6, 12)
        assertEquals(items, ItemSelection.parse(ItemSelection.format(items), 12))
    }
}
