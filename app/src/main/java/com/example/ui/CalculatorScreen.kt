package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.AngleUnit
import com.example.engine.CalculatorEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    uiState: CalculatorUiState,
    viewModel: CalculatorViewModel
) {
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.copied_snackbar)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            val isWideLayout = maxWidth >= 600.dp

            BackHandler(enabled = uiState.isHistoryOpen && !isWideLayout) {
                viewModel.onSetHistoryOpen(false)
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Primary Calculator Column
                Column(
                    modifier = Modifier
                        .weight(if (isWideLayout) 1.35f else 1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Top Toolbar
                    CalculatorTopBar(
                        angleUnit = uiState.angleUnit,
                        isScientific = uiState.isScientificExpanded,
                        isDarkTheme = uiState.isDarkTheme,
                        showHistoryButton = !isWideLayout,
                        historyCount = uiState.history.size,
                        onToggleScientific = viewModel::onToggleScientific,
                        onToggleAngleUnit = viewModel::onToggleAngleUnit,
                        onToggleHistory = { viewModel.onSetHistoryOpen(!uiState.isHistoryOpen) },
                        onToggleTheme = viewModel::onToggleTheme
                    )

                    // Display Deck
                    DisplayDeck(
                        expression = uiState.expression,
                        livePreview = uiState.livePreview,
                        errorMessage = uiState.errorMessage,
                        justEvaluated = uiState.justEvaluated,
                        hasMemory = uiState.hasMemory,
                        memoryLabel = CalculatorEngine.formatNumber(uiState.memoryValue),
                        angleLabel = if (uiState.angleUnit == AngleUnit.DEG) {
                            stringResource(R.string.angle_deg)
                        } else {
                            stringResource(R.string.angle_rad)
                        },
                        onCopyResult = {
                            val textToCopy = uiState.livePreview.ifBlank { uiState.expression }
                            if (textToCopy.isNotBlank()) {
                                clipboard.setText(AnnotatedString(textToCopy))
                                scope.launch {
                                    snackbarHostState.showSnackbar(copiedMessage)
                                }
                            }
                        },
                        modifier = Modifier.weight(if (uiState.isScientificExpanded) 0.28f else 0.34f)
                    )

                    // Memory & Backspace Quick Utility Strip
                    MemoryAndBackspaceRow(
                        hasMemory = uiState.hasMemory,
                        onMemoryClear = viewModel::onMemoryClear,
                        onMemoryRecall = viewModel::onMemoryRecall,
                        onMemoryAdd = viewModel::onMemoryAdd,
                        onMemorySubtract = viewModel::onMemorySubtract,
                        onBackspace = viewModel::onBackspace
                    )

                    // Animated Scientific Pad
                    AnimatedVisibility(
                        visible = uiState.isScientificExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        ScientificKeypadGrid(
                            angleUnit = uiState.angleUnit,
                            onToggleAngle = viewModel::onToggleAngleUnit,
                            onFunction = viewModel::onFunction,
                            onConstant = viewModel::onConstant,
                            onPower = { viewModel.onOperator('^') },
                            onFactorial = viewModel::onFactorial
                        )
                    }

                    // Main 5x4 Tactile Keypad
                    StandardKeypadGrid(
                        onDigit = viewModel::onDigit,
                        onDecimal = viewModel::onDecimalPoint,
                        onOperator = viewModel::onOperator,
                        onEquals = viewModel::onEquals,
                        onClear = viewModel::onClearAll,
                        onParens = viewModel::onParenthesisToggle,
                        onPercent = viewModel::onPercent,
                        onToggleSign = viewModel::onToggleSign,
                        modifier = Modifier.weight(if (uiState.isScientificExpanded) 0.56f else 0.66f)
                    )
                }

                // Persistent Split-Pane History Tape on Tablets / Landscape
                if (isWideLayout) {
                    HistoryTapePanel(
                        history = uiState.history,
                        onSelectEntry = viewModel::onSelectHistoryEntry,
                        onClearHistory = viewModel::onClearHistory,
                        modifier = Modifier.weight(0.85f)
                    )
                }
            }

            // Modal History Bottom Sheet on Compact Screens
            if (uiState.isHistoryOpen && !isWideLayout) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = { viewModel.onSetHistoryOpen(false) },
                    sheetState = sheetState,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        HistoryTapePanel(
                            history = uiState.history,
                            onSelectEntry = viewModel::onSelectHistoryEntry,
                            onClearHistory = viewModel::onClearHistory,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalculatorTopBar(
    angleUnit: AngleUnit,
    isScientific: Boolean,
    isDarkTheme: Boolean,
    showHistoryButton: Boolean,
    historyCount: Int,
    onToggleScientific: () -> Unit,
    onToggleAngleUnit: () -> Unit,
    onToggleHistory: () -> Unit,
    onToggleTheme: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Calculate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .padding(6.dp)
                        .size(18.dp)
                )
            }
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onToggleScientific,
                color = if (isScientific) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("toggle_scientific")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Functions,
                        contentDescription = stringResource(R.string.cd_toggle_scientific),
                        tint = if (isScientific) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isScientific) {
                            stringResource(R.string.mode_scientific)
                        } else {
                            stringResource(R.string.mode_standard)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isScientific) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            if (isScientific) {
                Surface(
                    onClick = onToggleAngleUnit,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("toggle_angle_unit")
                ) {
                    Text(
                        text = angleUnit.name,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            if (showHistoryButton) {
                IconButton(
                    onClick = onToggleHistory,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_history")
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = stringResource(R.string.cd_toggle_history),
                        tint = if (historyCount > 0) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_theme")
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                    contentDescription = stringResource(R.string.cd_toggle_theme),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MemoryAndBackspaceRow(
    hasMemory: Boolean,
    onMemoryClear: () -> Unit,
    onMemoryRecall: () -> Unit,
    onMemoryAdd: () -> Unit,
    onMemorySubtract: () -> Unit,
    onBackspace: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val memButtons = listOf(
            Triple("MC", "mem_mc", onMemoryClear),
            Triple("MR", "mem_mr", onMemoryRecall),
            Triple("M+", "mem_mplus", onMemoryAdd),
            Triple("M−", "mem_mminus", onMemorySubtract)
        )
        memButtons.forEach { (label, tag, action) ->
            val enabled = (label != "MC" && label != "MR") || hasMemory
            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    action()
                },
                enabled = enabled,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = if (enabled) 0.45f else 0.2f),
                        RoundedCornerShape(12.dp)
                    )
                    .testTag(tag)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        }
                    )
                }
            }
        }

        Surface(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onBackspace()
            },
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1.15f)
                .height(38.dp)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    RoundedCornerShape(12.dp)
                )
                .testTag("key_backspace")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = stringResource(R.string.cd_backspace),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ScientificKeypadGrid(
    angleUnit: AngleUnit,
    onToggleAngle: () -> Unit,
    onFunction: (String) -> Unit,
    onConstant: (String) -> Unit,
    onPower: () -> Unit,
    onFactorial: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ScientificKeyChip("sin", "sci_sin", { onFunction("sin(") }, Modifier.weight(1f))
            ScientificKeyChip("cos", "sci_cos", { onFunction("cos(") }, Modifier.weight(1f))
            ScientificKeyChip("tan", "sci_tan", { onFunction("tan(") }, Modifier.weight(1f))
            ScientificKeyChip("ln", "sci_ln", { onFunction("ln(") }, Modifier.weight(1f))
            ScientificKeyChip("log", "sci_log", { onFunction("log(") }, Modifier.weight(1f))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ScientificKeyChip("√", "sci_sqrt", { onFunction("√(") }, Modifier.weight(1f))
            ScientificKeyChip("xʸ", "sci_pow", onPower, Modifier.weight(1f))
            ScientificKeyChip("π", "sci_pi", { onConstant("π") }, Modifier.weight(1f))
            ScientificKeyChip("e", "sci_e", { onConstant("e") }, Modifier.weight(1f))
            ScientificKeyChip("n!", "sci_fact", onFactorial, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StandardKeypadGrid(
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (Char) -> Unit,
    onEquals: () -> Unit,
    onClear: () -> Unit,
    onParens: () -> Unit,
    onPercent: () -> Unit,
    onToggleSign: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val rowModifier = Modifier
            .weight(1f)
            .fillMaxWidth()

        // Row 1: AC, (), %, ÷
        Row(modifier = rowModifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CalcKeyButton("AC", CalcKeyRole.CLEAR, "key_clear", onClear, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("( )", CalcKeyRole.FUNCTION, "key_parens", onParens, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("%", CalcKeyRole.FUNCTION, "key_percent", onPercent, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("÷", CalcKeyRole.OPERATOR, "key_divide", { onOperator('÷') }, modifier = Modifier.weight(1f).fillMaxHeight(), fontSize = 28.sp)
        }

        // Row 2: 7, 8, 9, ×
        Row(modifier = rowModifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CalcKeyButton("7", CalcKeyRole.DIGIT, "key_7", { onDigit("7") }, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("8", CalcKeyRole.DIGIT, "key_8", { onDigit("8") }, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("9", CalcKeyRole.DIGIT, "key_9", { onDigit("9") }, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("×", CalcKeyRole.OPERATOR, "key_multiply", { onOperator('×') }, modifier = Modifier.weight(1f).fillMaxHeight(), fontSize = 28.sp)
        }

        // Row 3: 4, 5, 6, −
        Row(modifier = rowModifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CalcKeyButton("4", CalcKeyRole.DIGIT, "key_4", { onDigit("4") }, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("5", CalcKeyRole.DIGIT, "key_5", { onDigit("5") }, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("6", CalcKeyRole.DIGIT, "key_6", { onDigit("6") }, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("−", CalcKeyRole.OPERATOR, "key_minus", { onOperator('−') }, modifier = Modifier.weight(1f).fillMaxHeight(), fontSize = 28.sp)
        }

        // Row 4: 1, 2, 3, +
        Row(modifier = rowModifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CalcKeyButton("1", CalcKeyRole.DIGIT, "key_1", { onDigit("1") }, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("2", CalcKeyRole.DIGIT, "key_2", { onDigit("2") }, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("3", CalcKeyRole.DIGIT, "key_3", { onDigit("3") }, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("+", CalcKeyRole.OPERATOR, "key_plus", { onOperator('+') }, modifier = Modifier.weight(1f).fillMaxHeight(), fontSize = 28.sp)
        }

        // Row 5: ±, 0, ., =
        Row(modifier = rowModifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CalcKeyButton("±", CalcKeyRole.FUNCTION, "key_sign", onToggleSign, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("0", CalcKeyRole.DIGIT, "key_0", { onDigit("0") }, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton(".", CalcKeyRole.DIGIT, "key_dot", onDecimal, modifier = Modifier.weight(1f).fillMaxHeight())
            CalcKeyButton("=", CalcKeyRole.EQUALS, "key_equals", onEquals, modifier = Modifier.weight(1f).fillMaxHeight(), fontSize = 30.sp)
        }
    }
}
