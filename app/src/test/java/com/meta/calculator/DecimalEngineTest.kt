package com.meta.calculator

import org.junit.Assert.assertEquals
import org.junit.Test

class DecimalEngineTest {
    @Test fun additionIsExact() {
        assertEquals("0.3", DecimalEngine.format(DecimalEngine.eval("0.1+0.2")))
    }

    @Test fun multiplicationIsExact() {
        assertEquals("0.02", DecimalEngine.format(DecimalEngine.eval("0.1×0.2")))
    }

    @Test fun divisionUsesDecimal128Precision() {
        val result = DecimalEngine.eval("1÷3")
        assertEquals(34, result.precision())
        assertEquals("0.3333333333333333333333333333333333", DecimalEngine.format(result))
    }

    @Test fun supportsUnarySignsAndParentheses() {
        assertEquals("7", DecimalEngine.format(DecimalEngine.eval("-(2-9)")))
        assertEquals("20", DecimalEngine.format(DecimalEngine.eval("2(3+7)")))
    }

    @Test fun supportsContextualPercent() {
        assertEquals("200+20", DecimalEngine.applyPercent("200+10"))
        assertEquals("200+20", DecimalEngine.applyPercent("200+(10)"))
        assertEquals("0.1", DecimalEngine.applyPercent("10"))
        assertEquals("200-20", DecimalEngine.applyPercent("200-(10)"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsScientificFunctions() { DecimalEngine.eval("sin(90)") }

    @Test(expected = ArithmeticException::class)
    fun rejectsDivisionByZero() { DecimalEngine.eval("1÷0") }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsExcessiveParenthesisNesting() {
        DecimalEngine.eval("(".repeat(65) + "1" + ")".repeat(65))
    }
}
