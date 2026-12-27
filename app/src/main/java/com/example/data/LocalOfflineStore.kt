package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class LocalCalcItem(
    val id: String = "local_${UUID.randomUUID().toString().take(12)}",
    val expression: String,
    val result: String,
    val category: String = "standard",
    val isFavorite: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

class LocalOfflineStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("omnicalc_offline_prefs", Context.MODE_PRIVATE)

    var darkMode: Boolean
        get() = prefs.getBoolean("dark_mode", true)
        set(value) = prefs.edit().putBoolean("dark_mode", value).apply()

    var languageCode: String
        get() = prefs.getString("language_code", "en") ?: "en"
        set(value) = prefs.edit().putString("language_code", value).apply()

    var hasCompletedOnboarding: Boolean
        get() = prefs.getBoolean("onboarding_completed", false)
        set(value) = prefs.edit().putBoolean("onboarding_completed", value).apply()

    var dailyRemindersEnabled: Boolean
        get() = prefs.getBoolean("daily_reminders_enabled", true)
        set(value) = prefs.edit().putBoolean("daily_reminders_enabled", value).apply()

    var achievementAlertsEnabled: Boolean
        get() = prefs.getBoolean("achievement_alerts_enabled", true)
        set(value) = prefs.edit().putBoolean("achievement_alerts_enabled", value).apply()

    var isProSubscriber: Boolean
        get() = prefs.getBoolean("is_pro_subscriber", false)
        set(value) = prefs.edit().putBoolean("is_pro_subscriber", value).apply()

    var subscriptionTier: String
        get() = prefs.getString("subscription_tier", "free") ?: "free"
        set(value) = prefs.edit().putString("subscription_tier", value).apply()

    var totalCalculations: Long
        get() = prefs.getLong("total_calculations", 4L)
        set(value) = prefs.edit().putLong("total_calculations", value).apply()

    var scientificCount: Long
        get() = prefs.getLong("scientific_count", 2L)
        set(value) = prefs.edit().putLong("scientific_count", value).apply()

    var conversionCount: Long
        get() = prefs.getLong("conversion_count", 1L)
        set(value) = prefs.edit().putLong("conversion_count", value).apply()

    var voiceCommandCount: Long
        get() = prefs.getLong("voice_command_count", 1L)
        set(value) = prefs.edit().putLong("voice_command_count", value).apply()

    var streakDays: Long
        get() = prefs.getLong("streak_days", 3L)
        set(value) = prefs.edit().putLong("streak_days", value).apply()

    fun loadLocalHistory(): List<LocalCalcItem> {
        val raw = prefs.getString("local_history_json", null)
        if (raw.isNullOrBlank()) {
            val starter = listOf(
                LocalCalcItem(
                    id = "starter_1",
                    expression = "sin(45) × 100",
                    result = "70.71067812",
                    category = "scientific",
                    isFavorite = true,
                    timestampMillis = System.currentTimeMillis() - 3600_000L
                ),
                LocalCalcItem(
                    id = "starter_2",
                    expression = "100 km → mi",
                    result = "62.13711922 mi",
                    category = "conversion",
                    isFavorite = false,
                    timestampMillis = System.currentTimeMillis() - 7200_000L
                ),
                LocalCalcItem(
                    id = "starter_3",
                    expression = "2.99792458e+8 × 60",
                    result = "1.798755e+10",
                    category = "scientific",
                    isFavorite = true,
                    timestampMillis = System.currentTimeMillis() - 10800_000L
                )
            )
            saveLocalHistory(starter)
            return starter
        }
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<LocalCalcItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    LocalCalcItem(
                        id = obj.optString("id", "local_$i"),
                        expression = obj.optString("expression", "0"),
                        result = obj.optString("result", "0"),
                        category = obj.optString("category", "standard"),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis())
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveLocalHistory(items: List<LocalCalcItem>) {
        val arr = JSONArray()
        items.take(200).forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("expression", item.expression)
                put("result", item.result)
                put("category", item.category)
                put("isFavorite", item.isFavorite)
                put("timestampMillis", item.timestampMillis)
            }
            arr.put(obj)
        }
        prefs.edit().putString("local_history_json", arr.toString()).apply()
    }
}
