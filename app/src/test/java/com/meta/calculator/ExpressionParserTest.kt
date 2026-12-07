package com.meta.calculator

import org.junit.Assert.assertEquals
import org.junit.Test

class ExpressionParserTest {
    @Test fun respectsOperatorPrecedence() {
        assertEquals(14.0, ExpressionParser.eval("2+3×4"), 0.0000001)
        assertEquals(2.0, ExpressionParser.eval("8÷4+0"), 0.0000001)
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
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedExpression() {
        ExpressionParser.eval("2++×3")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnclosedParenthesis() {
        ExpressionParser.eval("(2+3")
    }

    @Test fun formatsDecimalResultsWithoutScientificNotation() {
        assertEquals("2", stripTrailingZeros(2.0))
        assertEquals("2.5", stripTrailingZeros(2.5000))
        assertEquals("0.0000001", stripTrailingZeros(0.0000001))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsIncompleteOperatorAtEnd() {
        ExpressionParser.eval("5-")
    }

    @Test fun divisionByZeroProducesNonFiniteValueForUiToHandle() {
        assertEquals(true, ExpressionParser.eval("1÷0").isInfinite())
    }
}
