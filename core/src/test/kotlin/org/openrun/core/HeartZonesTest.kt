package org.openrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeartZonesTest {
    @Test fun theMaximumFollowsTanaka() {
        assertEquals(187, HeartZones.maxHr(30))
        assertEquals(180, HeartZones.maxHr(40))
    }

    @Test fun fiveZonesAsAShareOfTheMaximum() {
        val max = 200
        assertEquals(1, HeartZones.zone(100, max)) // 50 %
        assertEquals(2, HeartZones.zone(120, max)) // 60 %: the bound belongs to the zone above
        assertEquals(3, HeartZones.zone(150, max))
        assertEquals(4, HeartZones.zone(170, max))
        assertEquals(5, HeartZones.zone(185, max))
        assertEquals(5, HeartZones.zone(230, max)) // above the estimate: still zone 5
    }

    @Test fun noZoneWithoutAReading() {
        assertNull(HeartZones.zone(null, 190))
        assertNull(HeartZones.zone(0, 190))
    }
}
