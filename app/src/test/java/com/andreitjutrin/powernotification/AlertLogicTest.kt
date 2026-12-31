package com.andreitjutrin.powernotification

import org.junit.Assert.assertEquals
import org.junit.Test

class AlertLogicTest {
    private fun d(level: Int, plugged: Boolean = false, last: Int? = null, alerted: Set<Int> = emptySet()) =
        AlertLogic.decide(level, plugged, last, alerted)

    @Test fun noAlertAbove30() = assertEquals(null, d(55, last = 60).alertAt)

    @Test fun alertsAt30Once() {
        val first = d(30, last = 35)
        assertEquals(30, first.alertAt)
        assertEquals(null, d(28, last = 30, alerted = first.newAlerted).alertAt)
    }

    @Test fun sequence30_20_10() {
        var alerted = emptySet<Int>()
        val fired = mutableListOf<Int>()
        var last: Int? = null
        for (lvl in 40 downTo 1) {
            val r = d(lvl, last = last, alerted = alerted)
            r.alertAt?.let { fired += it }
            alerted = r.newAlerted; last = lvl
        }
        assertEquals(listOf(30, 20, 10), fired)
    }

    @Test fun skippedThresholdFiresOnlyLowest() {
        val r = d(15, last = 35)
        assertEquals(20, r.alertAt)
        assertEquals(setOf(20, 30), r.newAlerted)
    }

    @Test fun pluggedInResets() = assertEquals(emptySet<Int>(), d(25, plugged = true, alerted = setOf(30)).newAlerted)

    @Test fun riseBetweenChecksResets() {
        val r = d(60, last = 12, alerted = setOf(30, 20))
        assertEquals(null, r.alertAt)
        assertEquals(emptySet<Int>(), r.newAlerted)
    }

    @Test fun onePercentJitterDoesNotReset() =
        assertEquals(setOf(30), d(26, last = 25, alerted = setOf(30)).newAlerted)

    @Test fun waveformIsFullStrengthAndCapped() {
        for (strong in listOf(false, true)) {
            val (t, a) = AlertLogic.alertWaveform(strong)
            assertEquals(t.size, a.size)
            val total = t.sum()
            org.junit.Assert.assertTrue("total=$total", total in (AlertLogic.ALERT_VIBRATION_MS - 5_000)..AlertLogic.ALERT_VIBRATION_MS)
            org.junit.Assert.assertTrue(a.all { it == 0 || it == 255 })
        }
    }

    @Test fun strongWaveformBuzzesMore() {
        fun onTime(strong: Boolean) = AlertLogic.alertWaveform(strong).let { (t, a) -> t.indices.filter { a[it] > 0 }.sumOf { t[it] } }
        org.junit.Assert.assertTrue(onTime(true) > onTime(false))
    }

    private fun delay(level: Int, plugged: Boolean = false, alerted: Set<Int> = emptySet()) =
        AlertLogic.nextDelayMinutes(level, plugged, alerted)

    @Test fun fullBatteryChecksRarely() = assertEquals(240L, delay(90))
    @Test fun midBatteryScalesWithDistance() = assertEquals(75L, delay(45)) // 15 pts @ 12%/h
    @Test fun nearThresholdChecksOften() = assertEquals(15L, delay(32))
    @Test fun targetsNextUnalertedThreshold() = assertEquals(25L, delay(25, alerted = setOf(30))) // 5 pts to 20
    @Test fun allAlertedWaitsMax() = assertEquals(240L, delay(8, alerted = setOf(30, 20, 10)))
    @Test fun chargingUsesChargingDelay() = assertEquals(120L, delay(50, plugged = true))

    @Test fun fewerWakeupsThanFixed30Min() {
        // Simulate 100% -> 5% at a typical 2.5%/h drain; count checks.
        var minute = 0L; var checks = 0; var alerted = emptySet<Int>(); var last: Int? = null
        val fired = mutableListOf<Int>()
        while (true) {
            val level = (100 - minute * 2.5 / 60).toInt()
            if (level < 5) break
            checks++
            val r = d(level, last = last, alerted = alerted)
            r.alertAt?.let { fired += it }
            alerted = r.newAlerted; last = level
            minute += delay(level, alerted = alerted)
        }
        val fixedChecks = (95 / 2.5 * 2).toInt() // 76 checks at a fixed 30 min
        assertEquals(listOf(30, 20, 10), fired)
        // ~39 vs 76: worst-case drain assumption keeps checks frequent near each threshold.
        org.junit.Assert.assertTrue("adaptive=$checks fixed=$fixedChecks", checks * 10 < fixedChecks * 6)
        println("adaptive checks=$checks vs fixed=$fixedChecks")
    }
}
