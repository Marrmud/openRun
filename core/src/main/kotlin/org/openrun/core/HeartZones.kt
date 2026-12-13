package org.openrun.core

import kotlin.math.roundToInt

/**
 * Heart rate zones (D54): five zones as a share of the estimated maximum heart rate. A first, simple method; a finer
 * one (resting heart rate, Karvonen, a measured maximum) can come later without changing the screens.
 */
object HeartZones {
    /** Tanaka (2001): 208 − 0.7 × age, closer than 220 − age for adults who run. */
    fun maxHr(age: Int): Int = (208 - 0.7 * age.coerceIn(10, 100)).roundToInt()

    /** Lower bound of zones 2 to 5, as a share of the maximum: zone 1 is anything below 60 %. */
    private val bounds = doubleArrayOf(0.60, 0.70, 0.80, 0.90)

    /** The zone of [bpm], 1 (easy) to 5 (maximum); null without a reading. */
    fun zone(bpm: Int?, maxHr: Int): Int? {
        if (bpm == null || bpm <= 0 || maxHr <= 0) return null
        val share = bpm.toDouble() / maxHr
        return 1 + bounds.count { share >= it }
    }
}
