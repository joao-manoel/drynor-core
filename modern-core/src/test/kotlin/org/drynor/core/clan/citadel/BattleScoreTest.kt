package org.drynor.core.clan.citadel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BattleScoreTest {

    private val tables = TestBattleRuleTables

    private fun settings(vararg rules: Pair<BattleRule, Int>): BattleSettings =
        BattleSettings(rules.fold(0) { word, (rule, value) -> rule.write(word, value) }, tables)

    private fun score(): BattleScore = BattleScore().apply {
        join("ann", BattleSide.RED)
        join("bob", BattleSide.RED)
        join("cat", BattleSide.BLUE)
        join("dan", BattleSide.NEUTRAL)
    }

    @Test
    fun `points go to the player and to a coloured team only`() {
        val score = score()
        score.award("ann", 5)
        score.award("dan", 3)

        assertEquals(5, score.pointsOf("ann"))
        assertEquals(5, score.teamPoints(BattleSide.RED))
        assertEquals(3, score.pointsOf("dan"))
        assertEquals(0, score.teamPoints(BattleSide.NEUTRAL))
    }

    @Test
    fun `points saturate at what the HUD can show`() {
        val score = score()
        repeat(3) { score.award("cat", 30000) }

        assertEquals(BattleScore.MAX_POINTS, score.pointsOf("cat"))
        assertEquals(BattleScore.MAX_POINTS, score.teamPoints(BattleSide.BLUE))
    }

    @Test
    fun `a player who left scores nothing more`() {
        val score = score()
        score.leave("ann")
        score.award("ann", 5)

        assertEquals(0, score.teamPoints(BattleSide.RED))
        assertEquals(1, score.count(BattleSide.RED))
    }

    @Test
    fun `the first team to the target wins`() {
        val score = score()
        val settings = settings(BattleRule.TEAMS to BattleTeams.ENFORCED.ordinal, BattleRule.TEAM_POINTS to 4)
        score.award("cat", 49)
        assertNull(score.reached(settings))

        score.award("cat", 1)
        assertEquals(BattleResult.Team(BattleSide.BLUE), score.reached(settings))
    }

    @Test
    fun `a player reaching the player target is the champion`() {
        val score = score()
        score.award("dan", 5)

        assertEquals(BattleResult.Champion("dan"), score.reached(settings(BattleRule.PLAYER_POINTS to 1)))
    }

    @Test
    fun `time up picks the winner by the chosen criterion`() {
        val score = score()
        score.award("cat", 4)
        score.award("ann", 3)

        assertEquals(BattleResult.Draw, score.timeUp(settings(BattleRule.TIME_UP_WINNER to BattleTimeUp.NONE.ordinal)))
        assertEquals(BattleResult.Champion("cat"), score.timeUp(settings(BattleRule.TIME_UP_WINNER to BattleTimeUp.TOP_PLAYER.ordinal)))
        assertEquals(BattleResult.Team(BattleSide.BLUE), score.timeUp(settings(BattleRule.TIME_UP_WINNER to BattleTimeUp.TOP_TEAM_POINTS.ordinal)))
        assertEquals(BattleResult.Team(BattleSide.RED), score.timeUp(settings(BattleRule.TIME_UP_WINNER to BattleTimeUp.TOP_TEAM_PLAYERS.ordinal)))
    }

    @Test
    fun `a tie at time up is a draw`() {
        val score = score()
        score.award("cat", 4)
        score.award("ann", 4)

        assertEquals(BattleResult.Draw, score.timeUp(settings(BattleRule.TIME_UP_WINNER to BattleTimeUp.TOP_PLAYER.ordinal)))
        assertEquals(BattleResult.Draw, score.timeUp(settings(BattleRule.TIME_UP_WINNER to BattleTimeUp.TOP_TEAM_POINTS.ordinal)))
    }

    @Test
    fun `the game over code depends on who is looking`() {
        assertEquals(BattleResult.RED_WON, BattleResult.Team(BattleSide.RED).gameOver("cat"))
        assertEquals(BattleResult.BLUE_WON, BattleResult.Team(BattleSide.BLUE).gameOver("cat"))
        assertEquals(BattleResult.YOU_WON, BattleResult.Champion("cat").gameOver("cat"))
        assertEquals(BattleResult.NAMED_WINNER, BattleResult.Champion("cat").gameOver("ann"))
        assertEquals(BattleResult.DRAW, BattleResult.Draw.gameOver("ann"))
    }

    @Test
    fun `teammates are not enemies but neutrals fight everyone`() {
        assertFalse(BattleSide.RED.enemyOf(BattleSide.RED))
        assertTrue(BattleSide.RED.enemyOf(BattleSide.BLUE))
        assertTrue(BattleSide.NEUTRAL.enemyOf(BattleSide.NEUTRAL))
        assertTrue(BattleSide.BLUE.enemyOf(BattleSide.NEUTRAL))
    }

    @Test
    fun `an enforced battle fills the smaller team, red on a tie`() {
        val score = BattleScore()
        assertEquals(BattleSide.RED, score.smallerTeam())
        score.join("ann", BattleSide.RED)
        assertEquals(BattleSide.BLUE, score.smallerTeam())
    }

    @Test
    fun `hud vars pack scores and team sizes the way clan_field_hud_refresh reads them`() {
        val scores = BattleHudVars.scores(50, 65000)
        assertEquals(50, scores and 0xFFFF)
        assertEquals(65000, (scores ushr 16))

        val counts = BattleHudVars.counts(3, 1000, 7)
        assertEquals(3, counts and 0x3FF)
        assertEquals(1000, (counts shr 10) and 0x3FF)
        assertEquals(7, counts shr 20)
    }
}
