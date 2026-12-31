package com.andreitjutrin.powernotification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object Notifier {
    private const val CHANNEL_ID = "low_battery"

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Low battery", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Alerts at 30%, 20% and 10%"
            // Vibration is done explicitly below so 10% can be stronger than 30/20%.
            enableVibration(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun alert(context: Context, threshold: Int, level: Int) {
        ensureChannel(context)
        val critical = threshold <= AlertLogic.CRITICAL

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED
        ) {
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val n = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(if (critical) "Battery critically low" else "Battery low")
                .setContentText("Battery at $level%")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(threshold, n)
        }

        vibrate(context, critical)
    }

    private fun vibrate(context: Context, strong: Boolean) {
        val vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator
        val effect = if (strong) {
            // 3 long pulses at full amplitude.
            VibrationEffect.createWaveform(
                longArrayOf(0, 700, 250, 700, 250, 700),
                intArrayOf(0, 255, 0, 255, 0, 255),
                -1,
            )
        } else {
            VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        // Alarm usage so the vibration isn't dropped while the app is in the background.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(
                effect,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
    }
}
