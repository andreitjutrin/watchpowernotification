package com.andreitjutrin.powernotification

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class BatteryCheckWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        if (!prefs.enabled) return Result.success()
        val state = Battery.read(applicationContext) ?: return Result.retry()

        val d = AlertLogic.decide(state.level, state.pluggedIn, prefs.lastLevel, prefs.alerted)
        prefs.alerted = d.newAlerted
        prefs.lastLevel = state.level
        d.alertAt?.let { Notifier.alert(applicationContext, it, state.level) }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "battery_check"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<BatteryCheckWorker>(30, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
