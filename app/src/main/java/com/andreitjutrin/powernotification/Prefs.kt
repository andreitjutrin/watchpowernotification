package com.andreitjutrin.powernotification

import android.content.Context
import androidx.core.content.edit

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("power_prefs", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = sp.getBoolean("enabled", false)
        set(v) = sp.edit { putBoolean("enabled", v) }

    var alerted: Set<Int>
        get() = sp.getStringSet("alerted", emptySet())!!.mapNotNull { it.toIntOrNull() }.toSet()
        set(v) = sp.edit { putStringSet("alerted", v.map { it.toString() }.toSet()) }

    var lastLevel: Int?
        get() = sp.getInt("last_level", -1).takeIf { it >= 0 }
        set(v) = sp.edit { putInt("last_level", v ?: -1) }
}
