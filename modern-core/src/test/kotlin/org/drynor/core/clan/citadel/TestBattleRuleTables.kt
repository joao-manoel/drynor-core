package org.drynor.core.clan.citadel

object TestBattleRuleTables : BattleRuleTables {
    private val COUNTS = mapOf(
        BattleRule.LAYOUT to 4, BattleRule.MULTIWAY to 2, BattleRule.PVP to 2, BattleRule.KILL_REWARD to 4, BattleRule.TEAMS to 3,
        BattleRule.TEAM_POINTS to 16, BattleRule.PLAYER_POINTS to 16, BattleRule.TIME_LIMIT to 8, BattleRule.TIME_UP_WINNER to 4,
        BattleRule.NO_MELEE to 2, BattleRule.NO_RANGED to 2, BattleRule.MAGIC to 4, BattleRule.NO_SUMMONING to 2, BattleRule.NO_FOOD to 2,
        BattleRule.NO_DRINK to 2, BattleRule.NO_PRAYER to 2, BattleRule.TACKLE to 2, BattleRule.NIGHT to 2,
    )
    private val END_POINTS = listOf(null, 5, 10, 20, 50, 100, 250, 500, 1000, 1500, 3000, 5000, 10000, 15000, 30000, 65000)
    private val KILL_REWARDS = listOf(0, BattleSettings.KEY_REWARD, 1, 5)

    override fun optionCount(rule: BattleRule): Int = COUNTS.getValue(rule)

    override fun endPoints(index: Int): Int? = END_POINTS.getOrNull(index)

    override fun killReward(index: Int): Int = KILL_REWARDS.getOrElse(index) { 0 }
}
