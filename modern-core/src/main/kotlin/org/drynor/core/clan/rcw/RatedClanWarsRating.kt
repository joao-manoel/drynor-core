package org.drynor.core.clan.rcw

import org.drynor.core.Utils
import org.drynor.core.model.ClanWarRecord
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class RatedClanWarsOutcome(val share: Double, val rating: Int, val points: Long)

object RatedClanWarsRating {
    const val K_FACTOR = 32
    const val MIN_RATING = 100
    private const val EVEN = 0.5

    fun share(kills: Int, enemyKills: Int): Double {
        val total = kills.toLong() + enemyKills
        return if (total <= 0L) EVEN else kills.toDouble() / total
    }

    fun outcome(share: Double, rating: Int, enemyRating: Int, enemyParticipants: Int): RatedClanWarsOutcome {
        val moved = (rating + K_FACTOR * (share - EVEN)).roundToInt().coerceAtLeast(MIN_RATING)
        val points = (share * enemyParticipants * enemyRating / ClanWarRecord.INITIAL_RATING).roundToLong().coerceAtLeast(0L)
        return RatedClanWarsOutcome(share, moved, points)
    }

    fun apply(record: ClanWarRecord, outcome: RatedClanWarsOutcome) {
        record.rating = outcome.rating
        record.points = Utils.satAdd(record.points, outcome.points)
        record.matches = Utils.satAdd(record.matches, 1L)
        when {
            outcome.share > EVEN -> record.wins = Utils.satAdd(record.wins, 1L)
            outcome.share < EVEN -> record.losses = Utils.satAdd(record.losses, 1L)
            else -> record.draws = Utils.satAdd(record.draws, 1L)
        }
    }
}
