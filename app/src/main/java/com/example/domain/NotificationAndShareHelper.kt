package com.example.domain

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

object NotificationAndShareHelper {

    private const val CHANNEL_ID_REMINDERS = "omnicalc_reminders_channel"
    private const val CHANNEL_ID_ACHIEVEMENTS = "omnicalc_achievements_channel"

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val reminderChannel = NotificationChannel(
                CHANNEL_ID_REMINDERS,
                "Daily Calculation Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily reminders to maintain your calculation and conversion streak"
            }
            val achievementChannel = NotificationChannel(
                CHANNEL_ID_ACHIEVEMENTS,
                "Achievement & Milestone Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Real-time notifications when you unlock OmniCalc milestones"
            }
            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(achievementChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun sendNotification(
        context: Context,
        title: String,
        message: String,
        isAchievement: Boolean = false
    ): Boolean {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false
        return try {
            val channelId = if (isAchievement) CHANNEL_ID_ACHIEVEMENTS else CHANNEL_ID_REMINDERS
            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(
                    if (isAchievement) NotificationCompat.PRIORITY_HIGH
                    else NotificationCompat.PRIORITY_DEFAULT
                )
                .setAutoCancel(true)

            NotificationManagerCompat.from(context).notify(
                (System.currentTimeMillis() % 10000).toInt(),
                builder.build()
            )
            true
        } catch (e: SecurityException) {
            false
        }
    }

    fun shareUserStatistics(
        context: Context,
        displayName: String,
        totalCalculations: Long,
        scientificCount: Long,
        conversionCount: Long,
        voiceCount: Long,
        streakDays: Long,
        tierName: String
    ) {
        val shareText = buildString {
            appendLine("🧮 OmniCalc Pro — My Calculation & Analytics Report")
            appendLine("👤 Explorer: $displayName ($tierName)")
            appendLine("🔥 Daily Streak: $streakDays days")
            appendLine("📊 Total Calculations: $totalCalculations")
            appendLine("🔬 Scientific Operations: $scientificCount")
            appendLine("⚖️ Unit Conversions: $conversionCount")
            appendLine("🎙️ Hands-Free Voice Calcs: $voiceCount")
            appendLine("✨ Compare your progress with me on OmniCalc Pro!")
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "My OmniCalc Pro Analytics & Progress")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(sendIntent, "Share Statistics via")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
