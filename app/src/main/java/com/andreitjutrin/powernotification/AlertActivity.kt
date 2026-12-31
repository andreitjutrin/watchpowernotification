package com.andreitjutrin.powernotification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import java.lang.ref.WeakReference

/**
 * Full-screen low-battery alert. Turns the screen on, shows over the watch face, and stays
 * until "Dismiss" is tapped (swipe-to-dismiss and back are disabled) or the watch is put
 * on charge.
 */
class AlertActivity : ComponentActivity() {
    private val level = mutableIntStateOf(-1)
    private val threshold = mutableIntStateOf(30)
    private val handler = Handler(Looper.getMainLooper())

    private val chargeReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val state = Battery.fromIntent(i) ?: return
            if (state.pluggedIn) dismiss() else level.intValue = state.level
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = WeakReference(this)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Let the screen time out normally once the vibration has stopped.
        handler.postDelayed(
            { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) },
            AlertLogic.ALERT_VIBRATION_MS,
        )
        onBackPressedDispatcher.addCallback(this) { /* only Dismiss ends the alert */ }
        readIntent(intent)

        ContextCompat.registerReceiver(
            this, chargeReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        setContent {
            MaterialTheme {
                val critical = threshold.intValue <= AlertLogic.CRITICAL
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(if (critical) Color(0xFF7F0000) else Color(0xFF5C3B00)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 28.dp),
                    ) {
                        Text(
                            if (critical) "Battery critical" else "Battery low",
                            color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center,
                        )
                        Text(
                            level.intValue.takeIf { it >= 0 }?.let { "$it%" } ?: "--",
                            color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Bold,
                        )
                        Text("Charge your watch", color = Color(0xFFDDDDDD), fontSize = 13.sp)
                        Spacer(Modifier.height(14.dp))
                        Chip(
                            onClick = ::dismiss,
                            label = { Text("Dismiss", fontWeight = FontWeight.Bold) },
                            colors = ChipDefaults.primaryChipColors(
                                backgroundColor = Color.White, contentColor = Color.Black,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent) // e.g. 20% fired while the 30% alert was still open
    }

    private fun readIntent(i: Intent) {
        level.intValue = i.getIntExtra(Notifier.EXTRA_LEVEL, level.intValue)
        threshold.intValue = i.getIntExtra(Notifier.EXTRA_THRESHOLD, threshold.intValue)
    }

    private fun dismiss() {
        Notifier.stop(this)
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        unregisterReceiver(chargeReceiver)
        if (current?.get() === this) current = null
        super.onDestroy()
    }

    companion object {
        private var current: WeakReference<AlertActivity>? = null
        fun finishIfShowing() { current?.get()?.finish() }
    }
}
