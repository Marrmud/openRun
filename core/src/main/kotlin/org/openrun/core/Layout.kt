package org.openrun.core

/** A run of phases shown together: done [times] times in a row (a repeated block when more than once). */
data class PhaseGroup(val phases: List<Phase>, val times: Int) {
    val repeated: Boolean get() = times > 1
}

/**
 * A session laid out to be read at a glance (D42, D47): the warm-up, then the middle as groups in the order they are
 * run, each either a block done several times in a row or plain phases, then the cool-down.
 * "2 × (run 1:30, walk 1:30, run 3:00, walk 3:00)", or "3 × (run 1:00, walk 1:00), run 10:00, 2 × (run 2:00, walk 1:00)".
 */
data class SessionLayout(val warmup: Phase?, val groups: List<PhaseGroup>, val cooldown: Phase?)

object SessionLayouts {
    fun of(workout: Workout): SessionLayout {
        val warmup = workout.phases.firstOrNull()?.takeIf { it.kind == PhaseKind.WARMUP }
        val cooldown = workout.phases.lastOrNull()?.takeIf { it.kind == PhaseKind.COOLDOWN && workout.phases.size > 1 }
        val middle = workout.phases.drop(if (warmup != null) 1 else 0).dropLast(if (cooldown != null) 1 else 0)
        return SessionLayout(warmup, groups(middle), cooldown)
    }

    /**
     * From left to right: where a block of phases comes back right after itself, the block that covers the most phases
     * becomes one repeated group (the shortest block on a tie, so "6 × (run, walk)" and not "3 × (run, walk, run, walk)");
     * phases that start no repeat are gathered into plain groups.
     */
    fun groups(phases: List<Phase>): List<PhaseGroup> {
        val out = mutableListOf<PhaseGroup>()
        val plain = mutableListOf<Phase>()
        var i = 0
        while (i < phases.size) {
            val best = bestRepeat(phases, i)
            if (best == null) { plain += phases[i]; i++; continue }
            if (plain.isNotEmpty()) { out += PhaseGroup(plain.toList(), 1); plain.clear() }
            val (size, times) = best
            out += PhaseGroup(phases.subList(i, i + size).toList(), times)
            i += size * times
        }
        if (plain.isNotEmpty()) out += PhaseGroup(plain.toList(), 1)
        return out
    }

    /** The block size and repeat count starting at [from] covering the most phases, at least twice; null if none. */
    private fun bestRepeat(phases: List<Phase>, from: Int): Pair<Int, Int>? {
        var best: Pair<Int, Int>? = null
        for (size in 1..(phases.size - from) / 2) {
            var times = 1
            while (from + (times + 1) * size <= phases.size &&
                (0 until size).all { phases[from + times * size + it] == phases[from + it] }) times++
            if (times >= 2 && (best == null || size * times > best.first * best.second)) best = size to times
        }
        return best
    }
}
