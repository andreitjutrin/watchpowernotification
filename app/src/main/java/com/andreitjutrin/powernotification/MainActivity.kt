package com.andreitjutrin.powernotification

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Switch
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.ToggleChip

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.ensureChannel(this)
        // Re-assert the schedule in case it was lost (KEEP leaves an existing one untouched).
        if (Prefs(this).enabled) BatteryCheckWorker.schedule(this)
        setContent { MaterialTheme { PowerScreen() } }
    }
}

@Composable
private fun PowerScreen() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var battery by remember { mutableStateOf(Battery.read(context)) }
    var enabled by remember { mutableStateOf(prefs.enabled) }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                battery = Battery.fromIntent(i)
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }

    fun setEnabled(on: Boolean) {
        enabled = on
        prefs.enabled = on
        if (on) BatteryCheckWorker.schedule(context) else BatteryCheckWorker.cancel(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { setEnabled(true) } // Turn on even if denied; vibration still works without notifications.

    val level = battery?.level
    val color = when {
        level == null -> Color.White
        level <= 10 -> Color(0xFFE53935)
        level <= 30 -> Color(0xFFFFB300)
        else -> Color.White
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Text("Battery", color = Color(0xFFAAAAAA), fontSize = 14.sp)
            Text(
                text = level?.let { "$it%" } ?: "--",
                color = color,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
            )
            if (battery?.pluggedIn == true) {
                Text("Charging", color = Color(0xFF7FD17F), fontSize = 13.sp)
            }
            Spacer(Modifier.height(12.dp))
            ToggleChip(
                checked = enabled,
                onCheckedChange = { on ->
                    val needsPermission = on && ContextCompat.checkSelfPermission(
                        context, Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                    if (needsPermission) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        setEnabled(on)
                    }
                },
                label = { Text("Alerts") },
                toggleControl = { Switch(checked = enabled) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
