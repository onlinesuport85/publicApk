package com.example.ui

import androidx.lifecycle.ViewModel
import com.example.engine.AngleUnit
import com.example.engine.CalculatorEngine
import com.example.engine.EvalResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.math.BigDecimal

data class HistoryEntry(
    val id: Long,
    val expression: String,
    val formattedResult: String,
    val rawResult: String
)

data class CalculatorUiState(
    val expression: String = "",
    val livePreview: String = "",
    val errorMessage: String? = null,
    val justEvaluated: Boolean = false,
    val angleUnit: AngleUnit = AngleUnit.DEG,
    val isScientificExpanded: Boolean = false,
    val isDarkTheme: Boolean = true,
    val isHistoryOpen: Boolean = false,
    val memoryValue: BigDecimal = BigDecimal.ZERO,
    val hasMemory: Boolean = false,
    val history: List<HistoryEntry> = emptyList()
)

class CalculatorViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(CalculatorUiState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    private var nextHistoryId = 1L

    private val functionTokens = listOf("asin(", "acos(", "atan(", "sin(", "cos(", "tan(", "log(", "ln(", "√(")
    private val operators = setOf('+', '−', '×', '÷', '^')

    fun onDigit(digit: String) {
        _uiState.update { state ->
            val base = if (state.justEvaluated) "" else state.expression
            val updated = if (base == "0" && digit != ".") digit else base + digit
            recalculate(state.copy(expression = updated, justEvaluated = false, errorMessage = null))
        }
    }

    fun onDecimalPoint() {
        _uiState.update { state ->
            val base = if (state.justEvaluated) "" else state.expression
            val currentSegment = extractTrailingNumber(base)
            if (currentSegment.contains('.')) {
                return@update state
            }
            val updated = when {
                base.isEmpty() || base.last() in operators || base.last() == '(' -> "${base}0."
                base.last() == ')' || base.last() == 'π' || base.last() == 'e' || base.last() == '%' || base.last() == '!' ->
                    "${base}×0."
                else -> "$base."
            }
            recalculate(state.copy(expression = updated, justEvaluated = false, errorMessage = null))
        }
    }

    fun onOperator(op: Char) {
        _uiState.update { state ->
            val current = state.expression
            if (current.isEmpty()) {
                return@update if (op == '−') {
                    recalculate(state.copy(expression = "−", justEvaluated = false, errorMessage = null))
                } else {
                    state
                }
            }
            val last = current.last()
            val updated = when {
                last in operators -> {
                    if (op == '−' && last != '−' && last != '+') {
                        "$current$op"
                    } else {
                        current.dropLast(1) + op
                    }
                }
                last == '(' -> {
                    if (op == '−') "$current$op" else current
                }
                else -> "$current$op"
            }
            recalculate(state.copy(expression = updated, justEvaluated = false, errorMessage = null))
        }
    }

    fun onParenthesisToggle() {
        _uiState.update { state ->
            val base = if (state.justEvaluated) "" else state.expression
            val openCount = base.count { it == '(' }
            val closeCount = base.count { it == ')' }
            val last = base.lastOrNull()
            val shouldClose = openCount > closeCount &&
                last != null &&
                (last.isDigit() || last == ')' || last == 'π' || last == 'e' || last == '%' || last == '!')
            val updated = if (shouldClose) "$base)" else "$base("
            recalculate(state.copy(expression = updated, justEvaluated = false, errorMessage = null))
        }
    }

    fun onFunction(funcWithParen: String) {
        _uiState.update { state ->
            val base = if (state.justEvaluated) "" else state.expression
            recalculate(
                state.copy(
                    expression = base + funcWithParen,
                    justEvaluated = false,
                    errorMessage = null
                )
            )
        }
    }

    fun onConstant(symbol: String) {
        _uiState.update { state ->
            val base = if (state.justEvaluated) "" else state.expression
            recalculate(
                state.copy(
                    expression = base + symbol,
                    justEvaluated = false,
                    errorMessage = null
                )
            )
        }
    }

    fun onPercent() {
        _uiState.update { state ->
            val current = state.expression
            val last = current.lastOrNull() ?: return@update state
            if (last.isDigit() || last == ')' || last == 'π' || last == 'e') {
                recalculate(
                    state.copy(
                        expression = "$current%",
                        justEvaluated = false,
                        errorMessage = null
                    )
                )
            } else {
                state
            }
        }
    }

    fun onFactorial() {
        _uiState.update { state ->
            val current = state.expression
            val last = current.lastOrNull() ?: return@update state
            if (last.isDigit() || last == ')') {
                recalculate(
                    state.copy(
                        expression = "$current!",
                        justEvaluated = false,
                        errorMessage = null
                    )
                )
            } else {
                state
            }
        }
    }

    fun onToggleSign() {
        _uiState.update { state ->
            val expr = state.expression
            if (expr.isEmpty()) {
                return@update recalculate(state.copy(expression = "−", justEvaluated = false, errorMessage = null))
            }
            if (expr.startsWith("−") && expr.drop(1).none { it in operators }) {
                return@update recalculate(
                    state.copy(expression = expr.drop(1), justEvaluated = false, errorMessage = null)
                )
            }
            if (expr.endsWith("(−")) {
                return@update recalculate(
                    state.copy(expression = expr.dropLast(2), justEvaluated = false, errorMessage = null)
                )
            }
            val last = expr.last()
            val updated = if (last.isDigit() || last == '.') {
                val idx = expr.indexOfLast { !it.isDigit() && it != '.' }
                val prefix = expr.substring(0, idx + 1)
                val numberPart = expr.substring(idx + 1)
                if (prefix.endsWith("(−")) {
                    prefix.dropLast(2) + numberPart
                } else if (prefix == "−" && idx == 0) {
                    numberPart
                } else {
                    "$prefix(−$numberPart"
                }
            } else {
                "$expr(−"
            }
            recalculate(state.copy(expression = updated, justEvaluated = false, errorMessage = null))
        }
    }

    fun onBackspace() {
        _uiState.update { state ->
            if (state.justEvaluated) {
                return@update recalculate(state.copy(expression = "", justEvaluated = false, errorMessage = null))
            }
            val expr = state.expression
            if (expr.isEmpty()) return@update state

            val matchedFunc = functionTokens.firstOrNull { expr.endsWith(it) }
            val updated = if (matchedFunc != null) {
                expr.dropLast(matchedFunc.length)
            } else {
                expr.dropLast(1)
            }
            recalculate(state.copy(expression = updated, justEvaluated = false, errorMessage = null))
        }
    }

    fun onClearAll() {
        _uiState.update { state ->
            state.copy(
                expression = "",
                livePreview = "",
                errorMessage = null,
                justEvaluated = false
            )
        }
    }

    fun onEquals() {
        _uiState.update { state ->
            val expr = state.expression.trim()
            if (expr.isEmpty()) return@update state

            when (val result = CalculatorEngine.evaluate(expr, state.angleUnit, autoCloseParentheses = true)) {
                is EvalResult.Success -> {
                    val raw = CalculatorEngine.formatRaw(result.value)
                    val entry = HistoryEntry(
                        id = nextHistoryId++,
                        expression = expr,
                        formattedResult = result.formatted,
                        rawResult = raw
                    )
                    val updatedHistory = if (expr == raw || expr == result.formatted) {
                        state.history
                    } else {
                        (listOf(entry) + state.history).take(50)
                    }
                    state.copy(
                        expression = raw,
                        livePreview = result.formatted,
                        errorMessage = null,
                        justEvaluated = true,
                        history = updatedHistory
                    )
                }
                is EvalResult.Error -> {
                    state.copy(errorMessage = result.message)
                }
                EvalResult.Empty -> state
            }
        }
    }

    fun onMemoryClear() {
        _uiState.update { it.copy(memoryValue = BigDecimal.ZERO, hasMemory = false) }
    }

    fun onMemoryRecall() {
        _uiState.update { state ->
            if (!state.hasMemory) return@update state
            val raw = CalculatorEngine.formatRaw(state.memoryValue)
            val base = if (state.justEvaluated) "" else state.expression
            recalculate(state.copy(expression = base + raw, justEvaluated = false, errorMessage = null))
        }
    }

    fun onMemoryAdd() {
        _uiState.update { state ->
            val value = resolveCurrentValue(state) ?: return@update state
            val updated = state.memoryValue.add(value)
            state.copy(memoryValue = updated, hasMemory = true)
        }
    }

    fun onMemorySubtract() {
        _uiState.update { state ->
            val value = resolveCurrentValue(state) ?: return@update state
            val updated = state.memoryValue.subtract(value)
            state.copy(memoryValue = updated, hasMemory = true)
        }
    }

    fun onToggleAngleUnit() {
        _uiState.update { state ->
            val next = if (state.angleUnit == AngleUnit.DEG) AngleUnit.RAD else AngleUnit.DEG
            recalculate(state.copy(angleUnit = next))
        }
    }

    fun onToggleScientific() {
        _uiState.update { it.copy(isScientificExpanded = !it.isScientificExpanded) }
    }

    fun onToggleTheme() {
        _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun onSetHistoryOpen(open: Boolean) {
        _uiState.update { it.copy(isHistoryOpen = open) }
    }

    fun onSelectHistoryEntry(entry: HistoryEntry) {
        _uiState.update { state ->
            recalculate(
                state.copy(
                    expression = entry.rawResult,
                    justEvaluated = false,
                    errorMessage = null,
                    isHistoryOpen = false
                )
            )
        }
    }

    fun onClearHistory() {
        _uiState.update { it.copy(history = emptyList()) }
    }

    private fun resolveCurrentValue(state: CalculatorUiState): BigDecimal? {
        return when (val res = CalculatorEngine.evaluate(state.expression, state.angleUnit, autoCloseParentheses = true)) {
            is EvalResult.Success -> res.value
            else -> null
        }
    }

    private fun recalculate(state: CalculatorUiState): CalculatorUiState {
        if (state.expression.isBlank()) {
            return state.copy(livePreview = "", errorMessage = null)
        }
        return when (val preview = CalculatorEngine.evaluate(state.expression, state.angleUnit, autoCloseParentheses = true)) {
            is EvalResult.Success -> state.copy(livePreview = preview.formatted, errorMessage = null)
            is EvalResult.Error -> state.copy(livePreview = "", errorMessage = null)
            EvalResult.Empty -> state.copy(livePreview = "", errorMessage = null)
        }
    }

    private fun extractTrailingNumber(expr: String): String {
        val idx = expr.indexOfLast { !it.isDigit() && it != '.' }
        return expr.substring(idx + 1)
    }
}
