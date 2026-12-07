package com.meta.calculator

import org.junit.Assert.assertEquals
import org.junit.Test

class ExpressionParserTest {
    @Test fun respectsOperatorPrecedence() {
        assertEquals(14.0, ExpressionParser.eval("2+3×4"), 0.0000001)
        assertEquals(2.0, ExpressionParser.eval("8÷4+0"), 0.0000001)
        assertEquals(-4.0, ExpressionParser.eval("-2^2"), 0.0000001)
        assertEquals(0.25, ExpressionParser.eval("2^-2"), 0.0000001)
        assertEquals(512.0, ExpressionParser.eval("2^3^2"), 0.0000001)
    }

    @Test fun supportsUnarySigns() {
        assertEquals(-7.0, ExpressionParser.eval("-3-4"), 0.0000001)
        assertEquals(7.0, ExpressionParser.eval("-(2-9)"), 0.0000001)
        assertEquals(-12.0, ExpressionParser.eval("3×-4"), 0.0000001)
        assertEquals(12.0, ExpressionParser.eval("--12"), 0.0000001)
    }

    @Test fun supportsParenthesesAndDecimals() {
        assertEquals(20.0, ExpressionParser.eval("(2+3)×4"), 0.0000001)
        assertEquals(3.75, ExpressionParser.eval("1.5+2.25"), 0.0000001)
        assertEquals(0.5, ExpressionParser.eval(".5"), 0.0000001)
        assertEquals(6.0, ExpressionParser.eval("2(1+2)"), 0.0000001)
    }

    @Test fun supportsScientificFunctionsAndConstants() {
        assertEquals(1.0, ExpressionParser.eval("sin(pi/2)"), 0.0000001)
        assertEquals(9.0, ExpressionParser.eval("sqrt(81)"), 0.0000001)
        assertEquals(8.0, ExpressionParser.eval("2^3"), 0.0000001)
        assertEquals(Math.E, ExpressionParser.eval("exp(1)"), 0.0000001)
        assertEquals(2.0, ExpressionParser.eval("log(100)"), 0.0000001)
        assertEquals(2.0 * Math.PI, ExpressionParser.eval("2pi"), 0.0000001)
        assertEquals(6.0, ExpressionParser.eval("2sqrt(9)"), 0.0000001)
    }

    @Test fun percentUsesArithmeticContext() {
        assertEquals("200+20", ExpressionParser.applyPercent("200+10"))
        assertEquals(220.0, ExpressionParser.eval(ExpressionParser.applyPercent("200+10")), 0.0000001)
        assertEquals(180.0, ExpressionParser.eval(ExpressionParser.applyPercent("200-10")), 0.0000001)
        assertEquals(20.0, ExpressionParser.eval(ExpressionParser.applyPercent("200×10")), 0.0000001)
        assertEquals(0.1, ExpressionParser.eval(ExpressionParser.applyPercent("10")), 0.0000001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedExpression() { ExpressionParser.eval("2++×3") }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnclosedParenthesis() { ExpressionParser.eval("(2+3") }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownFunction() { ExpressionParser.eval("hack(1)") }

    @Test fun formatsDecimalResultsWithoutScientificNotation() {
        assertEquals("2", stripTrailingZeros(2.0))
        assertEquals("2.5", stripTrailingZeros(2.5000))
        assertEquals("0.0000001", stripTrailingZeros(0.0000001))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsIncompleteOperatorAtEnd() { ExpressionParser.eval("5-") }

    @Test fun divisionByZeroProducesNonFiniteValueForUiToHandle() {
        assertEquals(true, ExpressionParser.eval("1÷0").isInfinite())
    }
}
