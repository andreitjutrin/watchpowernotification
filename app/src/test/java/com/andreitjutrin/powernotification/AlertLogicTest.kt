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
}
