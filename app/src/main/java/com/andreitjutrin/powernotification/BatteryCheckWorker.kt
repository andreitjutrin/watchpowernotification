package com.andreitjutrin.powernotification

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Self-rescheduling one-shot check. Instead of a fixed 30-min period, each run schedules
 * the next one based on how far the battery is from the next threshold
 * (see [AlertLogic.nextDelayMinutes]): ~4 h when full, 15 min when close.
 */
class BatteryCheckWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        if (!prefs.enabled) return Result.success()
        val state = Battery.read(applicationContext) ?: return Result.retry()

        val d = AlertLogic.decide(state.level, state.pluggedIn, prefs.lastLevel, prefs.alerted)
        prefs.alerted = d.newAlerted
        prefs.lastLevel = state.level
        d.alertAt?.let { Notifier.alert(applicationContext, it, state.level) }

        val delay = AlertLogic.nextDelayMinutes(state.level, state.pluggedIn, d.newAlerted)
        enqueue(applicationContext, delay, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "battery_check_adaptive"
        private const val LEGACY_PERIODIC_NAME = "battery_check"

        private fun enqueue(context: Context, delayMin: Long, policy: ExistingWorkPolicy) {
            val req = OneTimeWorkRequestBuilder<BatteryCheckWorker>()
                .setInitialDelay(delayMin, TimeUnit.MINUTES)
                .build()
            // APPEND_OR_REPLACE from inside the worker: the next run starts after this one
            // succeeds, without cancelling the run that is enqueueing it.
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, req)
        }

        /** Start checking now; keeps an already-pending check if there is one. */
        fun schedule(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(LEGACY_PERIODIC_NAME)
            enqueue(context, 0, ExistingWorkPolicy.KEEP)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
