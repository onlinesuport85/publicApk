package com.example

import com.example.engine.AngleUnit
import com.example.engine.CalculatorEngine
import com.example.engine.EvalResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorEngineTest {

    @Test
    fun exactDecimalArithmetic_avoidsFloatingPointDrift() {
        val result = CalculatorEngine.evaluate("0.1+0.2")
        assertTrue(result is EvalResult.Success)
        assertEquals("0.3", (result as EvalResult.Success).formatted)
    }

    @Test
    fun orderOfOperations_andParentheses() {
        val result = CalculatorEngine.evaluate("2+3×4−(6÷2)")
        assertTrue(result is EvalResult.Success)
        assertEquals("11", (result as EvalResult.Success).formatted)
    }

    @Test
    fun percentageSemantics_additionAndStandalone() {
        val addPct = CalculatorEngine.evaluate("100+10%")
        assertTrue(addPct is EvalResult.Success)
        assertEquals("110", (addPct as EvalResult.Success).formatted)

        val standalonePct = CalculatorEngine.evaluate("50%")
        assertTrue(standalonePct is EvalResult.Success)
        assertEquals("0.5", (standalonePct as EvalResult.Success).formatted)
    }

    @Test
    fun scientificFunctions_degAndRadAndFactorial() {
        val sin30 = CalculatorEngine.evaluate("sin(30)", AngleUnit.DEG)
        assertTrue(sin30 is EvalResult.Success)
        assertEquals("0.5", (sin30 as EvalResult.Success).formatted)

        val fact5 = CalculatorEngine.evaluate("5!")
        assertTrue(fact5 is EvalResult.Success)
        assertEquals("120", (fact5 as EvalResult.Success).formatted)

        val implicitMult = CalculatorEngine.evaluate("2(3+4)")
        assertTrue(implicitMult is EvalResult.Success)
        assertEquals("14", (implicitMult as EvalResult.Success).formatted)
    }

    @Test
    fun divisionByZero_returnsFriendlyError() {
        val result = CalculatorEngine.evaluate("42÷0")
        assertTrue(result is EvalResult.Error)
        assertEquals("Cannot divide by zero", (result as EvalResult.Error).message)
    }
}
