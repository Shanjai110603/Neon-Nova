package org.nextgen.launcher.features.search

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Converts text such as "10 km to miles" or "72 f in c". */
object UnitConverter {
    private enum class Kind { LENGTH, MASS, VOLUME, SPEED, DATA, TIME, AREA, TEMPERATURE }

    /** Value in the base unit = value * factor + offset. */
    private class Unit(val symbol: String, val kind: Kind, val factor: Double, val offset: Double = 0.0)

    private val units: Map<String, Unit> = buildMap {
        fun add(kind: Kind, symbol: String, factor: Double, vararg names: String, offset: Double = 0.0) {
            val unit = Unit(symbol, kind, factor, offset)
            for (name in names) put(name, unit)
            put(symbol.lowercase(), unit)
        }
        add(Kind.LENGTH, "mm", 0.001, "millimetre", "millimetres", "millimeter", "millimeters")
        add(Kind.LENGTH, "cm", 0.01, "centimetre", "centimetres", "centimeter", "centimeters")
        add(Kind.LENGTH, "m", 1.0, "metre", "metres", "meter", "meters")
        add(Kind.LENGTH, "km", 1000.0, "kilometre", "kilometres", "kilometer", "kilometers", "kms")
        add(Kind.LENGTH, "in", 0.0254, "inch", "inches")
        add(Kind.LENGTH, "ft", 0.3048, "foot", "feet")
        add(Kind.LENGTH, "yd", 0.9144, "yard", "yards")
        add(Kind.LENGTH, "mi", 1609.344, "mile", "miles")
        add(Kind.MASS, "mg", 1e-6, "milligram", "milligrams")
        add(Kind.MASS, "g", 0.001, "gram", "grams")
        add(Kind.MASS, "kg", 1.0, "kilogram", "kilograms", "kilo", "kilos", "kgs")
        add(Kind.MASS, "oz", 0.028349523125, "ounce", "ounces")
        add(Kind.MASS, "lb", 0.45359237, "pound", "pounds", "lbs")
        add(Kind.MASS, "t", 1000.0, "tonne", "tonnes")
        add(Kind.VOLUME, "ml", 0.001, "millilitre", "millilitres", "milliliter", "milliliters")
        add(Kind.VOLUME, "l", 1.0, "litre", "litres", "liter", "liters")
        add(Kind.VOLUME, "US gal", 3.785411784, "gal", "gallon", "gallons")
        add(Kind.VOLUME, "US cups", 0.2365882365, "cup", "cups")
        add(Kind.SPEED, "km/h", 1 / 3.6, "kmh", "kph")
        add(Kind.SPEED, "mph", 0.44704)
        add(Kind.SPEED, "m/s", 1.0)
        add(Kind.DATA, "KB", 1e3, "kilobytes")
        add(Kind.DATA, "MB", 1e6, "megabytes")
        add(Kind.DATA, "GB", 1e9, "gigabytes")
        add(Kind.DATA, "TB", 1e12, "terabytes")
        add(Kind.TIME, "s", 1.0, "sec", "second", "seconds")
        add(Kind.TIME, "min", 60.0, "mins", "minute", "minutes")
        add(Kind.TIME, "h", 3600.0, "hr", "hrs", "hour", "hours")
        add(Kind.TIME, "days", 86400.0, "day")
        add(Kind.TIME, "weeks", 604800.0, "week")
        add(Kind.AREA, "m²", 1.0, "m2", "sqm")
        add(Kind.AREA, "ft²", 0.09290304, "ft2", "sqft")
        add(Kind.AREA, "acres", 4046.8564224, "acre")
        add(Kind.AREA, "ha", 10000.0, "hectare", "hectares")
        add(Kind.TEMPERATURE, "°C", 1.0, "c", "celsius")
        add(Kind.TEMPERATURE, "°F", 5 / 9.0, "f", "fahrenheit", offset = -160 / 9.0)
        add(Kind.TEMPERATURE, "K", 1.0, "kelvin", offset = -273.15)
    }

    private val pattern = Regex("""(-?\d{1,15}(?:\.\d{1,10})?)\s*(\S+)\s+(?:to|in|as|=)\s+(\S+)""")

    /** Returns null when [input] is not a conversion between two units of the same kind. */
    fun convert(input: String): String? {
        val (amount, fromName, toName) = pattern.matchEntire(input.trim().lowercase().replace(",", ""))?.destructured ?: return null
        val from = units[fromName] ?: return null
        val to = units[toName] ?: return null
        if (from.kind != to.kind) return null
        val value = (amount.toDouble() * from.factor + from.offset - to.offset) / to.factor
        // Cuts off floating-point noise first, so that 32 °F is 0 and not 1E-15.
        val rounded = BigDecimal(value).setScale(10, RoundingMode.HALF_UP).round(MathContext(7)).stripTrailingZeros()
        return "${if (rounded.signum() == 0) "0" else rounded.toPlainString()} ${to.symbol}"
    }
}
