package org.nextgen.launcher.features.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorTest {
    private fun calc(input: String): String? = (Calculator.evaluate(input) as? Calculator.Result.Value)?.text

    @Test
    fun arithmeticFollowsPrecedenceAndBrackets() {
        assertEquals("6", calc("1+2+3"))
        assertEquals("7", calc("1 + 2 * 3"))
        assertEquals("9", calc("(1 + 2) * 3"))
        assertEquals("-2", calc("-5+3"))
        assertEquals("0.3", calc("0.1+0.2"))
        assertEquals("0.0001", calc("0.001*0.1"))
        assertEquals("0.333333333333333", calc("1/3"))
    }

    @Test
    fun powersAndRoots() {
        assertEquals("12", calc("sqrt(144)"))
        assertEquals("8", calc("2^3"))
        assertEquals("-4", calc("-2^2"))
        assertEquals("0.25", calc("2^-2"))
        assertEquals("1.4142135623731", calc("sqrt(2)")?.take(15))
    }

    @Test
    fun percentages() {
        assertEquals("45", calc("15% of 300"))
        assertEquals("45", calc("15%*300"))
        assertEquals("220", calc("200 + 10%"))
        assertEquals("180", calc("200 - 10%"))
        assertEquals("1", calc("10 % 3"))
    }

    @Test
    fun largeIntegersStayExact() = assertEquals("99999999980000000001", calc("9999999999*9999999999"))

    @Test
    fun divisionByZeroIsReported() {
        assertEquals(Calculator.Result.DivisionByZero, Calculator.evaluate("5/0"))
        assertEquals(Calculator.Result.DivisionByZero, Calculator.evaluate("0^-1"))
    }

    @Test
    fun ordinaryTextIsNotACalculation() {
        for (text in listOf("42", "-7", "camera", "wi-fi", "5-", "1..2+3", "sqrt(-4)", "2048 game", "(".repeat(150) + "1")) {
            assertNull(text, Calculator.evaluate(text))
        }
    }
}
