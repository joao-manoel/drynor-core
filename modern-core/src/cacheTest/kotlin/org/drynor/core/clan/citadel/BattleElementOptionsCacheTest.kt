package org.drynor.core.clan.citadel

import org.drynor.core.Constants
import org.drynor.core.cache.EnumDefinitions
import org.drynor.core.cache.NPCDefinitions
import org.drynor.core.gameval.gen.Enum
import org.drynor.core.gameval.gen.Npc
import kotlin.test.Test
import kotlin.test.assertEquals

class BattleElementOptionsCacheTest {

    private fun labels(enum: Int): List<String> {
        val definition = EnumDefinitions.getEnum(enum)
        return definition.getValues().keys.sorted().map { definition.getString(it) }
    }

    private fun leadingNumber(label: String): Int? = label.dropWhile { !it.isDigit() }.takeWhile(Char::isDigit).toIntOrNull()

    private fun entryName(label: String): String = label.uppercase().replace(" (", "_").replace(")", "").replace(' ', '_')

    private val movements = mapOf("Moves normally" to BattleCarrierMovement.NORMAL, "Cannot run" to BattleCarrierMovement.NO_RUN, "Cannot move" to BattleCarrierMovement.FROZEN)

    private fun statEffect(label: String): BattleStatEffect {
        val number = leadingNumber(label)
        val percent = label.endsWith("%")
        return when {
            label == "Reset" -> BattleStatEffect.Reset
            number == 0 -> BattleStatEffect.Zero
            label.startsWith("Increase") -> if (percent) BattleStatEffect.RaisePercent(number!!) else BattleStatEffect.Raise(number!!)
            else -> if (percent) BattleStatEffect.LowerPercent(number!!) else BattleStatEffect.Lower(number!!)
        }
    }

    @Test
    fun `rewards match enum 3949`() {
        val expected = labels(Enum.clan_field_options_rewards).map { label ->
            when (label) {
                "Nothing" -> BattleReward.None
                "A key" -> BattleReward.Key
                else -> BattleReward.Points(leadingNumber(label)!!)
            }
        }
        assertEquals(expected, expected.indices.map(BattleElementOptions::reward))
    }

    @Test
    fun `respawns match enum 3951`() {
        val labels = labels(Enum.clan_field_options_respawntime)
        assertEquals(BattleElementOptions.RESPAWNS.size, labels.size)
        assertEquals(BattleRespawn.Never, BattleElementOptions.respawn(labels.indexOf("Never")))
        assertEquals(BattleRespawn.After(0), BattleElementOptions.respawn(labels.indexOf("Immediate")))
        for ((index, label) in labels.withIndex()) {
            val after = BattleElementOptions.respawn(index) as? BattleRespawn.After ?: continue
            val seconds = when {
                label == "Immediate" -> 0.0
                label.endsWith("secs") -> label.substringBefore(' ').toDouble()
                else -> label.substringBefore(' ').toDouble() * 60
            }
            assertEquals((seconds * 1000 / 600).toInt(), after.ticks, label)
        }
        assertEquals(BattleRespawn.NextGoal(BattleSide.BLUE), BattleElementOptions.respawn(labels.indexOf("Next blue goal")))
    }

    @Test
    fun `spike damage matches enum 3953`() {
        for ((index, label) in labels(Enum.clan_field_options_spikes).withIndex()) {
            val number = leadingNumber(label)!!
            val expected = if (label.endsWith("%")) BattleDamage.Percent(number) else BattleDamage.Absolute(number)
            assertEquals(expected, BattleElementOptions.spikeDamage(index), label)
        }
    }

    @Test
    fun `agility levels match enum 3964`() {
        for ((index, label) in labels(Enum.clan_field_options_agilityobstacle_level).withIndex()) {
            assertEquals(leadingNumber(label) ?: 0, BattleElementOptions.agilityLevel(index), label)
        }
    }

    @Test
    fun `power-up stats and attributes follow enums 3966, 3970 and 3971`() {
        val names = labels(Enum.clan_field_options_powerup_stat)
        assertEquals(names.map { it.lowercase() }, names.indices.map { Constants.SKILL_NAME[BattleElementOptions.powerUpStat(it)].lowercase() })
        assertEquals(BattleAttribute.entries.size, labels(Enum.clan_field_options_powerup_other).size)
        for ((index, label) in labels(Enum.clan_field_options_powerup_other_amounts).withIndex()) {
            assertEquals(leadingNumber(label) ?: 0, BattleElementOptions.attributePercent(index), label)
        }
    }

    @Test
    fun `stat power-up effects follow enum 3968`() {
        val labels = labels(Enum.clan_field_options_powerup_stat_amounts)
        assertEquals(BattleElementOptions.STAT_EFFECTS, labels.map(::statEffect))
    }

    @Test
    fun `barrier skills follow enum 3955 and resilience covers enum 3962`() {
        val skills = labels(Enum.clan_field_options_barrier_skill).map { if (it == "A key") BattleBarrierSkill.KEY else BattleBarrierSkill.valueOf(entryName(it)) }
        assertEquals(BattleBarrierSkill.entries, skills)
        assertEquals(skills, skills.indices.map(BattleElementOptions::barrierSkill))
        assertEquals(BattleElementOptions.RESILIENCE.size, labels(Enum.clan_field_options_barrier_difficulty).size)
    }

    @Test
    fun `item spawns follow enum 3985`() {
        val items = labels(Enum.clan_field_options_itemspawn).map { BattleItem.valueOf(entryName(it)) }
        assertEquals(BattleItem.entries, items)
        assertEquals(items, items.indices.map(BattleElementOptions::itemSpawn))
    }

    @Test
    fun `vanish uses and monster levels match enums 3973 and 3975`() {
        for ((index, label) in labels(Enum.clan_field_options_waypoint_multiuse).withIndex()) {
            assertEquals(leadingNumber(label), BattleElementOptions.vanishUses(index), label)
        }
        assertEquals(labels(Enum.clan_field_options_monsterlevels).map { leadingNumber(it) }, BattleElementOptions.MONSTER_LEVELS)
        val mages = listOf(Npc.clan_field_magic_red_30, Npc.clan_field_magic_red_60, Npc.clan_field_magic_red_90, Npc.clan_field_magic_red_120, Npc.clan_field_magic_red_150)
        assertEquals(BattleElementOptions.MONSTER_LEVELS, mages.map { NPCDefinitions.getDefs(it).combatLevel })
    }

    @Test
    fun `carrier rules follow enums 3987 to 3993`() {
        val rules = labels(Enum.clan_field_options_ballrules).map { BattleBallRule.valueOf(entryName(it)) }
        assertEquals(BattleBallRule.entries, rules)
        assertEquals(rules, rules.indices.map(BattleElementOptions::ballRule))
        val ballMovements = labels(Enum.clan_field_options_ballwalkrules).map(movements::getValue)
        assertEquals(BattleCarrierMovement.entries, ballMovements)
        assertEquals(ballMovements, ballMovements.indices.map(BattleElementOptions::ballMovement))
        assertEquals(BattleElementOptions.FLAG_MOVEMENTS, labels(Enum.clan_field_options_flagwalkrules).map(movements::getValue))
        assertEquals(BattleElementOptions.CARRIER_CLIMBS, labels(Enum.clan_field_options_agilityobstaclesrules).map { it == "Yes" })
        assertEquals(BattleElementOptions.OWN_TEAM_TAKES_FLAG, labels(Enum.clan_field_options_flagownteamrules).map { it == "Yes" })
    }
}
