package org.drynor.core.clan.citadel

import org.drynor.core.cache.EnumDefinitions
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.gameval.gen.Enum
import org.drynor.core.gameval.gen.Varbit
import org.drynor.core.model.Clan
import org.drynor.core.model.CitadelPermission

enum class BattleRule(val enum: Int, val varbit: Int, val field: BattlefieldField) {
    LAYOUT(Enum.clan_field_rules_layout, Varbit.clan_field_rules_layout, BattlefieldField(29, 2)),
    MULTIWAY(Enum.clan_field_rules_multiway, Varbit.clan_field_rules_multiway, BattlefieldField(25, 1)),
    PVP(Enum.clan_field_rules_pvp, Varbit.clan_field_rules_pvp, BattlefieldField(26, 1)),
    KILL_REWARD(Enum.clan_field_rules_pointsforkilling, Varbit.clan_field_rules_pointsforkilling, BattlefieldField(23, 2)),
    TEAMS(Enum.clan_field_rules_enableteams, Varbit.clan_field_rules_enableteams, BattlefieldField(0, 2)),
    TEAM_POINTS(Enum.clan_field_rules_endcondition_teampoints, Varbit.clan_field_rules_endcondition_teampoints, BattlefieldField(2, 4)),
    PLAYER_POINTS(Enum.clan_field_rules_endcondition_playerpoints, Varbit.clan_field_rules_endcondition_playerpoints, BattlefieldField(6, 4)),
    TIME_LIMIT(Enum.clan_field_rules_endcondition_timelimit, Varbit.clan_field_rules_endcondition_timelimit, BattlefieldField(10, 3)),
    TIME_UP_WINNER(Enum.clan_field_rules_endcondition_timelimitcriterion, Varbit.clan_field_rules_endcondition_timelimitcriterion, BattlefieldField(13, 2)),
    NO_MELEE(Enum.clan_field_rules_nomelee, Varbit.clan_field_rules_nomelee, BattlefieldField(15, 1)),
    NO_RANGED(Enum.clan_field_rules_noranged, Varbit.clan_field_rules_noranged, BattlefieldField(16, 1)),
    MAGIC(Enum.clan_field_rules_nomagic, Varbit.clan_field_rules_nomagic, BattlefieldField(17, 2)),
    NO_SUMMONING(Enum.clan_field_rules_nosummoning, Varbit.clan_field_rules_nosummoning, BattlefieldField(19, 1)),
    NO_FOOD(Enum.clan_field_rules_nofood, Varbit.clan_field_rules_noeating, BattlefieldField(20, 1)),
    NO_DRINK(Enum.clan_field_rules_nodrink, Varbit.clan_field_rules_nodrinking, BattlefieldField(21, 1)),
    NO_PRAYER(Enum.clan_field_rules_noprayer, Varbit.clan_field_rules_noprayer, BattlefieldField(22, 1)),
    TACKLE(Enum.clan_field_rules_tackle, Varbit.clan_field_rules_tackleenabled, BattlefieldField(27, 1)),
    NIGHT(Enum.clan_field_rules_night, Varbit.clan_field_rules_night, BattlefieldField(28, 1)),
    ;

    fun read(word: Int): Int = field.read(word)

    fun write(word: Int, value: Int): Int = (word and (field.max shl field.shift).inv()) or ((value and field.max) shl field.shift)
}

enum class BattleTeams { NONE, OPTIONAL, ENFORCED }

enum class BattleMagic { ALL, STANDARD, BINDING, NONE }

enum class BattleTimeUp { NONE, TOP_PLAYER, TOP_TEAM_POINTS, TOP_TEAM_PLAYERS }

interface BattleRuleTables {
    fun optionCount(rule: BattleRule): Int

    fun endPoints(index: Int): Int?

    fun killReward(index: Int): Int
}

object CacheBattleRuleTables : BattleRuleTables {
    private const val NO_LIMIT = Int.MAX_VALUE

    override fun optionCount(rule: BattleRule): Int = EnumDefinitions.getEnum(rule.enum).getSize()

    override fun endPoints(index: Int): Int? =
        if (index == 0) null else EnumDefinitions.getEnum(Enum.clan_field_rules_endcondition_points).getInt(index).takeIf { it in 1 until NO_LIMIT }

    override fun killReward(index: Int): Int = EnumDefinitions.getEnum(Enum.clan_field_rules_pointsforkilling_int).getInt(index)
}

data class BattleRuleChoice(val rule: BattleRule, val value: Int)

class BattleDropdown(private val tables: BattleRuleTables) {
    val offsets: List<Int> = BattleRule.entries.runningFold(0) { offset, rule -> offset + tables.optionCount(rule) }.dropLast(1)

    val size: Int = offsets.last() + tables.optionCount(BattleRule.entries.last())

    fun decode(slot: Int): BattleRuleChoice? {
        if (slot !in 0 until size) return null
        val row = offsets.indexOfLast { it <= slot }
        return BattleRuleChoice(BattleRule.entries[row], slot - offsets[row])
    }
}

class BattleSettings(val word: Int, private val tables: BattleRuleTables) {
    fun value(rule: BattleRule): Int = rule.read(word)

    private fun flag(rule: BattleRule): Boolean = value(rule) != 0

    val layout: Int get() = value(BattleRule.LAYOUT)
    val multiway: Boolean get() = flag(BattleRule.MULTIWAY)
    val pvp: Boolean get() = flag(BattleRule.PVP)
    val teams: BattleTeams get() = BattleTeams.entries.getOrElse(value(BattleRule.TEAMS)) { BattleTeams.NONE }
    val killReward: Int get() = tables.killReward(value(BattleRule.KILL_REWARD))
    val killRewardsKey: Boolean get() = killReward == KEY_REWARD
    val killPoints: Int get() = killReward.coerceAtLeast(0)
    val teamTarget: Int? get() = if (teams == BattleTeams.NONE) null else tables.endPoints(value(BattleRule.TEAM_POINTS))
    val playerTarget: Int? get() = tables.endPoints(value(BattleRule.PLAYER_POINTS))
    val timeLimitMinutes: Int? get() = BattleRules.TIME_LIMIT_MINUTES.getOrNull(value(BattleRule.TIME_LIMIT))
    val timeUp: BattleTimeUp get() = BattleTimeUp.entries.getOrElse(value(BattleRule.TIME_UP_WINNER)) { BattleTimeUp.NONE }
    val noMelee: Boolean get() = flag(BattleRule.NO_MELEE)
    val noRanged: Boolean get() = flag(BattleRule.NO_RANGED)
    val magic: BattleMagic get() = BattleMagic.entries.getOrElse(value(BattleRule.MAGIC)) { BattleMagic.ALL }
    val noSummoning: Boolean get() = flag(BattleRule.NO_SUMMONING)
    val noFood: Boolean get() = flag(BattleRule.NO_FOOD)
    val noDrink: Boolean get() = flag(BattleRule.NO_DRINK)
    val noPrayer: Boolean get() = flag(BattleRule.NO_PRAYER)
    val tackle: Boolean get() = flag(BattleRule.TACKLE)
    val night: Boolean get() = flag(BattleRule.NIGHT)

    companion object {
        const val KEY_REWARD = -1
    }
}

object BattleRules {
    const val NOT_IN_CLAN = "Hang on, you're not in this clan! You'll have to let someone else start the battle."
    const val NO_PERMISSION = "Your rank isn't allowed to start battles."
    const val NOT_INITIATOR = "You are not the person who initiated this battle. If you want to initiate a battle, speak to the battlemaster in your citadel."

    val TIME_LIMIT_MINUTES: List<Int?> = listOf(null, 5, 10, 15, 30, 45, 60, 120)

    private val PLAYER_CAPS = listOf(0, 20, 30, 40, 60, 80, 100, 120)

    fun playerCap(tier: Int): Int = PLAYER_CAPS[tier.coerceIn(0, PLAYER_CAPS.lastIndex)]

    fun mayStart(clan: Clan, actor: String): Boolean =
        ClanRules.isMember(clan, actor) && CitadelPermission.START_BATTLE.granted(clan, ClanRules.rankOf(clan, actor))

    fun judgeStart(clan: Clan?, actor: String): ClanDecision = when {
        clan == null || !ClanRules.isMember(clan, actor) -> ClanDecision.Denied(NOT_IN_CLAN)
        !clan.citadel.founded -> ClanDecision.Denied(ClanRules.NO_CITADEL)
        !mayStart(clan, actor) -> ClanDecision.Denied(NO_PERMISSION)
        BattlefieldRules.allowedSlots(clan.citadel) == 0 -> ClanDecision.Denied(BattlefieldRules.NO_BATTLEFIELD)
        else -> ClanDecision.Allowed
    }

    fun judgeLayout(clan: Clan, slot: Int): ClanDecision = when {
        slot !in 0 until BattlefieldRules.SLOTS -> ClanDecision.Denied(BattlefieldRules.INVALID)
        slot >= BattlefieldRules.allowedSlots(clan.citadel) -> ClanDecision.Denied(BattlefieldRules.LOCKED)
        else -> ClanDecision.Allowed
    }

    fun select(word: Int, choice: BattleRuleChoice, allowedSlots: Int, tables: BattleRuleTables): Int? {
        val count = if (choice.rule == BattleRule.LAYOUT) minOf(tables.optionCount(choice.rule), allowedSlots) else tables.optionCount(choice.rule)
        if (choice.value !in 0 until count || choice.value > choice.rule.field.max) return null
        return choice.rule.write(word, choice.value)
    }
}
