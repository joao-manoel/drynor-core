package org.drynor.core.clan.citadel

enum class BattleSide(val team: Int) {
    NEUTRAL(0),
    RED(1),
    BLUE(2),
    ;

    val teamed: Boolean get() = this != NEUTRAL

    fun enemyOf(other: BattleSide): Boolean = !teamed || !other.teamed || this != other
}

sealed interface BattleResult {
    data class Team(val side: BattleSide) : BattleResult
    data class Champion(val username: String) : BattleResult
    data object Draw : BattleResult

    fun gameOver(viewer: String): Int = when (this) {
        is Team -> if (side == BattleSide.RED) RED_WON else BLUE_WON
        is Champion -> if (username == viewer) YOU_WON else NAMED_WINNER
        Draw -> DRAW
    }

    companion object {
        const val LOAD_FAILED = 1
        const val RED_WON = 2
        const val BLUE_WON = 3
        const val NAMED_WINNER = 4
        const val DRAW = 5
        const val YOU_WON = 6
    }
}

class BattleScore {
    private val sides = LinkedHashMap<String, BattleSide>()
    private val points = HashMap<String, Int>()
    private val teamPoints = HashMap<BattleSide, Int>()

    val players: Set<String> get() = sides.keys

    fun join(username: String, side: BattleSide) {
        sides[username] = side
        points.putIfAbsent(username, 0)
    }

    fun leave(username: String) {
        sides.remove(username)
    }

    fun sideOf(username: String): BattleSide? = sides[username]

    fun pointsOf(username: String): Int = points[username] ?: 0

    fun teamPoints(side: BattleSide): Int = teamPoints[side] ?: 0

    fun count(side: BattleSide): Int = sides.values.count { it == side }

    fun smallerTeam(): BattleSide = if (count(BattleSide.BLUE) < count(BattleSide.RED)) BattleSide.BLUE else BattleSide.RED

    fun award(username: String, amount: Int) {
        val side = sides[username] ?: return
        if (amount <= 0) return
        points[username] = saturate(pointsOf(username), amount)
        if (side.teamed) teamPoints[side] = saturate(teamPoints(side), amount)
    }

    fun reached(settings: BattleSettings): BattleResult? {
        settings.teamTarget?.let { target ->
            TEAMS.firstOrNull { teamPoints(it) >= target }?.let { return BattleResult.Team(it) }
        }
        settings.playerTarget?.let { target ->
            sides.keys.firstOrNull { pointsOf(it) >= target }?.let { return BattleResult.Champion(it) }
        }
        return null
    }

    fun timeUp(settings: BattleSettings): BattleResult = when (settings.timeUp) {
        BattleTimeUp.NONE -> BattleResult.Draw
        BattleTimeUp.TOP_PLAYER -> {
            val best = sides.keys.maxOfOrNull(::pointsOf)
            val leaders = sides.keys.filter { pointsOf(it) == best }
            if (best == null || best == 0 || leaders.size != 1) BattleResult.Draw else BattleResult.Champion(leaders.single())
        }
        BattleTimeUp.TOP_TEAM_POINTS -> leader(teamPoints(BattleSide.RED), teamPoints(BattleSide.BLUE))
        BattleTimeUp.TOP_TEAM_PLAYERS -> leader(count(BattleSide.RED), count(BattleSide.BLUE))
    }

    private fun leader(red: Int, blue: Int): BattleResult = when {
        red > blue -> BattleResult.Team(BattleSide.RED)
        blue > red -> BattleResult.Team(BattleSide.BLUE)
        else -> BattleResult.Draw
    }

    private fun saturate(current: Int, amount: Int): Int = (current.toLong() + amount).coerceAtMost(MAX_POINTS.toLong()).toInt()

    companion object {
        const val MAX_POINTS = 0xFFFF
        private val TEAMS = listOf(BattleSide.RED, BattleSide.BLUE)
    }
}

object BattleHudVars {
    private const val SCORE_BITS = 16
    private const val COUNT_BITS = 10
    private const val COUNT_MASK = (1 shl COUNT_BITS) - 1
    private const val NEUTRAL_MASK = (1 shl (Int.SIZE_BITS - 1 - 2 * COUNT_BITS)) - 1

    fun scores(red: Int, blue: Int): Int = red.coerceIn(0, BattleScore.MAX_POINTS) or (blue.coerceIn(0, BattleScore.MAX_POINTS) shl SCORE_BITS)

    fun counts(red: Int, blue: Int, neutral: Int): Int =
        red.coerceIn(0, COUNT_MASK) or (blue.coerceIn(0, COUNT_MASK) shl COUNT_BITS) or (neutral.coerceIn(0, NEUTRAL_MASK) shl (2 * COUNT_BITS))

    fun scores(score: BattleScore): Int = scores(score.teamPoints(BattleSide.RED), score.teamPoints(BattleSide.BLUE))

    fun counts(score: BattleScore): Int = counts(score.count(BattleSide.RED), score.count(BattleSide.BLUE), score.count(BattleSide.NEUTRAL))
}
