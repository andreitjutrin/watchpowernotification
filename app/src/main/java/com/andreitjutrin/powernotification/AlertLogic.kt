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
