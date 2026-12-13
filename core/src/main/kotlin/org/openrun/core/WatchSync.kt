package org.openrun.core

/**
 * The rules of the watch and the phone working together (D51). The watch runs on its own and advances in the program;
 * the phone keeps everything. Nothing here touches Android, so it is tested.
 */
object WatchSync {
    /**
     * What the watch counts as done in a program: what the phone last sent, plus the sessions the watch completed
     * itself and the phone has not received yet. Sessions only ever add up, so the two sides never fight.
     */
    fun doneOnWatch(fromPhone: Set<Int>, completedOnWatch: Set<Int>): Set<Int> = fromPhone + completedOnWatch

    /**
     * A session sent by the watch is the same as one already kept when it started at the same moment (to the second):
     * sending it twice, after a lost "received", never makes two.
     */
    fun alreadyKept(startedAtMs: Long, keptWatchStarts: Collection<Long>): Boolean =
        keptWatchStarts.any { it / 1000 == startedAtMs / 1000 }

    /**
     * Whether the watch can let a waiting session go. [received]: what the phone says it has kept, by start (to the
     * second), with how it felt (0: not said). A feeling chosen on the watch that the phone lacks still has to travel.
     */
    fun canLetGo(startedAtMs: Long, feeling: Int?, received: Map<Long, Int>): Boolean {
        val kept = received.entries.firstOrNull { it.key / 1000 == startedAtMs / 1000 } ?: return false
        return feeling == null || kept.value != 0
    }
}
