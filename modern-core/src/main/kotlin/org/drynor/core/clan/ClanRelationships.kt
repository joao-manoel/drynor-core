package org.drynor.core.clan

import org.drynor.core.model.Clan
import org.drynor.core.model.CitadelPermission
import org.drynor.core.model.ClanRelationship

object ClanRelationships {
    const val MAX_RELATIONSHIPS = 9

    const val NEMESIS = -2
    const val ENEMY = -1
    const val NEUTRAL = 0
    const val FRIEND = 1
    const val ALLY = 2

    const val VIEW_ALLIED = 0
    const val VIEW_FRIENDLY = 1
    const val VIEW_NEUTRAL = 2
    const val VIEW_LISTED = 3
    const val VIEW_ANYONE = 4

    const val BAD_SLOT = "There is no such clan relationship slot."
    const val BAD_RELATION = "That is not a clan relationship."
    const val EMPTY_SLOT = "There is no clan relationship in that slot."
    const val SELF = "Your clan cannot have a relationship with itself."
    const val DUPLICATE = "Your clan already has a relationship with that clan."

    val SLOTS: IntRange = 0 until MAX_RELATIONSHIPS
    val RELATIONS: IntRange = NEMESIS..ALLY

    fun relationship(clan: Clan, slot: Int): ClanRelationship? =
        clan.citadel.relationships.getOrNull(slot)?.takeIf { it.clanName.isNotEmpty() }

    fun relationOf(owner: Clan, clanName: String): Int? =
        owner.citadel.relationships.firstOrNull { it.clanName.isNotEmpty() && it.clanName.equals(clanName, ignoreCase = true) }?.relation

    fun canEdit(clan: Clan, username: String): Boolean =
        ClanRules.isMember(clan, username) && CitadelPermission.ADD_SIGNPOST.granted(clan, ClanRules.rankOf(clan, username))

    fun canView(owner: Clan, viewer: String, viewerClan: String?): Boolean {
        if (ClanRules.isMember(owner, viewer)) return true
        val threshold = owner.citadel.signpostViewing
        if (threshold >= VIEW_ANYONE) return true
        val relation = viewerClan?.let { relationOf(owner, it) } ?: return false
        return when (threshold) {
            VIEW_LISTED -> true
            VIEW_NEUTRAL -> relation >= NEUTRAL
            VIEW_FRIENDLY -> relation >= FRIEND
            else -> relation == ALLY
        }
    }

    fun setRefusal(clan: Clan, actor: String, slot: Int, clanName: String, relation: Int): String? {
        if (!canEdit(clan, actor)) return ClanRules.NO_PERMISSION
        if (slot !in SLOTS) return BAD_SLOT
        if (relation !in RELATIONS) return BAD_RELATION
        val name = clanName.trim()
        if (name.isEmpty()) return ClanRules.CLAN_NOT_FOUND
        if (name.equals(clan.name, ignoreCase = true)) return SELF
        val taken = clan.citadel.relationships.withIndex().any { (index, it) -> index != slot && it.clanName.equals(name, ignoreCase = true) }
        return if (taken) DUPLICATE else null
    }

    fun judgeSet(clan: Clan, actor: String, slot: Int, clanName: String, relation: Int): ClanDecision =
        decide(setRefusal(clan, actor, slot, clanName, relation))

    fun set(clan: Clan, actor: String, slot: Int, clanName: String, target: Clan?, relation: Int): ClanDecision {
        setRefusal(clan, actor, slot, clanName, relation)?.let { return ClanDecision.Denied(it) }
        if (target == null) return ClanDecision.Denied(ClanRules.CLAN_NOT_FOUND)
        setRefusal(clan, actor, slot, target.name, relation)?.let { return ClanDecision.Denied(it) }
        val relationships = clan.citadel.relationships
        while (relationships.size <= slot) relationships += ClanRelationship()
        relationships[slot] = ClanRelationship().also {
            it.clanName = target.name
            it.relation = relation
        }
        return ClanDecision.Allowed
    }

    fun removeRefusal(clan: Clan, actor: String, slot: Int): String? {
        if (!canEdit(clan, actor)) return ClanRules.NO_PERMISSION
        if (slot !in SLOTS) return BAD_SLOT
        if (clan.citadel.relationships.getOrNull(slot)?.clanName.isNullOrEmpty()) return EMPTY_SLOT
        return null
    }

    fun judgeRemove(clan: Clan, actor: String, slot: Int): ClanDecision = decide(removeRefusal(clan, actor, slot))

    fun remove(clan: Clan, actor: String, slot: Int): ClanDecision {
        val decision = judgeRemove(clan, actor, slot)
        if (!decision.allowed) return decision
        val relationships = clan.citadel.relationships
        relationships[slot] = ClanRelationship()
        while (relationships.isNotEmpty() && relationships.last().clanName.isEmpty()) relationships.removeAt(relationships.lastIndex)
        return decision
    }

    private fun decide(refusal: String?): ClanDecision = refusal?.let { ClanDecision.Denied(it) } ?: ClanDecision.Allowed
}
