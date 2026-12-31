package com.andreitjutrin.powernotification

import android.Manifest
import android.app.ActivityOptions
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Posts a persistent low-battery alert: an ongoing notification whose full-screen intent
 * opens [AlertActivity] (screen on, stays until dismissed) plus a repeating full-strength
 * vibration. [stop] ends all of it.
 */
object Notifier {
    private const val CHANNEL_ID = "battery_alert"
    private const val OLD_CHANNEL_ID = "low_battery"
    private const val NOTIF_ID = 1
    const val EXTRA_LEVEL = "level"
    const val EXTRA_THRESHOLD = "threshold"

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(OLD_CHANNEL_ID)
        val channel = NotificationChannel(CHANNEL_ID, "Low battery alert", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Persistent alert at 30%, 20% and 10%"
            enableVibration(false) // vibration is driven explicitly, see vibrate()
            setSound(null, null)
        }
        nm.createNotificationChannel(channel)
    }

    fun alert(context: Context, threshold: Int, level: Int) {
        ensureChannel(context)
        val critical = threshold <= AlertLogic.CRITICAL

        val screen = Intent(context, AlertActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_LEVEL, level)
            .putExtra(EXTRA_THRESHOLD, threshold)
        val screenPi = PendingIntent.getActivity(
            context, 0, screen, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            creatorAllowsBackgroundStart(),
        )
        val dismissPi = PendingIntent.getBroadcast(
            context, 1, Intent(context, DismissReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
        )

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED
        ) {
            val n = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(if (critical) "Battery critically low" else "Battery low")
                .setContentText("Battery at $level%")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setFullScreenIntent(screenPi, true)
                .setContentIntent(screenPi)
                .setOngoing(true)
                .setAutoCancel(false)
                .addAction(0, "Dismiss", dismissPi)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIF_ID, n)
        }

        vibrate(context, critical)

        // Samsung's Wear notification service launches full-screen intents itself, which
        // Android 15+ blocks as a background activity start. With "display over other apps"
        // (SYSTEM_ALERT_WINDOW) the app may open its alert screen directly.
        if (Settings.canDrawOverlays(context)) {
            try {
                context.startActivity(screen)
            } catch (e: Exception) {
                Log.w("Notifier", "Could not open alert screen", e)
            }
        }
    }

    /** Lets a PendingIntent use this app's own background-start privilege (needed on API 34+). */
    private fun creatorAllowsBackgroundStart(): Bundle? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        @Suppress("DEPRECATION")
        return ActivityOptions.makeBasic()
            .setPendingIntentCreatorBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            )
            .toBundle()
    }

    /** Stops vibration and removes the alert notification. */
    fun stop(context: Context) {
        vibrator(context).cancel()
        NotificationManagerCompat.from(context).cancel(NOTIF_ID)
    }

    /**
     * Always the application context's vibrator: Android only lets cancel() stop a vibration
     * started through the same VibratorManager instance (its binder token), and each Context
     * (worker vs. activity) gets its own instance.
     */
    private fun vibrator(context: Context) =
        context.applicationContext.getSystemService(VibratorManager::class.java).defaultVibrator

    private fun vibrate(context: Context, strong: Boolean) {
        val vibrator = vibrator(context)
        val (timings, amps) = AlertLogic.alertWaveform(strong)
        val effect = if (vibrator.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(timings, amps, -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }
        // Alarm usage: allowed from the background and not scaled down like notifications.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }
}

/** "Dismiss" action on the notification. */
class DismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Notifier.stop(context)
        AlertActivity.finishIfShowing()
    }
}
