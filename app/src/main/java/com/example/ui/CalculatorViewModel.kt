package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CalculationRecord
import com.example.data.CalculatorRepository
import com.example.data.LocalCalcItem
import com.example.data.LocalOfflineStore
import com.example.data.UserProfile
import com.example.domain.MathAndUnitEngine
import com.example.domain.UnitCategory
import com.example.domain.UnitDef
import com.example.domain.VoiceCommandAction
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class FloatingEmojiItem(
    val id: String = UUID.randomUUID().toString(),
    val emoji: String,
    val startXFraction: Float,
    val driftX: Float,
    val sizeSp: Int,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class CalculatorUiState(
    val expression: String = "",
    val livePreview: String = "0",
    val isScientificExpanded: Boolean = true,
    val isScientificNotation: Boolean = false,
    val isDegrees: Boolean = true,
    val memoryValue: Double = 0.0,
    val selectedUnitCategory: UnitCategory = UnitCategory.LENGTH,
    val fromUnit: UnitDef = MathAndUnitEngine.getUnitsForCategory(UnitCategory.LENGTH)[0],
    val toUnit: UnitDef = MathAndUnitEngine.getUnitsForCategory(UnitCategory.LENGTH)[1],
    val unitInput: String = "1",
    val unitOutput: String = "0.001",
    val historyQuery: String = "",
    val selectedHistoryCategory: String = "all",
    val floatingEmojis: List<FloatingEmojiItem> = emptyList(),
    val emojiCountdownSeconds: Int = 0,
    val darkMode: Boolean = true,
    val languageCode: String = "en",
    val showOnboarding: Boolean = false,
    val dailyRemindersEnabled: Boolean = true,
    val achievementAlertsEnabled: Boolean = true,
    val isProSubscriber: Boolean = false,
    val subscriptionTier: String = "free",
    val totalCalculations: Long = 4L,
    val scientificCount: Long = 2L,
    val conversionCount: Long = 1L,
    val voiceCommandCount: Long = 1L,
    val streakDays: Long = 3L,
    val localHistory: List<LocalCalcItem> = emptyList(),
    val statusBannerMessage: String? = null,
    val lastVoiceTranscript: String? = null
)

/**
 * ViewModel for core calculator, unit conversions, floating emojis, and offline-first local state.
 */
class MainCalculatorViewModel(
    private val localStore: LocalOfflineStore
) : ViewModel() {

    private val _state = MutableStateFlow(
        CalculatorUiState(
            darkMode = localStore.darkMode,
            languageCode = localStore.languageCode,
            showOnboarding = !localStore.hasCompletedOnboarding,
            dailyRemindersEnabled = localStore.dailyRemindersEnabled,
            achievementAlertsEnabled = localStore.achievementAlertsEnabled,
            isProSubscriber = localStore.isProSubscriber,
            subscriptionTier = localStore.subscriptionTier,
            totalCalculations = localStore.totalCalculations,
            scientificCount = localStore.scientificCount,
            conversionCount = localStore.conversionCount,
            voiceCommandCount = localStore.voiceCommandCount,
            streakDays = localStore.streakDays,
            localHistory = localStore.loadLocalHistory()
        )
    )
    val state: StateFlow<CalculatorUiState> = _state.asStateFlow()

    private var emojiInactivityJob: Job? = null

    private val emojiPool = listOf(
        "🚀", "✨", "🧮", "🔥", "💡", "🎯", "⚡", "🌟", "🎉", "🧠", "💎", "🌈", "🪐", "🦄"
    )

    init {
        recomputeUnitConversion()
    }

    fun appendToken(token: String) {
        _state.update { current ->
            val newExpr = current.expression + token
            val preview = MathAndUnitEngine.evaluate(
                newExpr,
                isDegrees = current.isDegrees,
                scientificNotationOutput = current.isScientificNotation
            ).getOrDefault(current.livePreview)
            current.copy(expression = newExpr, livePreview = preview)
        }
    }

    fun backspace() {
        _state.update { current ->
            val newExpr = if (current.expression.isNotEmpty()) {
                current.expression.dropLast(1)
            } else ""
            val preview = if (newExpr.isBlank()) "0" else {
                MathAndUnitEngine.evaluate(
                    newExpr,
                    isDegrees = current.isDegrees,
                    scientificNotationOutput = current.isScientificNotation
                ).getOrDefault(current.livePreview)
            }
            current.copy(expression = newExpr, livePreview = preview)
        }
    }

    fun clearExpression() {
        _state.update { it.copy(expression = "", livePreview = "0") }
    }

    fun evaluateAndRecord(
        isVoice: Boolean = false,
        onPersistToCloud: ((expression: String, result: String, category: String) -> Unit)? = null,
        onMilestoneReached: ((title: String, body: String) -> Unit)? = null
    ) {
        val current = _state.value
        val expr = current.expression.trim()
        if (expr.isBlank()) return

        val evalResult = MathAndUnitEngine.evaluate(
            expr,
            isDegrees = current.isDegrees,
            scientificNotationOutput = current.isScientificNotation
        )

        evalResult.fold(
            onSuccess = { formatted ->
                val isSci = current.isScientificNotation ||
                    listOf("sin", "cos", "tan", "log", "ln", "sqrt", "√", "^", "π", "!", "e+").any {
                        expr.contains(it, ignoreCase = true)
                    }
                val category = when {
                    isVoice -> "voice"
                    isSci -> "scientific"
                    else -> "standard"
                }

                val newTotal = current.totalCalculations + 1
                val newSci = if (isSci) current.scientificCount + 1 else current.scientificCount
                val newVoice = if (isVoice) current.voiceCommandCount + 1 else current.voiceCommandCount

                val newItem = LocalCalcItem(
                    expression = expr,
                    result = formatted,
                    category = category,
                    isFavorite = false
                )
                val updatedHistory = listOf(newItem) + current.localHistory

                localStore.totalCalculations = newTotal
                localStore.scientificCount = newSci
                localStore.voiceCommandCount = newVoice
                localStore.saveLocalHistory(updatedHistory)

                _state.update {
                    it.copy(
                        expression = formatted.replace(",", ""),
                        livePreview = formatted,
                        totalCalculations = newTotal,
                        scientificCount = newSci,
                        voiceCommandCount = newVoice,
                        localHistory = updatedHistory
                    )
                }

                onPersistToCloud?.invoke(expr, formatted, category)

                if (newTotal == 5L || newTotal == 10L || newTotal == 25L || newTotal == 50L) {
                    onMilestoneReached?.invoke(
                        "🏆 Milestone Unlocked: $newTotal Calculations!",
                        "You've completed $newTotal calculations in OmniCalc Pro. Keep your ${current.streakDays}-day streak alive!"
                    )
                }
            },
            onFailure = {
                _state.update { it.copy(livePreview = "Math Error") }
            }
        )
    }

    fun toggleScientificExpanded() {
        _state.update { it.copy(isScientificExpanded = !it.isScientificExpanded) }
    }

    fun toggleScientificNotation() {
        _state.update { current ->
            val nextSci = !current.isScientificNotation
            val updatedPreview = if (current.expression.isNotBlank()) {
                MathAndUnitEngine.evaluate(
                    current.expression,
                    isDegrees = current.isDegrees,
                    scientificNotationOutput = nextSci
                ).getOrDefault(current.livePreview)
            } else {
                current.livePreview
            }
            current.copy(isScientificNotation = nextSci, livePreview = updatedPreview)
        }
        recomputeUnitConversion()
    }

    fun toggleDegreesRadians() {
        _state.update { current ->
            val nextDeg = !current.isDegrees
            val updatedPreview = if (current.expression.isNotBlank()) {
                MathAndUnitEngine.evaluate(
                    current.expression,
                    isDegrees = nextDeg,
                    scientificNotationOutput = current.isScientificNotation
                ).getOrDefault(current.livePreview)
            } else {
                current.livePreview
            }
            current.copy(isDegrees = nextDeg, livePreview = updatedPreview)
        }
    }

    fun memoryOperation(op: String) {
        val currentVal = _state.value.livePreview.replace(",", "").toDoubleOrNull() ?: 0.0
        _state.update { current ->
            when (op) {
                "MC" -> current.copy(memoryValue = 0.0, statusBannerMessage = "Memory Cleared (0)")
                "MR" -> {
                    val formatted = MathAndUnitEngine.formatNumber(current.memoryValue, current.isScientificNotation)
                        .replace(",", "")
                    current.copy(expression = current.expression + formatted, livePreview = formatted)
                }
                "M+" -> current.copy(
                    memoryValue = current.memoryValue + currentVal,
                    statusBannerMessage = "Added $currentVal to Memory"
                )
                "M-" -> current.copy(
                    memoryValue = current.memoryValue - currentVal,
                    statusBannerMessage = "Subtracted $currentVal from Memory"
                )
                else -> current
            }
        }
    }

    /**
     * Random Emoji Option:
     * Floats a random emoji on each button press and automatically clears all floating emojis
     * after 5 seconds of inactivity.
     */
    fun triggerRandomEmoji() {
        val chosen = emojiPool.random()
        val newEmoji = FloatingEmojiItem(
            emoji = chosen,
            startXFraction = Random.nextFloat().coerceIn(0.1f, 0.88f),
            driftX = (Random.nextFloat() - 0.5f) * 90f,
            sizeSp = Random.nextInt(28, 44)
        )
        _state.update { current ->
            current.copy(
                floatingEmojis = (current.floatingEmojis + newEmoji).takeLast(24),
                emojiCountdownSeconds = 5
            )
        }

        // Reset the 5-second inactivity timer
        emojiInactivityJob?.cancel()
        emojiInactivityJob = viewModelScope.launch {
            for (remaining in 5 downTo 1) {
                _state.update { it.copy(emojiCountdownSeconds = remaining) }
                delay(1000L)
            }
            _state.update {
                it.copy(
                    floatingEmojis = emptyList(),
                    emojiCountdownSeconds = 0
                )
            }
        }
    }

    fun selectUnitCategory(category: UnitCategory) {
        val units = MathAndUnitEngine.getUnitsForCategory(category)
        _state.update {
            it.copy(
                selectedUnitCategory = category,
                fromUnit = units.first(),
                toUnit = units.getOrElse(1) { units.first() }
            )
        }
        recomputeUnitConversion()
    }

    fun setFromUnit(unit: UnitDef) {
        _state.update { it.copy(fromUnit = unit) }
        recomputeUnitConversion()
    }

    fun setToUnit(unit: UnitDef) {
        _state.update { it.copy(toUnit = unit) }
        recomputeUnitConversion()
    }

    fun swapUnits() {
        _state.update { it.copy(fromUnit = it.toUnit, toUnit = it.fromUnit) }
        recomputeUnitConversion()
    }

    fun updateUnitInput(input: String) {
        _state.update { it.copy(unitInput = input) }
        recomputeUnitConversion()
    }

    private fun recomputeUnitConversion() {
        val current = _state.value
        val numeric = current.unitInput.toDoubleOrNull() ?: 0.0
        val out = MathAndUnitEngine.convertUnit(
            value = numeric,
            category = current.selectedUnitCategory,
            fromUnit = current.fromUnit,
            toUnit = current.toUnit,
            scientificNotation = current.isScientificNotation
        )
        _state.update { it.copy(unitOutput = out) }
    }

    fun saveUnitConversionToHistory(
        onPersistToCloud: ((expression: String, result: String, category: String) -> Unit)? = null
    ) {
        val current = _state.value
        val expr = "${current.unitInput} ${current.fromUnit.code} → ${current.toUnit.code}"
        val res = "${current.unitOutput} ${current.toUnit.code}"
        val newConvCount = current.conversionCount + 1
        val newTotal = current.totalCalculations + 1
        val item = LocalCalcItem(
            expression = expr,
            result = res,
            category = "conversion"
        )
        val updatedHistory = listOf(item) + current.localHistory
        localStore.conversionCount = newConvCount
        localStore.totalCalculations = newTotal
        localStore.saveLocalHistory(updatedHistory)

        _state.update {
            it.copy(
                conversionCount = newConvCount,
                totalCalculations = newTotal,
                localHistory = updatedHistory,
                statusBannerMessage = "Saved conversion: $expr = $res"
            )
        }
        onPersistToCloud?.invoke(expr, res, "conversion")
    }

    fun handleVoiceSpokenText(
        spokenText: String,
        onPersistToCloud: ((expression: String, result: String, category: String) -> Unit)? = null,
        onSpeakResult: ((String) -> Unit)? = null
    ) {
        val action = MathAndUnitEngine.parseVoiceCommand(spokenText)
        _state.update { it.copy(lastVoiceTranscript = spokenText) }
        when (action) {
            is VoiceCommandAction.Clear -> {
                clearExpression()
                onSpeakResult?.invoke("Cleared")
            }
            is VoiceCommandAction.ToggleScientificNotation -> {
                toggleScientificNotation()
                onSpeakResult?.invoke("Toggled scientific notation")
            }
            is VoiceCommandAction.ToggleDarkMode -> {
                toggleDarkMode()
                onSpeakResult?.invoke("Toggled theme")
            }
            is VoiceCommandAction.TriggerEmoji -> {
                triggerRandomEmoji()
            }
            is VoiceCommandAction.EvaluateExpression -> {
                _state.update { it.copy(expression = action.expression) }
                evaluateAndRecord(
                    isVoice = true,
                    onPersistToCloud = onPersistToCloud
                )
                val res = _state.value.livePreview
                onSpeakResult?.invoke("The answer is $res")
            }
        }
    }

    fun updateHistoryQuery(query: String) {
        _state.update { it.copy(historyQuery = query) }
    }

    fun selectHistoryCategory(category: String) {
        _state.update { it.copy(selectedHistoryCategory = category) }
    }

    fun toggleLocalFavorite(id: String) {
        _state.update { current ->
            val updated = current.localHistory.map {
                if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it
            }
            localStore.saveLocalHistory(updated)
            current.copy(localHistory = updated)
        }
    }

    fun deleteLocalHistoryItem(id: String) {
        _state.update { current ->
            val updated = current.localHistory.filterNot { it.id == id }
            localStore.saveLocalHistory(updated)
            current.copy(localHistory = updated)
        }
    }

    fun clearLocalHistory() {
        localStore.saveLocalHistory(emptyList())
        _state.update { it.copy(localHistory = emptyList()) }
    }

    fun loadExpressionFromHistory(expression: String) {
        val cleanExpr = expression.substringBefore("→").trim()
        _state.update { current ->
            val preview = MathAndUnitEngine.evaluate(
                cleanExpr,
                isDegrees = current.isDegrees,
                scientificNotationOutput = current.isScientificNotation
            ).getOrDefault(cleanExpr)
            current.copy(expression = cleanExpr, livePreview = preview)
        }
    }

    fun toggleDarkMode() {
        val next = !_state.value.darkMode
        localStore.darkMode = next
        _state.update { it.copy(darkMode = next) }
    }

    fun setLanguage(code: String) {
        localStore.languageCode = code
        _state.update { it.copy(languageCode = code) }
    }

    fun setOnboardingVisible(visible: Boolean) {
        if (!visible) {
            localStore.hasCompletedOnboarding = true
        }
        _state.update { it.copy(showOnboarding = visible) }
    }

    fun setDailyRemindersEnabled(enabled: Boolean) {
        localStore.dailyRemindersEnabled = enabled
        _state.update { it.copy(dailyRemindersEnabled = enabled) }
    }

    fun setAchievementAlertsEnabled(enabled: Boolean) {
        localStore.achievementAlertsEnabled = enabled
        _state.update { it.copy(achievementAlertsEnabled = enabled) }
    }

    fun activateSubscription(tier: String) {
        val isPro = tier != "free"
        localStore.isProSubscriber = isPro
        localStore.subscriptionTier = tier
        _state.update {
            it.copy(
                isProSubscriber = isPro,
                subscriptionTier = tier,
                statusBannerMessage = if (isPro) "OmniCalc Pro+ ($tier) Activated!" else "Switched to Standard Free Tier"
            )
        }
    }

    fun syncFromCloudProfile(profile: UserProfile) {
        localStore.totalCalculations = maxOf(localStore.totalCalculations, profile.totalCalculations)
        localStore.scientificCount = maxOf(localStore.scientificCount, profile.scientificCount)
        localStore.conversionCount = maxOf(localStore.conversionCount, profile.conversionCount)
        localStore.voiceCommandCount = maxOf(localStore.voiceCommandCount, profile.voiceCommandCount)
        localStore.streakDays = maxOf(localStore.streakDays, profile.streakDays)
        localStore.isProSubscriber = profile.isProSubscriber || localStore.isProSubscriber

        _state.update { current ->
            current.copy(
                totalCalculations = maxOf(current.totalCalculations, profile.totalCalculations),
                scientificCount = maxOf(current.scientificCount, profile.scientificCount),
                conversionCount = maxOf(current.conversionCount, profile.conversionCount),
                voiceCommandCount = maxOf(current.voiceCommandCount, profile.voiceCommandCount),
                streakDays = maxOf(current.streakDays, profile.streakDays),
                isProSubscriber = current.isProSubscriber || profile.isProSubscriber,
                subscriptionTier = if (profile.isProSubscriber) profile.subscriptionTier else current.subscriptionTier
            )
        }
    }

    fun clearBannerMessage() {
        _state.update { it.copy(statusBannerMessage = null) }
    }
}

/**
 * Auth-gated ViewModel ONLY instantiated when `currentUser != null`.
 * Observes and writes cloud-synced calculations and user profile in Firestore.
 */
class CloudCalculatorViewModel(
    private val repository: CalculatorRepository,
    private val currentUserId: String
) : ViewModel() {

    val cloudCalculations: StateFlow<UiState<List<CalculationRecord>>> =
        repository.observeCalculations(currentUserId)
            .map<List<CalculationRecord>, UiState<List<CalculationRecord>>> { UiState.Success(it) }
            .catch { error ->
                Log.w(TAG, "Error observing calculations", error)
                emit(UiState.Error(error.message ?: "Failed to observe cloud calculations"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val cloudProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                Log.w(TAG, "Error observing user profile", error)
                emit(UiState.Error(error.message ?: "Failed to observe user profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    fun ensureCloudProfile(
        displayName: String,
        localState: CalculatorUiState
    ) {
        viewModelScope.launch {
            repository.ensureOrSaveUserProfile(
                UserProfile(
                    id = currentUserId,
                    userId = currentUserId,
                    displayName = displayName.ifBlank { "Math Explorer" },
                    totalCalculations = localState.totalCalculations,
                    scientificCount = localState.scientificCount,
                    conversionCount = localState.conversionCount,
                    voiceCommandCount = localState.voiceCommandCount,
                    streakDays = localState.streakDays,
                    isProSubscriber = localState.isProSubscriber,
                    subscriptionTier = localState.subscriptionTier,
                    languageCode = localState.languageCode,
                    darkMode = localState.darkMode
                )
            )
        }
    }

    fun recordCloudCalculation(
        expression: String,
        result: String,
        category: String,
        displayName: String,
        localState: CalculatorUiState
    ) {
        viewModelScope.launch {
            repository.addCalculation(
                expression = expression,
                result = result,
                category = category,
                isFavorite = false
            )
            repository.updateUserProfile(
                displayName = displayName.ifBlank { "Math Explorer" },
                totalCalculations = localState.totalCalculations,
                scientificCount = localState.scientificCount,
                conversionCount = localState.conversionCount,
                voiceCommandCount = localState.voiceCommandCount,
                streakDays = localState.streakDays,
                isProSubscriber = localState.isProSubscriber,
                subscriptionTier = localState.subscriptionTier,
                languageCode = localState.languageCode,
                darkMode = localState.darkMode
            )
        }
    }

    fun syncPreferencesToCloud(displayName: String, localState: CalculatorUiState) {
        viewModelScope.launch {
            repository.updateUserProfile(
                displayName = displayName.ifBlank { "Math Explorer" },
                totalCalculations = localState.totalCalculations,
                scientificCount = localState.scientificCount,
                conversionCount = localState.conversionCount,
                voiceCommandCount = localState.voiceCommandCount,
                streakDays = localState.streakDays,
                isProSubscriber = localState.isProSubscriber,
                subscriptionTier = localState.subscriptionTier,
                languageCode = localState.languageCode,
                darkMode = localState.darkMode
            )
        }
    }

    fun toggleCloudFavorite(calcId: String, currentFav: Boolean) {
        viewModelScope.launch {
            repository.toggleFavorite(calcId, !currentFav)
        }
    }

    fun deleteCloudCalculation(calcId: String) {
        viewModelScope.launch {
            repository.deleteCalculation(calcId)
        }
    }

    private companion object {
        const val TAG = "CloudCalcVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
