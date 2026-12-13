package org.openrun.core

enum class RankTier { FER, BRONZE, ARGENT, OR, PLATINE, DIAMANT }

/**
 * [division] counts down like in a game: 3 is the first step of a tier, 1 the last. [progress] is 0..1 inside the
 * division; at the very top it stays at 1.
 */
data class Rank(
    val tier: RankTier,
    val division: Int,
    val kcalInDivision: Int,
    val kcalPerDivision: Int,
    val progress: Float,
) {
    val kcalToNext: Int get() = kcalPerDivision - kcalInDivision

    /** Where it stands on the whole ladder, from 0 (Fer III) up. */
    val step: Int get() = tier.ordinal * 3 + (3 - division)
}

/** A rank just reached, with the one left behind, for the animation. */
data class Promotion(val from: Rank, val to: Rank)

object Ranks {
    /** What to celebrate between the last rank shown and the one of today; null when nothing went up (D59). */
    fun promotionSince(seenStep: Int, total: Double): Promotion? {
        val now = forTotal(total)
        if (seenStep < 0 || now.step <= seenStep) return null
        return Promotion(forTotal(seenStep * KCAL_PER_DIVISION.toDouble()), now)
    }

    /** The new rank when a session moved the total past a division boundary, else null. */
    fun promotion(beforeKcal: Double, afterKcal: Double, kcalPerDivision: Int = KCAL_PER_DIVISION): Rank? {
        val before = forTotal(beforeKcal, kcalPerDivision)
        val after = forTotal(afterKcal, kcalPerDivision)
        val moved = after.tier.ordinal > before.tier.ordinal ||
            (after.tier == before.tier && after.division < before.division)
        return if (moved) after else null
    }

    /** Provisional (docs/MVP.md): one figure for every step, to adjust with real data. */
    const val KCAL_PER_DIVISION = 1000
    private const val DIVISIONS = 3

    fun forTotal(totalKcal: Double, kcalPerDivision: Int = KCAL_PER_DIVISION): Rank {
        val tiers = RankTier.entries
        val last = tiers.size * DIVISIONS - 1
        val steps = (totalKcal.coerceAtLeast(0.0) / kcalPerDivision).toLong()
        if (steps >= last) {
            return Rank(tiers.last(), 1, kcalPerDivision, kcalPerDivision, 1f)
        }
        val inDivision = (totalKcal - steps * kcalPerDivision).toInt()
        return Rank(
            tier = tiers[(steps / DIVISIONS).toInt()],
            division = DIVISIONS - (steps % DIVISIONS).toInt(),
            kcalInDivision = inDivision,
            kcalPerDivision = kcalPerDivision,
            progress = inDivision.toFloat() / kcalPerDivision,
        )
    }
}
