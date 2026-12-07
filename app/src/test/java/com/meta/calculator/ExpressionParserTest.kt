package com.meta.calculator

import org.junit.Assert.assertEquals
import org.junit.Test

class MathEngineTest {
    @Test fun respectsOperatorPrecedence() {
        assertEquals(14.0, MathEngine.eval("2+3×4"), 0.0000001)
        assertEquals(2.0, MathEngine.eval("8÷4+0"), 0.0000001)
        assertEquals(-4.0, MathEngine.eval("-2^2"), 0.0000001)
        assertEquals(0.25, MathEngine.eval("2^-2"), 0.0000001)
        assertEquals(512.0, MathEngine.eval("2^3^2"), 0.0000001)
    }

    @Test fun supportsUnarySigns() {
        assertEquals(-7.0, MathEngine.eval("-3-4"), 0.0000001)
        assertEquals(7.0, MathEngine.eval("-(2-9)"), 0.0000001)
        assertEquals(-12.0, MathEngine.eval("3×-4"), 0.0000001)
        assertEquals(12.0, MathEngine.eval("--12"), 0.0000001)
    }

    @Test fun supportsParenthesesAndDecimals() {
        assertEquals(20.0, MathEngine.eval("(2+3)×4"), 0.0000001)
        assertEquals(3.75, MathEngine.eval("1.5+2.25"), 0.0000001)
        assertEquals(0.5, MathEngine.eval(".5"), 0.0000001)
        assertEquals(6.0, MathEngine.eval("2(1+2)"), 0.0000001)
    }

    @Test fun supportsScientificFunctionsAndConstants() {
        assertEquals(1.0, MathEngine.eval("sin(pi/2)"), 0.0000001)
        assertEquals(9.0, MathEngine.eval("sqrt(81)"), 0.0000001)
        assertEquals(8.0, MathEngine.eval("2^3"), 0.0000001)
        assertEquals(Math.E, MathEngine.eval("exp(1)"), 0.0000001)
        assertEquals(2.0, MathEngine.eval("log(100)"), 0.0000001)
        assertEquals(2.0 * Math.PI, MathEngine.eval("2pi"), 0.0000001)
        assertEquals(6.0, MathEngine.eval("2sqrt(9)"), 0.0000001)
    }

    @Test fun supportsDegreeAndRadianModes() {
        assertEquals(1.0, MathEngine.eval("sin(90)", AngleUnit.DEGREES), 0.0000001)
        assertEquals(1.0, MathEngine.eval("sin(pi/2)", AngleUnit.RADIANS), 0.0000001)
        assertEquals(90.0, MathEngine.eval("asin(1)", AngleUnit.DEGREES), 0.0000001)
        assertEquals(Math.PI / 2.0, MathEngine.eval("asin(1)", AngleUnit.RADIANS), 0.0000001)
        assertEquals(0.0, MathEngine.eval("cos(90)", AngleUnit.DEGREES), 0.0000001)
    }

    @Test fun percentUsesArithmeticContext() {
        assertEquals("200+20", MathEngine.applyPercent("200+10"))
        assertEquals(220.0, MathEngine.eval(MathEngine.applyPercent("200+10")), 0.0000001)
        assertEquals(180.0, MathEngine.eval(MathEngine.applyPercent("200-10")), 0.0000001)
        assertEquals(20.0, MathEngine.eval(MathEngine.applyPercent("200×10")), 0.0000001)
        assertEquals(0.1, MathEngine.eval(MathEngine.applyPercent("10")), 0.0000001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsExpressionsLongerThanLimit() {
        MathEngine.eval("1".repeat(513))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedExpression() { MathEngine.eval("2++×3") }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnclosedParenthesis() { MathEngine.eval("(2+3") }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownFunction() { MathEngine.eval("hack(1)") }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsExcessiveNesting() {
        MathEngine.eval("(".repeat(65) + "1" + ")".repeat(65))
    }

    @Test fun formatsDecimalResultsWithoutScientificNotation() {
        assertEquals("2", stripTrailingZeros(2.0))
        assertEquals("2.5", stripTrailingZeros(2.5000))
        assertEquals("0.0000001", stripTrailingZeros(0.0000001))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsIncompleteOperatorAtEnd() { MathEngine.eval("5-") }

    @Test fun divisionByZeroProducesNonFiniteValueForUiToHandle() {
        assertEquals(true, MathEngine.eval("1÷0").isInfinite())
    }
}
