package org.openrun.core

/** The decisions behind writing a session to Health Connect, kept apart from the Android API so they can be tested. */
object HealthExport {
    private const val MAX_ROUTE_ACCURACY_M = 50f

    /** The same id every time for the same session, so writing it again replaces it instead of doubling it. */
    fun clientRecordId(runId: Long, part: String = "session") = "openrun-run-$runId-$part"

    /**
     * Start and end of the session in wall-clock time. [endedAtMs] is when it really ended, pauses included, so it
     * covers the same stretch as what the watch detected by itself; a session saved before that was kept only has its
     * active duration. Either way the end comes just after the last GPS fix at the earliest: Health Connect wants
     * every point of the route strictly before the end of its session (a fix right on the end is refused).
     */
    fun window(startedAtMs: Long, durationSec: Int, points: List<TrackPoint>, endedAtMs: Long? = null): Pair<Long, Long> {
        val byDuration = maxOf(startedAtMs + durationSec * 1000L, endedAtMs ?: 0L)
        val afterLastFix = points.filter { it.timeMs >= startedAtMs }.maxOfOrNull { it.timeMs + 1 } ?: byDuration
        return startedAtMs to maxOf(byDuration, afterLastFix, startedAtMs + 1000)
    }

    /** The fixes worth sending: precise enough, inside the window (its end excluded), in time order with no two at the same instant. */
    fun routePoints(points: List<TrackPoint>, startMs: Long, endMs: Long): List<TrackPoint> =
        points.filter { it.accuracyM <= MAX_ROUTE_ACCURACY_M && it.timeMs >= startMs && it.timeMs < endMs }
            .sortedBy { it.timeMs }
            .distinctBy { it.timeMs }
            .let { if (it.size >= 2) it else emptyList() }
}
