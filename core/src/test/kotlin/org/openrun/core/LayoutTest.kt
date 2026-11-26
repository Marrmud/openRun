package org.openrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LayoutTest {
    private fun run(s: Int) = Phase(PhaseKind.RUN, s)
    private fun walk(s: Int) = Phase(PhaseKind.WALK, s)

    @Test fun aSimpleSessionIsOneBlockRepeated() {
        val l = SessionLayouts.of(workout { warmup(); repeat(6) { run(90); walk(120) }; cooldown() })
        assertEquals(listOf(PhaseGroup(listOf(run(90), walk(120)), 6)), l.groups)
        assertEquals(PhaseKind.WARMUP, l.warmup?.kind)
        assertEquals(PhaseKind.COOLDOWN, l.cooldown?.kind)
    }

    @Test fun mixedIntervalsKeepTheirOrderInTheBlock() {
        val l = SessionLayouts.of(workout { warmup(); repeat(2) { run(90); walk(90); run(180); walk(180) }; cooldown() })
        assertEquals(listOf(PhaseGroup(listOf(run(90), walk(90), run(180), walk(180)), 2)), l.groups)
    }

    @Test fun theShortestBlockWinsOnATie() {
        // 4 × (run, walk) also reads as 2 × (run, walk, run, walk): the simpler one is shown
        val l = SessionLayouts.of(workout { repeat(4) { run(60); walk(60) } })
        assertEquals(listOf(PhaseGroup(listOf(run(60), walk(60)), 4)), l.groups)
    }

    @Test fun whatFollowsTheRepeatsStaysInItsPlace() {
        val l = SessionLayouts.of(workout { warmup(); repeat(5) { run(60); walk(90) }; run(60); cooldown() })
        assertEquals(listOf(PhaseGroup(listOf(run(60), walk(90)), 5), PhaseGroup(listOf(run(60)), 1)), l.groups)
    }

    @Test fun aBlockThenALongRunThenAnotherBlock() {
        // the uneven case: each part is shown where it is run
        val l = SessionLayouts.of(workout {
            warmup(); repeat(2) { run(60); walk(60) }; run(600); walk(120); repeat(3) { run(120); walk(60) }; cooldown()
        })
        assertEquals(
            listOf(
                PhaseGroup(listOf(run(60), walk(60)), 2),
                PhaseGroup(listOf(run(600), walk(120)), 1),
                PhaseGroup(listOf(run(120), walk(60)), 3),
            ),
            l.groups,
        )
    }

    @Test fun nothingRepeatsSoTheMiddleIsPlainPhases() {
        // C25K week 4: run 3, walk 1:30, run 5, walk 2:30, run 3, walk 1:30, run 5 has no block done twice in a row
        val w = workout { warmup(); run(180); walk(90); run(300); walk(150); run(180); walk(90); run(300); cooldown() }
        val l = SessionLayouts.of(w)
        assertEquals(1, l.groups.size)
        assertEquals(7, l.groups[0].phases.size)
        assertEquals(1, l.groups[0].times)
    }

    @Test fun aContinuousRunIsOnePlainPhase() {
        assertEquals(listOf(PhaseGroup(listOf(run(1200)), 1)), SessionLayouts.of(workout { warmup(); run(1200); cooldown() }).groups)
    }

    @Test fun everyProgramSessionIsLaidOutWithoutLosingAPhase() {
        Programs.all.flatMap { it.sessions }.forEach { w ->
            val l = SessionLayouts.of(w)
            val back = listOfNotNull(l.warmup) + l.groups.flatMap { g -> List(g.times) { g.phases }.flatten() } + listOfNotNull(l.cooldown)
            assertEquals(w.phases, back)
        }
    }

    @Test fun withoutWarmupOrCooldown() {
        val l = SessionLayouts.of(workout { repeat(3) { run(60); walk(60) } })
        assertNull(l.warmup)
        assertNull(l.cooldown)
        assertEquals(3, l.groups.single().times)
    }
}
