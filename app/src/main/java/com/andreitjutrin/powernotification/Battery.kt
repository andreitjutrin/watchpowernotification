package com.andreitjutrin.powernotification

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

data class BatteryState(val level: Int, val pluggedIn: Boolean)

object Battery {
    fun fromIntent(intent: Intent?): BatteryState? {
        intent ?: return null
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        return BatteryState(level * 100 / scale, plugged)
    }

    /** Reads the sticky ACTION_BATTERY_CHANGED broadcast without registering a receiver. */
    fun read(context: Context): BatteryState? =
        fromIntent(context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
}
