package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.model.BattlefieldLayout
import org.drynor.core.model.ClanCitadel
import org.drynor.core.model.Clan
import org.drynor.core.model.CitadelPermission

object BattlefieldRules {
    const val EMPTY = 0
    const val MAX_EDITORS = 5
    const val SLOTS = 4

    const val NOT_IN_CLAN = "Hang on, you're not in this clan! You can't edit their battlefield."
    const val NO_PERMISSION = "Your rank isn't allowed to edit the battlefield."
    const val NO_BATTLEFIELD = "Your clan's battlefield has not been built yet."
    const val LOCKED = "Your battlefield must be upgraded before that layout can be used again."
    const val STALE = "That layout was saved from somewhere else since you loaded it. Load it again before saving over it."
    const val INVALID = "That battlefield layout is not valid."
    const val INVALID_OPTION = "That element cannot be placed with those settings."
    const val FULL = "There is no room on the battlefield for any more elements."

    private val SLOTS_BY_TIER = listOf(0, 2, 2, 2, 3, 3, 3, 4)

    fun allowedSlots(tier: Int): Int = SLOTS_BY_TIER[tier.coerceIn(0, SLOTS_BY_TIER.lastIndex)]

    fun allowedSlots(citadel: ClanCitadel): Int = allowedSlots(citadel.battlefield.tier)

    fun layout(citadel: ClanCitadel, slot: Int): BattlefieldLayout? = citadel.battlefieldLayouts.getOrNull(slot)

    fun revision(layouts: List<BattlefieldLayout>, slot: Int): Long = layouts.getOrNull(slot)?.revision ?: 0L

    fun mayEdit(clan: Clan, actor: String): Boolean =
        ClanRules.isMember(clan, actor) && CitadelPermission.EDIT_BATTLEFIELD.granted(clan, ClanRules.rankOf(clan, actor))

    fun judgeEdit(clan: Clan?, actor: String): ClanDecision = when {
        clan == null || !ClanRules.isMember(clan, actor) -> ClanDecision.Denied(NOT_IN_CLAN)
        !clan.citadel.founded -> ClanDecision.Denied(ClanRules.NO_CITADEL)
        !mayEdit(clan, actor) -> ClanDecision.Denied(NO_PERMISSION)
        allowedSlots(clan.citadel) == 0 -> ClanDecision.Denied(NO_BATTLEFIELD)
        else -> ClanDecision.Allowed
    }

    fun judgeSlot(clan: Clan?, actor: String, slot: Int): ClanDecision {
        val edit = judgeEdit(clan, actor)
        if (edit !is ClanDecision.Allowed || clan == null) return edit
        if (slot !in 0 until SLOTS) return ClanDecision.Denied(INVALID)
        return if (slot < allowedSlots(clan.citadel)) ClanDecision.Allowed else ClanDecision.Denied(LOCKED)
    }

    fun judgeSaveContent(clan: Clan?, actor: String, action: ClanAction.SaveBattlefieldLayout, tables: BattlefieldTables): ClanDecision {
        val slot = judgeSlot(clan, actor, action.slot)
        if (slot !is ClanDecision.Allowed) return slot
        return if (valid(action.elements, action.types, tables)) ClanDecision.Allowed else ClanDecision.Denied(INVALID)
    }

    fun judgeSave(clan: Clan?, actor: String, action: ClanAction.SaveBattlefieldLayout, tables: BattlefieldTables): ClanDecision {
        val content = judgeSaveContent(clan, actor, action, tables)
        if (content !is ClanDecision.Allowed || clan == null) return content
        return if (revision(clan.citadel.battlefieldLayouts, action.slot) == action.expectedSlotRevision) ClanDecision.Allowed else ClanDecision.Denied(STALE)
    }

    fun save(citadel: ClanCitadel, action: ClanAction.SaveBattlefieldLayout) {
        while (citadel.battlefieldLayouts.size <= action.slot) citadel.battlefieldLayouts += BattlefieldLayout()
        citadel.battlefieldLayouts[action.slot] = BattlefieldLayout().also {
            it.elements = action.elements.toMutableList()
            it.types = action.types.toMutableList()
            it.revision = action.expectedSlotRevision + 1
        }
    }

    fun valid(elements: List<Int>, types: List<Int>, tables: BattlefieldTables): Boolean {
        if (elements.size != BattlefieldLayout.ELEMENTS || types.size != BattlefieldLayout.TYPE_WORDS) return false
        return elements.indices.all { slot ->
            val type = BattlefieldElementWord.type(types, slot)
            if (type == EMPTY) return@all elements[slot] == 0
            val element = tables.element(type) ?: return@all false
            BattlefieldElementWord.valid(element, elements[slot])
        }
    }
}
