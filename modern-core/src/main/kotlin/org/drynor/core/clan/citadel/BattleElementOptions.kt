package org.drynor.core.clan.citadel

import org.drynor.core.Constants
import org.drynor.core.gameval.gen.Obj
import org.drynor.core.model.Item

sealed interface BattleReward {
    data object None : BattleReward
    data object Key : BattleReward
    data class Points(val amount: Int) : BattleReward
}

sealed interface BattleRespawn {
    data object Never : BattleRespawn
    data class After(val ticks: Int) : BattleRespawn
    data class NextGoal(val side: BattleSide?) : BattleRespawn {
        fun matches(scored: BattleSide): Boolean = side == null || side == scored
    }
}

sealed interface BattleDamage {
    fun of(maxHitpoints: Int): Int

    data class Absolute(val lifepoints: Int) : BattleDamage {
        override fun of(maxHitpoints: Int): Int = lifepoints
    }

    data class Percent(val percent: Int) : BattleDamage {
        override fun of(maxHitpoints: Int): Int = (maxHitpoints.toLong() * percent / 100).toInt().coerceAtLeast(1)
    }
}

enum class BattleBarrierSkill(val stat: Int?) {
    KEY(null),
    STRENGTH(Constants.STRENGTH),
    WOODCUTTING(Constants.WOODCUTTING),
    MINING(Constants.MINING),
    THIEVING(Constants.THIEVING),
}

sealed interface BattleStatEffect {
    fun target(base: Int): Int

    data object Reset : BattleStatEffect {
        override fun target(base: Int): Int = base
    }

    data class Raise(val amount: Int) : BattleStatEffect {
        override fun target(base: Int): Int = base + amount
    }

    data class RaisePercent(val percent: Int) : BattleStatEffect {
        override fun target(base: Int): Int = base + base * percent / 100
    }

    data class Lower(val amount: Int) : BattleStatEffect {
        override fun target(base: Int): Int = (base - amount).coerceAtLeast(0)
    }

    data class LowerPercent(val percent: Int) : BattleStatEffect {
        override fun target(base: Int): Int = (base - base * percent / 100).coerceAtLeast(0)
    }

    data object Zero : BattleStatEffect {
        override fun target(base: Int): Int = 0
    }
}

enum class BattleAttribute { HEALTH, RUN_ENERGY, SPECIAL_ATTACK, PRAYER_POINTS }

enum class BattleBallRule(val kickable: Boolean, val carriable: Boolean) {
    KICKED(true, false),
    CARRIED(false, true),
    KICKED_AND_CARRIED(true, true),
}

enum class BattleCarrierMovement { NORMAL, NO_RUN, FROZEN }

enum class BattleItem(val items: List<Item>, val tracked: Boolean = false) {
    KEY(listOf(Item(Obj.clan_field_key))),
    HEALING_POTION(listOf(Item(Obj.clan_field_healingpotion))),
    HATCHET(listOf(Item(Obj.clan_field_hatchet))),
    PICKAXE(listOf(Item(Obj.clan_field_pickaxe))),
    RUNES(
        listOf(Item(Obj.airrune, 50), Item(Obj.waterrune, 50), Item(Obj.earthrune, 50), Item(Obj.firerune, 50), Item(Obj.mindrune, 50), Item(Obj.chaosrune, 20)),
        tracked = true,
    ),
    ARROWS_BRONZE(listOf(Item(Obj.clan_field_arrow_bronze, 50))),
    ARROWS_RUNE(listOf(Item(Obj.clan_field_arrow_rune, 50))),
}

enum class BattleMonsterStyle { MELEE, RANGED, MAGIC }

data class BattleMonsterStats(val level: Int, val hitpoints: Int, val maxHit: Int, val stat: Int, val attackSpeed: Int)

object BattleElementOptions {
    private const val TICK_MILLIS = 600
    private const val MILLIS_PER_SECOND = 1000

    private val REWARDS: List<BattleReward> = listOf(BattleReward.None, BattleReward.Key) +
        listOf(1, 2, 3, 4, 5, 7, 10, 12, 15).map(BattleReward::Points)

    private val RESPAWN_SECONDS = listOf(0, 15, 30, 45, 60, 90, 120, 300)

    val RESPAWNS: List<BattleRespawn> = listOf(BattleRespawn.Never) +
        RESPAWN_SECONDS.map { BattleRespawn.After(it * MILLIS_PER_SECOND / TICK_MILLIS) } +
        listOf(BattleRespawn.NextGoal(null), BattleRespawn.NextGoal(BattleSide.RED), BattleRespawn.NextGoal(BattleSide.BLUE))

    private val SPIKES: List<BattleDamage> = listOf(5, 10, 50, 100, 200, 300, 500, 750, 1000).map(BattleDamage::Absolute) +
        listOf(5, 10, 25, 33, 50, 75, 100).map(BattleDamage::Percent)

    val RESILIENCE = listOf(10, 30, 60, 120, 240, 480)

    private val AGILITY_LEVELS = (0..95 step 5).toList() + listOf(99, 100)

    val POWER_UP_STATS = listOf(
        Constants.ATTACK, Constants.STRENGTH, Constants.RANGE, Constants.MAGIC,
        Constants.HITPOINTS, Constants.PRAYER, Constants.AGILITY, Constants.SUMMONING,
    )

    val STAT_EFFECTS: List<BattleStatEffect> = listOf(BattleStatEffect.Reset) +
        listOf(1, 2, 3, 5, 10).map(BattleStatEffect::Raise) +
        listOf(BattleStatEffect.RaisePercent(10)) +
        listOf(1, 2, 3, 5, 10).map(BattleStatEffect::Lower) +
        listOf(10, 25, 50, 75).map(BattleStatEffect::LowerPercent) +
        listOf(BattleStatEffect.Zero)

    private val ATTRIBUTE_PERCENTS = listOf(100, 75, 50, 25, 0)

    private val VANISH_USES: List<Int?> = listOf(null, 1, 2, 3, 5, 7, 10, 15, 25, 30, 40, 50, 75, 100)

    val MONSTER_LEVELS = listOf(30, 60, 90, 120, 150)

    val FLAG_MOVEMENTS = listOf(BattleCarrierMovement.NORMAL, BattleCarrierMovement.NO_RUN)

    val CARRIER_CLIMBS = listOf(true, false)

    val OWN_TEAM_TAKES_FLAG = listOf(true, false)

    fun reward(index: Int): BattleReward = REWARDS.getOrElse(index) { BattleReward.None }

    fun respawn(index: Int): BattleRespawn = RESPAWNS.getOrElse(index) { BattleRespawn.Never }

    fun spikeDamage(index: Int): BattleDamage = SPIKES.getOrElse(index) { SPIKES.first() }

    fun barrierSkill(index: Int): BattleBarrierSkill = BattleBarrierSkill.entries.getOrElse(index) { BattleBarrierSkill.KEY }

    fun resilience(index: Int): Int = RESILIENCE.getOrElse(index) { RESILIENCE.first() }

    fun agilityLevel(index: Int): Int = AGILITY_LEVELS.getOrElse(index) { 0 }

    fun powerUpStat(index: Int): Int = POWER_UP_STATS.getOrElse(index) { POWER_UP_STATS.first() }

    fun statEffect(index: Int): BattleStatEffect = STAT_EFFECTS.getOrElse(index) { BattleStatEffect.Reset }

    fun attribute(index: Int): BattleAttribute = BattleAttribute.entries.getOrElse(index) { BattleAttribute.HEALTH }

    fun attributePercent(index: Int): Int = ATTRIBUTE_PERCENTS.getOrElse(index) { ATTRIBUTE_PERCENTS.first() }

    fun vanishUses(index: Int): Int? = VANISH_USES.getOrNull(index)

    fun monsterLevel(index: Int): Int = MONSTER_LEVELS.getOrElse(index) { MONSTER_LEVELS.first() }

    fun ballRule(index: Int): BattleBallRule = BattleBallRule.entries.getOrElse(index) { BattleBallRule.KICKED }

    fun ballMovement(index: Int): BattleCarrierMovement = BattleCarrierMovement.entries.getOrElse(index) { BattleCarrierMovement.NORMAL }

    fun flagMovement(index: Int): BattleCarrierMovement = FLAG_MOVEMENTS.getOrElse(index) { FLAG_MOVEMENTS.first() }

    fun carrierClimbs(index: Int): Boolean = CARRIER_CLIMBS.getOrElse(index) { CARRIER_CLIMBS.first() }

    fun ownTeamTakesFlag(index: Int): Boolean = OWN_TEAM_TAKES_FLAG.getOrElse(index) { OWN_TEAM_TAKES_FLAG.first() }

    fun itemSpawn(index: Int): BattleItem = BattleItem.entries.getOrElse(index) { BattleItem.KEY }

    fun monster(style: BattleMonsterStyle, levelIndex: Int): BattleMonsterStats {
        val level = monsterLevel(levelIndex)
        return when (style) {
            BattleMonsterStyle.MELEE -> BattleMonsterStats(level, level * 6, level * 3 / 5, level * 2 / 3, 4)
            BattleMonsterStyle.RANGED -> BattleMonsterStats(level, level * 5, level * 9 / 10, level * 2 / 3, 3)
            BattleMonsterStyle.MAGIC -> BattleMonsterStats(level, level * 7, level * 7 / 5, level * 2 / 3, 5)
        }
    }

    fun tackled(tacklerAgility: Int, carrierAgility: Int, roll: Double): Boolean =
        roll * (tacklerAgility + carrierAgility).coerceAtLeast(1) < tacklerAgility.coerceAtLeast(1)
}
