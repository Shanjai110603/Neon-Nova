package org.nextgen.launcher.features.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnitConverterTest {
    @Test
    fun converts() {
        for ((input, expected) in mapOf(
            "10 km to miles" to "6.213712 mi",
            "5ft in cm" to "152.4 cm",
            "1,000 g to kg" to "1 kg",
            "32 F to C" to "0 °C",
            "-40 c in f" to "-40 °F",
            "0 c to kelvin" to "273.15 K",
            "100 km/h to mph" to "62.13712 mph",
            "2 hours in min" to "120 min",
            "12 in to in" to "12 in"
        )) assertEquals(input, expected, UnitConverter.convert(input))
    }

    @Test
    fun ignoresOtherText() {
        for (input in listOf("", "10 km", "km to miles", "10 km to kg", "10 apples to pears", "play music in car")) {
            assertNull(input, UnitConverter.convert(input))
        }
    }
}
