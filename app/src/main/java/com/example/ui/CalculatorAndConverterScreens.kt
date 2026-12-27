package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.LocalizedLabels
import com.example.domain.MathAndUnitEngine
import com.example.domain.UnitCategory
import kotlin.math.roundToInt

@Composable
fun CalculatorScreen(
    state: CalculatorUiState,
    labels: LocalizedLabels,
    onTokenClick: (String) -> Unit,
    onClear: () -> Unit,
    onBackspace: () -> Unit,
    onEquals: () -> Unit,
    onToggleScientific: () -> Unit,
    onToggleSciNotation: () -> Unit,
    onToggleDegRad: () -> Unit,
    onMemoryOp: (String) -> Unit,
    onTriggerEmoji: () -> Unit,
    onStartVoiceInput: () -> Unit,
    onQuickVoiceSample: (String) -> Unit
) {
    var showVoiceQuickSheet by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        val isWide = maxWidth > 620.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Display Panel
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calculator_display_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    // Top status pills inside display
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .clickable { onToggleDegRad() }
                                    .testTag("toggle_deg_rad_chip")
                            ) {
                                Text(
                                    text = if (state.isDegrees) "DEG" else "RAD",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (state.isScientificNotation) {
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.24f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                modifier = Modifier
                                    .clickable { onToggleSciNotation() }
                                    .testTag("toggle_sci_notation_chip")
                            ) {
                                Text(
                                    text = if (state.isScientificNotation) "SCI (1.2e+4)" else "STD",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (state.isScientificNotation) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            if (state.memoryValue != 0.0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = "M=${MathAndUnitEngine.formatNumber(state.memoryValue, false)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (state.emojiCountdownSeconds > 0) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "✨ Emojis clear in ${state.emojiCountdownSeconds}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Expression Input Readout
                    Text(
                        text = state.expression.ifBlank { "0" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expression_text")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Live Result Readout
                    Text(
                        text = "= ${state.livePreview}",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("result_text")
                    )

                    if (!state.lastVoiceTranscript.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "🎙️ \"${state.lastVoiceTranscript}\"",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Action Strip: Scientific Toggle, Voice Command, Random Emoji Burst, Memory Ops
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = state.isScientificExpanded,
                    onClick = onToggleScientific,
                    label = { Text(labels.scientificMode) },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Functions,
                            contentDescription = labels.scientificMode,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("scientific_mode_toggle")
                )

                AssistChip(
                    onClick = {
                        showVoiceQuickSheet = !showVoiceQuickSheet
                        onStartVoiceInput()
                    },
                    label = { Text(labels.voiceCommand) },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = labels.voiceCommand,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("voice_command_button")
                )

                AssistChip(
                    onClick = onTriggerEmoji,
                    label = { Text(labels.randomEmoji) },
                    leadingIcon = {
                        Icon(
                            Icons.Default.EmojiEmotions,
                            contentDescription = labels.randomEmoji,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.testTag("random_emoji_button")
                )

                listOf("MC", "MR", "M+", "M-").forEach { memOp ->
                    OutlinedButton(
                        onClick = { onMemoryOp(memOp) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(memOp, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Voice Quick Phrases Drawer (helpful alongside system microphone for quick hands-free testing)
            AnimatedVisibility(visible = showVoiceQuickSheet) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "🎙️ Voice Command Assistant (Speak into Mic or tap a sample voice command):",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val samples = listOf(
                                "Twenty five times four" to "25 * 4",
                                "Square root of 144" to "square root of 144",
                                "Sine of 30 plus 10" to "sine of 30 plus 10",
                                "Scientific notation" to "scientific notation",
                                "Emoji burst" to "emoji"
                            )
                            items(samples) { (title, cmd) ->
                                AssistChip(
                                    onClick = { onQuickVoiceSample(cmd) },
                                    label = { Text(title) }
                                )
                            }
                        }
                    }
                }
            }

            // Scientific Functions Drawer
            AnimatedVisibility(visible = state.isScientificExpanded) {
                val sciRows = listOf(
                    listOf("sin(" to "sin", "cos(" to "cos", "tan(" to "tan", "π" to "π", "e" to "e"),
                    listOf("log(" to "log", "ln(" to "ln", "√(" to "√", "^" to "xʸ", "!" to "n!"),
                    listOf("(" to "(", ")" to ")", "e+" to "EXP", "abs(" to "|x|", "% " to "%")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sciRows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { (token, label) ->
                                FilledTonalButton(
                                    onClick = { onTokenClick(token.trim()) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("sci_btn_$label"),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Standard 4x5 Calculator Keypad
            val mainPadRows = listOf(
                listOf("AC", "⌫", "%", "÷"),
                listOf("7", "8", "9", "×"),
                listOf("4", "5", "6", "-"),
                listOf("1", "2", "3", "+"),
                listOf("00", "0", ".", "=")
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                mainPadRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { keyLabel ->
                            val isOperator = keyLabel in listOf("÷", "×", "-", "+")
                            val isEquals = keyLabel == "="
                            val isAction = keyLabel in listOf("AC", "⌫", "%")

                            val containerColor = when {
                                isEquals -> MaterialTheme.colorScheme.secondary
                                isOperator -> MaterialTheme.colorScheme.primaryContainer
                                isAction -> MaterialTheme.colorScheme.tertiaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val contentColor = when {
                                isEquals -> MaterialTheme.colorScheme.onSecondary
                                isOperator -> MaterialTheme.colorScheme.onPrimaryContainer
                                isAction -> MaterialTheme.colorScheme.onTertiaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }

                            Button(
                                onClick = {
                                    when (keyLabel) {
                                        "AC" -> onClear()
                                        "⌫" -> onBackspace()
                                        "=" -> onEquals()
                                        else -> onTokenClick(keyLabel)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(if (isWide) 52.dp else 58.dp)
                                    .testTag("calc_key_$keyLabel"),
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = containerColor,
                                    contentColor = contentColor
                                )
                            ) {
                                if (keyLabel == "⌫") {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "Backspace"
                                    )
                                } else {
                                    Text(
                                        text = keyLabel,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UnitConverterScreen(
    state: CalculatorUiState,
    labels: LocalizedLabels,
    onSelectCategory: (UnitCategory) -> Unit,
    onSelectFromUnit: (com.example.domain.UnitDef) -> Unit,
    onSelectToUnit: (com.example.domain.UnitDef) -> Unit,
    onSwapUnits: () -> Unit,
    onUpdateInput: (String) -> Unit,
    onToggleSciNotation: () -> Unit,
    onSaveConversion: () -> Unit
) {
    val units = remember(state.selectedUnitCategory) {
        MathAndUnitEngine.getUnitsForCategory(state.selectedUnitCategory)
    }
    var expandFrom by remember { mutableStateOf(false) }
    var expandTo by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = labels.converterTab,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            FilterChip(
                selected = state.isScientificNotation,
                onClick = onToggleSciNotation,
                label = { Text(labels.sciNotation) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Calculate,
                        contentDescription = labels.sciNotation,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier.testTag("converter_sci_toggle")
            )
        }

        // Category Selector Row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(UnitCategory.entries) { category ->
                val selected = category == state.selectedUnitCategory
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(category) },
                    label = { Text("${category.iconSymbol} ${category.labelEn}") },
                    modifier = Modifier.testTag("unit_cat_${category.name}")
                )
            }
        }

        // Input Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "FROM UNIT",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Box {
                    OutlinedButton(
                        onClick = { expandFrom = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("from_unit_selector"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = state.fromUnit.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    DropdownMenu(
                        expanded = expandFrom,
                        onDismissRequest = { expandFrom = false }
                    ) {
                        units.forEach { u ->
                            DropdownMenuItem(
                                text = { Text(u.name) },
                                onClick = {
                                    onSelectFromUnit(u)
                                    expandFrom = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.unitInput,
                    onValueChange = onUpdateInput,
                    label = { Text("Enter value (${state.fromUnit.code})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unit_input_field")
                )
            }
        }

        // Swap Button
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                onClick = onSwapUnits,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .testTag("swap_units_button")
            ) {
                Icon(
                    Icons.Default.SwapVert,
                    contentDescription = "Swap Units",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        // Output Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "TO UNIT",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                Box {
                    OutlinedButton(
                        onClick = { expandTo = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("to_unit_selector"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = state.toUnit.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    DropdownMenu(
                        expanded = expandTo,
                        onDismissRequest = { expandTo = false }
                    ) {
                        units.forEach { u ->
                            DropdownMenuItem(
                                text = { Text(u.name) },
                                onClick = {
                                    onSelectToUnit(u)
                                    expandTo = false
                                }
                            )
                        }
                    }
                }

                Text(
                    text = "${state.unitOutput} ${state.toUnit.code}",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unit_output_text")
                )
            }
        }

        // Quick All-Units Reference Table for Selected Category
        Button(
            onClick = onSaveConversion,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_conversion_button"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Log Conversion to History & Cloud")
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "All ${state.selectedUnitCategory.labelEn} Equivalents",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                val inputVal = state.unitInput.toDoubleOrNull() ?: 0.0
                units.forEach { target ->
                    val converted = MathAndUnitEngine.convertUnit(
                        value = inputVal,
                        category = state.selectedUnitCategory,
                        fromUnit = state.fromUnit,
                        toUnit = target,
                        scientificNotation = state.isScientificNotation
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = target.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$converted ${target.code}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating Emoji Overlay:
 * Animates each random emoji upward across the viewport and automatically clears all emojis
 * after 5 seconds of button inactivity.
 */
@Composable
fun BoxScope.FloatingEmojiOverlay(
    emojis: List<FloatingEmojiItem>
) {
    if (emojis.isEmpty()) return

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(300f)
        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(500f)

        emojis.forEach { item ->
            key(item.id) {
                val progress = remember { Animatable(0f) }
                LaunchedEffect(item.id) {
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 4200, easing = LinearEasing)
                    )
                }

                val currentX = (item.startXFraction * maxW) + (item.driftX * progress.value)
                val currentY = maxH * (0.82f - 0.68f * progress.value)
                val alpha = (1f - (progress.value * 0.65f)).coerceIn(0.2f, 1f)

                Text(
                    text = item.emoji,
                    fontSize = item.sizeSp.sp,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = currentX.roundToInt(),
                                y = currentY.roundToInt()
                            )
                        }
                        .alpha(alpha)
                )
            }
        }
    }
}
