package com.andreitjutrin.powernotification

/** Pure decision logic, kept free of Android types so it can be unit-tested. */
object AlertLogic {
    val THRESHOLDS = listOf(30, 20, 10)
    const val CRITICAL = 10

    /** A rise of at least this many points without being plugged in means the watch charged between checks. */
    private const val CHARGE_RISE = 2

    data class Decision(val alertAt: Int?, val newAlerted: Set<Int>)

    fun decide(level: Int, pluggedIn: Boolean, lastLevel: Int?, alerted: Set<Int>): Decision {
        val charged = pluggedIn || (lastLevel != null && level >= lastLevel + CHARGE_RISE)
        if (charged) return Decision(null, emptySet())

        // Lowest crossed threshold that hasn't fired yet. If the level skipped several
        // thresholds between checks, alert only once (for the lowest).
        val t = THRESHOLDS.sorted().firstOrNull { level <= it && it !in alerted }
            ?: return Decision(null, alerted)
        return Decision(t, alerted + THRESHOLDS.filter { it >= t })
    }

    /** How long an undismissed alert keeps vibrating; the alert screen stays until dismissed. */
    const val ALERT_VIBRATION_MS = 10 * 60_000L

    private val NORMAL_UNIT = longArrayOf(800, 300, 800, 2500)               // 2 long buzzes, ~4.4 s cycle
    private val STRONG_UNIT = longArrayOf(1000, 200, 1000, 200, 1000, 1200)  // 3 long buzzes, ~4.6 s cycle

    /**
     * Full-amplitude repeating waveform as (timings, amplitudes), repeated until [capMs].
     * Finite on purpose: it stops by itself even if nothing is left to cancel it.
     */
    fun alertWaveform(strong: Boolean, capMs: Long = ALERT_VIBRATION_MS): Pair<LongArray, IntArray> {
        val unit = if (strong) STRONG_UNIT else NORMAL_UNIT
        val unitMs = unit.sum()
        val timings = mutableListOf(0L)
        val amps = mutableListOf(0)
        var total = 0L
        while (total + unitMs <= capMs) {
            unit.forEachIndexed { i, ms -> timings += ms; amps += if (i % 2 == 0) 255 else 0 }
            total += unitMs
        }
        return timings.toLongArray() to amps.toIntArray()
    }

    /** Worst-case drain (%/hour), e.g. GPS + LTE workout. Higher = safer but more wake-ups. */
    const val WORST_CASE_DRAIN_PER_HOUR = 12
    const val MIN_DELAY_MIN = 15L   // WorkManager's practical floor
    const val MAX_DELAY_MIN = 240L  // still notice a charge/reset within a few hours
    const val CHARGING_DELAY_MIN = 120L

    /**
     * Minutes until the next check: the time the battery would need to reach the next
     * pending threshold at worst-case drain, clamped to [MIN_DELAY_MIN, MAX_DELAY_MIN].
     * Checks get more frequent as a threshold approaches, so alerts land close to it.
     */
    fun nextDelayMinutes(level: Int, pluggedIn: Boolean, alerted: Set<Int>): Long {
        if (pluggedIn) return CHARGING_DELAY_MIN
        val next = THRESHOLDS.filter { it < level && it !in alerted }.maxOrNull()
            ?: return MAX_DELAY_MIN // nothing left to alert until a recharge resets
        val minutes = (level - next) * 60L / WORST_CASE_DRAIN_PER_HOUR
        return minutes.coerceIn(MIN_DELAY_MIN, MAX_DELAY_MIN)
    }
}
