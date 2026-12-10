package org.drynor.core.clan

import org.drynor.core.clan.citadel.CitadelAvatarBuff
import org.drynor.core.clan.citadel.CitadelAvatarElement
import org.drynor.core.clan.citadel.CitadelAvatarHabitat
import org.drynor.core.clan.citadel.CitadelAvatarPart
import org.drynor.core.clan.citadel.CitadelBuildingType
import org.drynor.core.clan.citadel.CitadelHelperField
import org.drynor.core.clan.citadel.CitadelPlotLock
import org.drynor.core.clan.citadel.CitadelPreset
import org.drynor.core.clan.citadel.CitadelResource
import org.drynor.core.clan.rcw.RatedClanWarResult
import org.drynor.core.model.ClanEvent
import org.drynor.core.model.ClanKeyword
import org.drynor.core.model.ClanMotif
import org.drynor.core.model.ClanPermission
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.drynor.core.model.ClanRank
import org.drynor.core.model.ClanSettingValueSerializer
import org.drynor.core.social.ChatMessage
import org.drynor.core.social.QuickChatMessage

/**
 * One user intent against the clan system, exactly as `docs/clans.md` lists them. A world turns
 * a button into one of these and sends it in a `ClanCommand`; the lobby-screen handlers build the
 * same values directly. Every rule that decides whether the intent is allowed lives in
 * [ClanRules], so both servers judge it identically.
 *
 * Usernames are protocol-formatted (`formatPlayerNameForProtocol`); the actor's own username
 * travels on the enclosing `ClanCommand`, never inside the action.
 */
@Serializable
sealed interface ClanAction {

    /** The `_type` this action is written as on the wire; `ClanCommandResult.action` echoes it. */
    val serialName: String
        get() = this::class.simpleName ?: error("Unnamed clan action")

    /** Is [name] free to be used for a new clan? The actor must not already be in one. */
    @Serializable
    @SerialName("CheckName")
    data class CheckName(val name: String) : ClanAction

    /** Create the clan [name] with the actor as its owner. */
    @Serializable
    @SerialName("Create")
    data class Create(val name: String) : ClanAction

    /** Leave the clan; an owner hands over to [ClanRules.successor], the last member deletes it. */
    @Serializable
    @SerialName("Leave")
    data object Leave : ClanAction

    /** Join [clanName] on an invitation [inviter] (a member holding INVITE) extended. */
    @Serializable
    @SerialName("AcceptInvite")
    data class AcceptInvite(val clanName: String, val inviter: String) : ClanAction

    /** Kick [target] out of the clan. */
    @Serializable
    @SerialName("RemoveMember")
    data class RemoveMember(val target: String) : ClanAction

    /** Edit [target]'s membership; every null field is left as it is. */
    @Serializable
    @SerialName("UpdateMember")
    data class UpdateMember(
        val target: String,
        val rank: ClanRank? = null,
        val job: Int? = null,
        val banFromKeep: Boolean? = null,
        val banFromCitadel: Boolean? = null,
        val banFromIsland: Boolean? = null,
    ) : ClanAction

    /** Ban [target] from the clan and its channel; this also removes their membership. */
    @Serializable
    @SerialName("Ban")
    data class Ban(val target: String) : ClanAction

    @Serializable
    @SerialName("Unban")
    data class Unban(val target: String) : ClanAction

    /**
     * Change clan settings, keyed by [org.drynor.core.model.ClanSetting] name with an Int, Long or
     * String value of the setting's own type. Rejected as a whole if any entry is unknown or of
     * the wrong type ([ClanRules.settingsDelta]).
     */
    @Serializable
    @SerialName("UpdateSettings")
    data class UpdateSettings(
        val settings: Map<String, @Serializable(with = ClanSettingValueSerializer::class) Any>,
    ) : ClanAction

    /** Set the channel's talk and/or kick rank; a null leaves that rank alone. */
    @Serializable
    @SerialName("SetChannelRanks")
    data class SetChannelRanks(val talkRank: ClanRank? = null, val kickRank: ClanRank? = null) : ClanAction

    /** Set clan var [id] (a `Cache.clanVars` id) to an Int, Long or String [value]. */
    @Serializable
    @SerialName("SetVar")
    data class SetVar(val id: Int, val value: @Serializable(with = ClanSettingValueSerializer::class) Any) : ClanAction

    @Serializable
    @SerialName("JoinChannel")
    data object JoinChannel : ClanAction

    @Serializable
    @SerialName("LeaveChannel")
    data object LeaveChannel : ClanAction

    /** Listen in on [clanName]'s channel as a guest. */
    @Serializable
    @SerialName("JoinGuestChannel")
    data class JoinGuestChannel(val clanName: String) : ClanAction

    @Serializable
    @SerialName("LeaveGuestChannel")
    data object LeaveGuestChannel : ClanAction

    /**
     * Throw [target] out of the channel. [guest] is which list the actor clicked on; the lobby
     * decides from the clan's membership whether the target really is a guest.
     */
    @Serializable
    @SerialName("KickFromChannel")
    data class KickFromChannel(val target: String, val guest: Boolean) : ClanAction

    /** Say [message] in the channel; [guest] means the actor speaks in a guest channel. */
    @Serializable
    @SerialName("Chat")
    data class Chat(val guest: Boolean, val message: ChatMessage) : ClanAction

    @Serializable
    @SerialName("QuickChat")
    data class QuickChat(val guest: Boolean, val message: QuickChatMessage) : ClanAction

    interface CitadelStaffOnly

    @Serializable
    @SerialName("SetPermission")
    data class SetPermission(val permission: ClanPermission, val rank: ClanRank, val granted: Boolean) : ClanAction

    @Serializable
    @SerialName("SetCitadelPermission")
    data class SetCitadelPermission(val permission: org.drynor.core.model.CitadelPermission, val rank: ClanRank, val granted: Boolean) : ClanAction

    @Serializable
    @SerialName("SetSignpostViewing")
    data class SetSignpostViewing(val value: Int) : ClanAction

    @Serializable
    @SerialName("SetRelationship")
    data class SetRelationship(val slot: Int, val clanName: String, val relation: Int) : ClanAction

    @Serializable
    @SerialName("RemoveRelationship")
    data class RemoveRelationship(val slot: Int) : ClanAction

    @Serializable
    @SerialName("SetTrophyVexillum")
    data class SetTrophyVexillum(val enabled: Boolean) : ClanAction

    @Serializable
    @SerialName("StaffSeedCitadel")
    data class StaffSeedCitadel(val clanName: String, val preset: CitadelPreset) : ClanAction, CitadelStaffOnly

    @Serializable
    @SerialName("StaffScheduleCitadelTick")
    data class StaffScheduleCitadelTick(val clanName: String) : ClanAction, CitadelStaffOnly

    @Serializable
    @SerialName("StaffAdjustResources")
    data class StaffAdjustResources(val clanName: String, val resource: CitadelResource, val hundredths: Long) : ClanAction, CitadelStaffOnly

    @Serializable
    @SerialName("StaffEditCitadel")
    data class StaffEditCitadel(val clanName: String, val field: CitadelHelperField, val index: Int, val value: Long) : ClanAction, CitadelStaffOnly

    @Serializable
    @SerialName("StaffRevertCitadel")
    data class StaffRevertCitadel(val clanName: String) : ClanAction, CitadelStaffOnly

    @Serializable
    @SerialName("StaffSetCustomisation")
    data class StaffSetCustomisation(val clanName: String, val destination: Int, val type: Int, val tier: Int, val options: List<Int>) : ClanAction, CitadelStaffOnly

    @Serializable
    @SerialName("ContributeResources")
    data class ContributeResources(
        val resource: CitadelResource,
        val plotSlot: Int,
        val hundredths: Long,
        val collections: Int,
        val cycleId: Long,
        val batchSeq: Long,
    ) : ClanAction

    @Serializable
    @SerialName("ConsumeAndProduce")
    data class ConsumeAndProduce(
        val inputs: List<CitadelResource>,
        val output: CitadelResource,
        val units: Int,
        val plotSlot: Int,
        val cycleId: Long,
        val batchSeq: Long,
    ) : ClanAction

    @Serializable
    @SerialName("SetResourceGoal")
    data class SetResourceGoal(val resource: CitadelResource, val amount: Int) : ClanAction

    @Serializable
    @SerialName("SetPrimaryTarget")
    data class SetPrimaryTarget(val resource: CitadelResource) : ClanAction

    @Serializable
    @SerialName("SetPlotLock")
    data class SetPlotLock(val resource: CitadelResource, val lock: CitadelPlotLock) : ClanAction

    @Serializable
    @SerialName("QueueBuildingUpgrade")
    data class QueueBuildingUpgrade(val slot: Int, val type: CitadelBuildingType? = null, val expectedPlanRevision: Long) : ClanAction

    @Serializable
    @SerialName("CancelBuildingUpgrade")
    data class CancelBuildingUpgrade(val jobId: Int, val forfeitPartPay: Boolean = false, val expectedPlanRevision: Long) : ClanAction

    @Serializable
    @SerialName("SetBuildingDowngrade")
    data class SetBuildingDowngrade(val slot: Int, val down: Int, val expectedPlanRevision: Long) : ClanAction

    @Serializable
    @SerialName("ReorderBuildJob")
    data class ReorderBuildJob(val jobId: Int, val toIndex: Int, val expectedPlanRevision: Long) : ClanAction

    @Serializable
    @SerialName("MoveBuilding")
    data class MoveBuilding(val slot: Int, val destination: Int, val expectedPlanRevision: Long) : ClanAction

    @Serializable
    @SerialName("CancelBuildingMove")
    data class CancelBuildingMove(val slot: Int, val expectedPlanRevision: Long) : ClanAction

    @Serializable
    @SerialName("SetNextLayout")
    data class SetNextLayout(val layout: Int, val daytime: Boolean, val expectedPlanRevision: Long) : ClanAction

    @Serializable
    @SerialName("QueueCustomisation")
    data class QueueCustomisation(
        val slot: Int,
        val destination: Int,
        val type: Int,
        val tier: Int,
        val hotspot: Int,
        val options: List<Int>,
        val expectedPlanRevision: Long,
    ) : ClanAction

    @Serializable
    @SerialName("CancelCustomisation")
    data class CancelCustomisation(val slot: Int, val expectedPlanRevision: Long) : ClanAction

    @Serializable
    @SerialName("QueueHotspotReset")
    data class QueueHotspotReset(val slot: Int, val destination: Int, val expectedPlanRevision: Long) : ClanAction

    @Serializable
    @SerialName("MoveBuildTick")
    data class MoveBuildTick(val minutesLater: Int) : ClanAction

    @Serializable
    @SerialName("SetCitadelLanguage")
    data class SetCitadelLanguage(val language: Int) : ClanAction

    @Serializable
    @SerialName("ClaimClanRing")
    data class ClaimClanRing(val cycleId: Long = -1L, val clanName: String = "") : ClanAction

    @Serializable
    @SerialName("ClaimFealtyReward")
    data class ClaimFealtyReward(val skill: Int, val cycleId: Long = -1L, val clanName: String = "") : ClanAction

    @Serializable
    @SerialName("ConfirmClanRing")
    data class ConfirmClanRing(val cycleId: Long = -1L, val clanName: String = "") : ClanAction

    @Serializable
    @SerialName("ConfirmFealtyReward")
    data class ConfirmFealtyReward(val cycleId: Long = -1L, val clanName: String = "") : ClanAction

    @Serializable
    @SerialName("StaffSetCitadelCollections")
    data class StaffSetCitadelCollections(val clanName: String, val username: String, val collections: Int) : ClanAction, CitadelStaffOnly

    @Serializable
    @SerialName("SetEventNotification")
    data class SetEventNotification(val slot: Int, val enabled: Boolean) : ClanAction

    @Serializable
    @SerialName("StaffSetClanEvent")
    data class StaffSetClanEvent(val clanName: String, val slot: Int, val event: ClanEvent, val onVexillum: Boolean) : ClanAction, CitadelStaffOnly

    @Serializable
    @SerialName("SetNoticeboardEvents")
    data class SetNoticeboardEvents(val events: List<ClanEvent>, val vexillumEvent: Int) : ClanAction

    @Serializable
    @SerialName("StartVote")
    data class StartVote(val durationMinutes: Int, val minimumRank: ClanRank) : ClanAction

    @Serializable
    @SerialName("CastVote")
    data class CastVote(val yes: Boolean) : ClanAction

    @Serializable
    @SerialName("SaveBattlefieldLayout")
    data class SaveBattlefieldLayout(val slot: Int, val elements: List<Int>, val types: List<Int>, val expectedSlotRevision: Long) : ClanAction

    @Serializable
    @SerialName("LogInRatedClanWars")
    data class LogInRatedClanWars(val opponent: String) : ClanAction

    @Serializable
    @SerialName("LogOutRatedClanWars")
    data object LogOutRatedClanWars : ClanAction

    @Serializable
    @SerialName("RecordRatedClanWar")
    data class RecordRatedClanWar(val result: RatedClanWarResult) : ClanAction, CitadelStaffOnly

    @Serializable
    @SerialName("BuildAvatarHabitat")
    data class BuildAvatarHabitat(val habitat: CitadelAvatarHabitat, val expectedPlanRevision: Long) : ClanAction

    @Serializable
    @SerialName("RemoveAvatarHabitat")
    data object RemoveAvatarHabitat : ClanAction

    @Serializable
    @SerialName("SetAvatarBuffs")
    data class SetAvatarBuffs(val buffs: List<CitadelAvatarBuff?>) : ClanAction

    @Serializable
    @SerialName("SetAvatarAppearance")
    data class SetAvatarAppearance(val appearance: Map<CitadelAvatarPart, CitadelAvatarElement>) : ClanAction

    @Serializable
    @SerialName("SetAvatarGatherResource")
    data class SetAvatarGatherResource(val resource: CitadelResource?) : ClanAction

    @Serializable
    @SerialName("AvatarGather")
    data class AvatarGather(val resource: CitadelResource, val hundredths: Long, val cycleId: Long, val batchSeq: Long) : ClanAction

    @Serializable
    @SerialName("EnterCitadel")
    data class EnterCitadel(val clanName: String) : ClanAction

    @Serializable
    @SerialName("FoundCitadel")
    data class FoundCitadel(val participants: List<String>) : ClanAction

    @Serializable
    @SerialName("LeaveCitadel")
    data class LeaveCitadel(val clanName: String) : ClanAction
}
