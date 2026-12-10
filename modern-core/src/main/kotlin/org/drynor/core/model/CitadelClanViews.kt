package org.drynor.core.model

import kotlinx.serialization.Serializable

@Serializable
class ClanMotif(
    var topSymbol: Int = 1,
    var bottomSymbol: Int = 2,
    var topSymbolColour: Int = 6716,
    var bottomSymbolColour: Int = 6716,
    var primaryColour: Int = 42550,
    var secondaryColour: Int = 39382,
) {
    fun colours(): IntArray = intArrayOf(topSymbolColour, bottomSymbolColour, primaryColour, secondaryColour)

    fun copy(): ClanMotif = ClanMotif(topSymbol, bottomSymbol, topSymbolColour, bottomSymbolColour, primaryColour, secondaryColour)

    override fun equals(other: Any?): Boolean = other is ClanMotif && topSymbol == other.topSymbol &&
        bottomSymbol == other.bottomSymbol && colours().contentEquals(other.colours())

    override fun hashCode(): Int = 31 * (31 * topSymbol + bottomSymbol) + colours().contentHashCode()
}

@Serializable
class ClanKeyword(
    var category: Int = 0,
    var keyword: Int = 0,
) {
    fun copy(): ClanKeyword = ClanKeyword(category, keyword)

    override fun equals(other: Any?): Boolean = other is ClanKeyword && category == other.category && keyword == other.keyword

    override fun hashCode(): Int = 31 * category + keyword
}

@Serializable
class CitadelPermissions(
    var recruit: MutableSet<ClanRank> = CitadelPermission.RECRUIT.defaultRanks(),
    var lockKeep: MutableSet<ClanRank> = CitadelPermission.LOCK_KEEP.defaultRanks(),
    var lockCitadel: MutableSet<ClanRank> = CitadelPermission.LOCK_CITADEL.defaultRanks(),
    var enterKeep: MutableSet<ClanRank> = CitadelPermission.ENTER_KEEP.defaultRanks(),
    var enterCitadel: MutableSet<ClanRank> = CitadelPermission.ENTER_CITADEL.defaultRanks(),
    var startBattle: MutableSet<ClanRank> = CitadelPermission.START_BATTLE.defaultRanks(),
    var leadRatedClanWars: MutableSet<ClanRank> = CitadelPermission.LEAD_RATED_CLAN_WARS.defaultRanks(),
    var startVote: MutableSet<ClanRank> = CitadelPermission.START_VOTE.defaultRanks(),
    var startMeeting: MutableSet<ClanRank> = CitadelPermission.START_MEETING.defaultRanks(),
    var partyTech: MutableSet<ClanRank> = CitadelPermission.PARTY_TECH.defaultRanks(),
    var theatreTech: MutableSet<ClanRank> = CitadelPermission.THEATRE_TECH.defaultRanks(),
    var addNotice: MutableSet<ClanRank> = CitadelPermission.ADD_NOTICE.defaultRanks(),
    var addSignpost: MutableSet<ClanRank> = CitadelPermission.ADD_SIGNPOST.defaultRanks(),
    var editBattlefield: MutableSet<ClanRank> = CitadelPermission.EDIT_BATTLEFIELD.defaultRanks(),
    var upgradeCitadel: MutableSet<ClanRank> = CitadelPermission.UPGRADE_CITADEL.defaultRanks(),
    var downgradeCitadel: MutableSet<ClanRank> = CitadelPermission.DOWNGRADE_CITADEL.defaultRanks(),
    var transferResources: MutableSet<ClanRank> = CitadelPermission.TRANSFER_RESOURCES.defaultRanks(),
    var setGatheringGoal: MutableSet<ClanRank> = CitadelPermission.SET_GATHERING_GOAL.defaultRanks(),
    var moveBuildTick: MutableSet<ClanRank> = CitadelPermission.MOVE_BUILD_TICK.defaultRanks(),
    var changeLanguage: MutableSet<ClanRank> = CitadelPermission.CHANGE_LANGUAGE.defaultRanks(),
    var lockSkillPlots: MutableSet<ClanRank> = CitadelPermission.LOCK_SKILL_PLOTS.defaultRanks(),
    var checkResources: MutableSet<ClanRank> = CitadelPermission.CHECK_RESOURCES.defaultRanks(),
) {
    fun copy(): CitadelPermissions = CitadelPermissions(
        recruit.toMutableSet(), lockKeep.toMutableSet(), lockCitadel.toMutableSet(), enterKeep.toMutableSet(),
        enterCitadel.toMutableSet(), startBattle.toMutableSet(), leadRatedClanWars.toMutableSet(), startVote.toMutableSet(),
        startMeeting.toMutableSet(), partyTech.toMutableSet(), theatreTech.toMutableSet(), addNotice.toMutableSet(),
        addSignpost.toMutableSet(), editBattlefield.toMutableSet(), upgradeCitadel.toMutableSet(), downgradeCitadel.toMutableSet(),
        transferResources.toMutableSet(), setGatheringGoal.toMutableSet(), moveBuildTick.toMutableSet(), changeLanguage.toMutableSet(),
        lockSkillPlots.toMutableSet(), checkResources.toMutableSet(),
    )
}

