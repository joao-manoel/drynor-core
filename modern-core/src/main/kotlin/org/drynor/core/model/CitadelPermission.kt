package org.drynor.core.model

import kotlinx.serialization.Serializable
import org.drynor.core.gameval.gen.Varbitclansetting
import org.drynor.core.gameval.gen.Varc

@Serializable
enum class CitadelPermission(
    val varc: Int,
    firstRank: ClanRank,
    vararg settings: Int,
    private val defaultFrom: ClanRank = ClanRank.RECRUIT,
    val minimumRank: ClanRank = firstRank,
    holder: CitadelPermission? = null,
) {
    RECRUIT(
        Varc.clan_permissions_recruit, ClanRank.RECRUIT,
        Varbitclansetting.clan_permissions_recruit_canrecruit, Varbitclansetting.clan_permissions_corporal_canrecruit,
        Varbitclansetting.clan_permissions_sergeant_canrecruit, Varbitclansetting.clan_permissions_lieutenant_canrecruit,
        Varbitclansetting.clan_permissions_captain_canrecruit, Varbitclansetting.clan_permissions_general_canrecruit,
        Varbitclansetting.clan_permissions_admin_canrecruit, Varbitclansetting.clan_permissions_organiser_canrecruit,
        Varbitclansetting.clan_permissions_coordinator_canrecruit, Varbitclansetting.clan_permissions_overseer_canrecruit,
        Varbitclansetting.clan_permissions_deputyowner_canrecruit,
        defaultFrom = ClanRank.GENERAL,
    ),
    LOCK_KEEP(
        Varc.varc_1572, ClanRank.ADMIN,
        Varbitclansetting.clan_permissions_admin_canlockkeep, Varbitclansetting.clan_permissions_organiser_canlockkeep,
        Varbitclansetting.clan_permissions_coordinator_canlockkeep, Varbitclansetting.clan_permissions_overseer_canlockkeep,
        Varbitclansetting.clan_permissions_deputyowner_canlockkeep,
    ),
    LOCK_CITADEL(
        Varc.varc_1574, ClanRank.ADMIN,
        Varbitclansetting.clan_permissions_admin_canlockwalls, Varbitclansetting.clan_permissions_organiser_canlockwalls,
        Varbitclansetting.clan_permissions_coordinator_canlockwalls, Varbitclansetting.clan_permissions_overseer_canlockwalls,
        Varbitclansetting.clan_permissions_deputyowner_canlockwalls,
    ),
    ENTER_KEEP(
        Varc.varc_1573, ClanRank.RECRUIT,
        Varbitclansetting.clan_permissions_recruit_canaccesskeep, Varbitclansetting.clan_permissions_corporal_canaccesskeep,
        Varbitclansetting.clan_permissions_sergeant_canaccesskeep, Varbitclansetting.clan_permissions_lieutenant_canaccesskeep,
        Varbitclansetting.clan_permissions_captain_canaccesskeep, Varbitclansetting.clan_permissions_general_canaccesskeep,
        Varbitclansetting.clan_permissions_admin_canaccesskeep, Varbitclansetting.clan_permissions_organiser_canaccesskeep,
        Varbitclansetting.clan_permissions_coordinator_canaccesskeep, Varbitclansetting.clan_permissions_overseer_canaccesskeep,
        Varbitclansetting.clan_permissions_deputyowner_canaccesskeep,
        holder = LOCK_KEEP,
    ),
    ENTER_CITADEL(
        Varc.varc_1575, ClanRank.RECRUIT,
        Varbitclansetting.clan_permissions_recruit_canaccesswalls, Varbitclansetting.clan_permissions_corporal_canaccesswalls,
        Varbitclansetting.clan_permissions_sergeant_canaccesswalls, Varbitclansetting.clan_permissions_lieutenant_canaccesswalls,
        Varbitclansetting.clan_permissions_captain_canaccesswalls, Varbitclansetting.clan_permissions_general_canaccesswalls,
        Varbitclansetting.clan_permissions_admin_canaccesswalls, Varbitclansetting.clan_permissions_organiser_canaccesswalls,
        Varbitclansetting.clan_permissions_coordinator_canaccesswalls, Varbitclansetting.clan_permissions_overseer_canaccesswalls,
        Varbitclansetting.clan_permissions_deputyowner_canaccesswalls,
        holder = LOCK_CITADEL,
    ),
    START_BATTLE(
        Varc.clan_permissions_startbattle, ClanRank.RECRUIT,
        Varbitclansetting.clan_permissions_recruit_canstartbattle, Varbitclansetting.clan_permissions_corporal_canstartbattle,
        Varbitclansetting.clan_permissions_sergeant_canstartbattle, Varbitclansetting.clan_permissions_lieutenant_canstartbattle,
        Varbitclansetting.clan_permissions_captain_canstartbattle, Varbitclansetting.clan_permissions_general_canstartbattle,
        Varbitclansetting.clan_permissions_admin_canstartbattle, Varbitclansetting.clan_permissions_organiser_canstartbattle,
        Varbitclansetting.clan_permissions_coordinator_canstartbattle, Varbitclansetting.clan_permissions_overseer_canstartbattle,
        Varbitclansetting.clan_permissions_deputyowner_canstartbattle,
    ),
    LEAD_RATED_CLAN_WARS(
        Varc.clan_permissions_leadrcw, ClanRank.RECRUIT,
        Varbitclansetting.clan_permissions_recruit_canleadrcw, Varbitclansetting.clan_permissions_corporal_canleadrcw,
        Varbitclansetting.clan_permissions_sergeant_canleadrcw, Varbitclansetting.clan_permissions_lieutenant_canleadrcw,
        Varbitclansetting.clan_permissions_captain_canleadrcw, Varbitclansetting.clan_permissions_general_canleadrcw,
        Varbitclansetting.clan_permissions_admin_canleadrcw, Varbitclansetting.clan_permissions_organiser_canleadrcw,
        Varbitclansetting.clan_permissions_coordinator_canleadrcw, Varbitclansetting.clan_permissions_overseer_canleadrcw,
        Varbitclansetting.clan_permissions_deputyowner_canleadrcw,
    ),
    START_VOTE(
        Varc.clan_permissions_startvote, ClanRank.RECRUIT,
        Varbitclansetting.clan_permissions_recruit_canstartvote, Varbitclansetting.clan_permissions_corporal_canstartvote,
        Varbitclansetting.clan_permissions_sergeant_canstartvote, Varbitclansetting.clan_permissions_lieutenant_canstartvote,
        Varbitclansetting.clan_permissions_captain_canstartvote, Varbitclansetting.clan_permissions_general_canstartvote,
        Varbitclansetting.clan_permissions_admin_canstartvote, Varbitclansetting.clan_permissions_organiser_canstartvote,
        Varbitclansetting.clan_permissions_coordinator_canstartvote, Varbitclansetting.clan_permissions_overseer_canstartvote,
        Varbitclansetting.clan_permissions_deputyowner_canstartvote,
    ),
    START_MEETING(
        Varc.varc_1580, ClanRank.RECRUIT,
        Varbitclansetting.clan_permissions_recruit_canstartmeeting, Varbitclansetting.clan_permissions_corporal_canstartmeeting,
        Varbitclansetting.clan_permissions_sergeant_canstartmeeting, Varbitclansetting.clan_permissions_lieutenant_canstartmeeting,
        Varbitclansetting.clan_permissions_captain_canstartmeeting, Varbitclansetting.clan_permissions_general_canstartmeeting,
        Varbitclansetting.clan_permissions_admin_canstartmeeting, Varbitclansetting.clan_permissions_organiser_canstartmeeting,
        Varbitclansetting.clan_permissions_coordinator_canstartmeeting, Varbitclansetting.clan_permissions_overseer_canstartmeeting,
        Varbitclansetting.clan_permissions_deputyowner_canstartmeeting,
    ),
    PARTY_TECH(
        Varc.varc_1581, ClanRank.RECRUIT,
        Varbitclansetting.clan_permissions_recruit_ispartytech, Varbitclansetting.clan_permissions_corporal_ispartytech,
        Varbitclansetting.clan_permissions_sergeant_ispartytech, Varbitclansetting.clan_permissions_lieutenant_ispartytech,
        Varbitclansetting.clan_permissions_captain_ispartytech, Varbitclansetting.clan_permissions_general_ispartytech,
        Varbitclansetting.clan_permissions_admin_ispartytech, Varbitclansetting.clan_permissions_organiser_ispartytech,
        Varbitclansetting.clan_permissions_coordinator_ispartytech, Varbitclansetting.clan_permissions_overseer_ispartytech,
        Varbitclansetting.clan_permissions_deputyowner_ispartytech,
    ),
    THEATRE_TECH(
        Varc.clan_permissions_theatretech, ClanRank.RECRUIT,
        Varbitclansetting.clan_permissions_recruit_istheatretech, Varbitclansetting.clan_permissions_corporal_istheatretech,
        Varbitclansetting.clan_permissions_sergeant_istheatretech, Varbitclansetting.clan_permissions_lieutenant_istheatretech,
        Varbitclansetting.clan_permissions_captain_istheatretech, Varbitclansetting.clan_permissions_general_istheatretech,
        Varbitclansetting.clan_permissions_admin_istheatretech, Varbitclansetting.clan_permissions_organiser_istheatretech,
        Varbitclansetting.clan_permissions_coordinator_istheatretech, Varbitclansetting.clan_permissions_overseer_istheatretech,
        Varbitclansetting.clan_permissions_deputyowner_istheatretech,
    ),
    ADD_NOTICE(
        Varc.clan_permissions_addnotice, ClanRank.ADMIN,
        Varbitclansetting.clan_permissions_admin_canaddnotice, Varbitclansetting.clan_permissions_organiser_canaddnotice,
        Varbitclansetting.clan_permissions_coordinator_canaddnotice, Varbitclansetting.clan_permissions_overseer_canaddnotice,
        Varbitclansetting.clan_permissions_deputyowner_canaddnotice,
    ),
    ADD_SIGNPOST(
        Varc.clan_permissions_addsign, ClanRank.ADMIN,
        Varbitclansetting.clan_permissions_admin_canaddsign, Varbitclansetting.clan_permissions_organiser_canaddsign,
        Varbitclansetting.clan_permissions_coordinator_canaddsign, Varbitclansetting.clan_permissions_overseer_canaddsign,
        Varbitclansetting.clan_permissions_deputyowner_canaddsign,
    ),
    EDIT_BATTLEFIELD(
        Varc.clan_permissions_editfield, ClanRank.RECRUIT,
        Varbitclansetting.clan_permissions_recruit_caneditfield, Varbitclansetting.clan_permissions_corporal_caneditfield,
        Varbitclansetting.clan_permissions_sergeant_caneditfield, Varbitclansetting.clan_permissions_lieutenant_caneditfield,
        Varbitclansetting.clan_permissions_captain_caneditfield, Varbitclansetting.clan_permissions_general_caneditfield,
        Varbitclansetting.clan_permissions_admin_caneditfield, Varbitclansetting.clan_permissions_organiser_caneditfield,
        Varbitclansetting.clan_permissions_coordinator_caneditfield, Varbitclansetting.clan_permissions_overseer_caneditfield,
        Varbitclansetting.clan_permissions_deputyowner_caneditfield,
        defaultFrom = ClanRank.ADMIN,
    ),
    UPGRADE_CITADEL(
        Varc.clan_permissions_upgrade, ClanRank.ADMIN,
        Varbitclansetting.clan_permissions_admin_canupgrade, Varbitclansetting.clan_permissions_organiser_canupgrade,
        Varbitclansetting.clan_permissions_coordinator_canupgrade, Varbitclansetting.clan_permissions_overseer_canupgrade,
        Varbitclansetting.clan_permissions_deputyowner_canupgrade,
    ),
    DOWNGRADE_CITADEL(
        Varc.clan_permissions_downgrade, ClanRank.ADMIN,
        Varbitclansetting.clan_permissions_admin_candowngrade, Varbitclansetting.clan_permissions_organiser_candowngrade,
        Varbitclansetting.clan_permissions_coordinator_candowngrade, Varbitclansetting.clan_permissions_overseer_candowngrade,
        Varbitclansetting.clan_permissions_deputyowner_candowngrade,
    ),
    TRANSFER_RESOURCES(
        Varc.varc_1588, ClanRank.ADMIN,
        Varbitclansetting.clan_permissions_admin_cantransfer, Varbitclansetting.clan_permissions_organiser_cantransfer,
        Varbitclansetting.clan_permissions_coordinator_cantransfer, Varbitclansetting.clan_permissions_overseer_cantransfer,
        Varbitclansetting.clan_permissions_deputyowner_cantransfer,
    ),
    SET_GATHERING_GOAL(
        Varc.varc_1589, ClanRank.ADMIN,
        Varbitclansetting.clan_permissions_admin_cangather, Varbitclansetting.clan_permissions_organiser_cangather,
        Varbitclansetting.clan_permissions_coordinator_cangather, Varbitclansetting.clan_permissions_overseer_cangather,
        Varbitclansetting.clan_permissions_deputyowner_cangather,
    ),
    MOVE_BUILD_TICK(
        Varc.varc_1590, ClanRank.OVERSEER,
        Varbitclansetting.clan_permissions_overseer_cansettick, Varbitclansetting.clan_permissions_deputyowner_cansettick,
    ),
    CHANGE_LANGUAGE(
        Varc.varc_1649, ClanRank.ADMIN,
        Varbitclansetting.clan_permissions_admin_canlanguage, Varbitclansetting.clan_permissions_organiser_canlanguage,
        Varbitclansetting.clan_permissions_coordinator_canlanguage, Varbitclansetting.clan_permissions_overseer_canlanguage,
        Varbitclansetting.clan_permissions_deputyowner_canlanguage,
        defaultFrom = ClanRank.OVERSEER,
        minimumRank = ClanRank.OVERSEER,
    ),
    LOCK_SKILL_PLOTS(
        Varc.varc_1792, ClanRank.ADMIN,
        Varbitclansetting.clan_permissions_admin_canlockskillplot, Varbitclansetting.clan_permissions_organiser_canlockskillplot,
        Varbitclansetting.clan_permissions_coordinator_canlockskillplot, Varbitclansetting.clan_permissions_overseer_canlockskillplot,
        Varbitclansetting.clan_permissions_deputyowner_canlockskillplot,
    ),
    CHECK_RESOURCES(
        Varc.varc_1793, ClanRank.RECRUIT,
        Varbitclansetting.clan_permissions_recruit_can_check_resources, Varbitclansetting.clan_permissions_corporal_can_check_resources,
        Varbitclansetting.clan_permissions_sergeant_can_check_resources, Varbitclansetting.clan_permissions_lieutenant_can_check_resources,
        Varbitclansetting.clan_permissions_captain_can_check_resources, Varbitclansetting.clan_permissions_general_can_check_resources,
        Varbitclansetting.clan_permissions_admin_can_check_resources, Varbitclansetting.clan_permissions_organiser_can_check_resources,
        Varbitclansetting.clan_permissions_coordinator_can_check_resources, Varbitclansetting.clan_permissions_overseer_can_check_resources,
        Varbitclansetting.clan_permissions_deputyowner_can_check_resources,
    );

    val clanSettings: Map<ClanRank, Int> = run {
        val first = CLAN_PERMISSION_GRID_RANKS.indexOf(firstRank)
        settings.withIndex().associate { (i, setting) -> CLAN_PERMISSION_GRID_RANKS[first + i] to setting }
    }

    val holder: CitadelPermission = holder ?: this

    fun defaultRanks(): MutableSet<ClanRank> =
        clanSettings.keys.filterTo(LinkedHashSet()) { it.ordinal >= defaultFrom.ordinal }

    fun covers(rank: ClanRank): Boolean = rank in clanSettings && rank.ordinal >= minimumRank.ordinal

    fun ranks(permissions: CitadelPermissions): MutableSet<ClanRank> = when (this) {
        RECRUIT -> permissions.recruit
        LOCK_KEEP -> permissions.lockKeep
        LOCK_CITADEL -> permissions.lockCitadel
        ENTER_KEEP -> permissions.enterKeep
        ENTER_CITADEL -> permissions.enterCitadel
        START_BATTLE -> permissions.startBattle
        LEAD_RATED_CLAN_WARS -> permissions.leadRatedClanWars
        START_VOTE -> permissions.startVote
        START_MEETING -> permissions.startMeeting
        PARTY_TECH -> permissions.partyTech
        THEATRE_TECH -> permissions.theatreTech
        ADD_NOTICE -> permissions.addNotice
        ADD_SIGNPOST -> permissions.addSignpost
        EDIT_BATTLEFIELD -> permissions.editBattlefield
        UPGRADE_CITADEL -> permissions.upgradeCitadel
        DOWNGRADE_CITADEL -> permissions.downgradeCitadel
        TRANSFER_RESOURCES -> permissions.transferResources
        SET_GATHERING_GOAL -> permissions.setGatheringGoal
        MOVE_BUILD_TICK -> permissions.moveBuildTick
        CHANGE_LANGUAGE -> permissions.changeLanguage
        LOCK_SKILL_PLOTS -> permissions.lockSkillPlots
        CHECK_RESOURCES -> permissions.checkResources
    }

    fun granted(clan: Clan, rank: ClanRank): Boolean = when (rank) {
        ClanRank.OWNER, ClanRank.JMOD -> true
        else -> rank in clanSettings && rank in ranks(clan.permissions)
    }
}

val CLAN_PERMISSION_GRID_RANKS: List<ClanRank> = listOf(
    ClanRank.RECRUIT, ClanRank.CORPORAL, ClanRank.SERGEANT, ClanRank.LIEUTENANT, ClanRank.CAPTAIN, ClanRank.GENERAL,
    ClanRank.ADMIN, ClanRank.ORGANIZER, ClanRank.COORDINATOR, ClanRank.OVERSEER, ClanRank.DEPUTY_OWNER,
)
