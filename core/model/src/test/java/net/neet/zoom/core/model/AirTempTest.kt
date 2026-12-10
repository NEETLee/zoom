package net.neet.zoom.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AirTempTest {
    @Test
    fun normalDegrees() {
        assertEquals(24, normalizeAirTemperature("24"))
        assertEquals(25, normalizeAirTemperature("25.0"))
        assertEquals(26, normalizeAirTemperature("26°"))
        assertEquals(18, normalizeAirTemperature("LO"))
        assertEquals(32, normalizeAirTemperature("HI"))
        assertEquals(18, normalizeAirTemperature("17.5"))
        assertEquals(32, normalizeAirTemperature("32.5"))
    }

    @Test
    fun tenthsEncodedDegrees() {
        assertEquals(24, normalizeAirTemperature("240"))
        assertEquals(25, normalizeAirTemperature("250"))
        assertEquals(22, normalizeAirTemperature("220"))
        assertEquals(25, normalizeAirTemperature("245"))
    }

    @Test
    fun invalidSentinelsFallBackInsteadOfClampingTo32() {
        assertNull(normalizeAirTemperature("-40"))
        assertNull(normalizeAirTemperature("0"))
        assertNull(normalizeAirTemperature("63.5"))
        assertNull(normalizeAirTemperature("127"))
        assertNull(normalizeAirTemperature("255"))
        assertNull(normalizeAirTemperature(""))

        assertEquals("24" to "0", splitAirTemperature("-40"))
        assertEquals("24" to "0", splitAirTemperature("63.5"))
        assertEquals("24" to "0", splitAirTemperature("255"))
        assertEquals("", VehicleSnapshot(airConditioningSetTemperature = "-40").airTempText)
        assertEquals("", VehicleSnapshot(airConditioningSetTemperature = "255").airTempText)
        assertEquals("24", VehicleSnapshot(airConditioningSetTemperature = "240").airTempText)
    }
}
