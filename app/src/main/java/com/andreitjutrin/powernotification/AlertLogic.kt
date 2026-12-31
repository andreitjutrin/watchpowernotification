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
}
