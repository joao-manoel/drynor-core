package org.drynor.core.model

import org.drynor.core.clan.ClanVote
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.*

/**
 * Serializer for clan setting values which can be Int, Long, or String.
 */
object ClanSettingValueSerializer : KSerializer<Any> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("ClanSettingValue") {
        element<JsonElement>("value")
    }

    override fun serialize(encoder: Encoder, value: Any) {
        val jsonEncoder = encoder as JsonEncoder
        val element = when (value) {
            is Int -> JsonPrimitive(value)
            is Long -> JsonPrimitive(value)
            is String -> JsonPrimitive(value)
            else -> throw IllegalArgumentException("Unsupported clan setting type: ${value::class}")
        }
        jsonEncoder.encodeJsonElement(element)
    }

    override fun deserialize(decoder: Decoder): Any {
        val jsonDecoder = decoder as JsonDecoder
        val element = jsonDecoder.decodeJsonElement()
        return when {
            element is JsonPrimitive && element.isString -> element.content
            element is JsonPrimitive && element.longOrNull != null -> {
                val long = element.long
                if (long in Int.MIN_VALUE..Int.MAX_VALUE) long.toInt() else long
            }
            else -> throw IllegalArgumentException("Unsupported clan setting value: $element")
        }
    }
}

@Serializable
data class ClanMemberData(
    var rank: ClanRank = ClanRank.NONE,
    var joinDate: Long = System.currentTimeMillis(),
    var job: Int? = 0,
    var banFromKeep: Boolean? = false,
    var banFromCitadel: Boolean? = false,
    var banFromIsland: Boolean? = false,
    var firstWeek: Boolean? = false,
    var citadel: CitadelMemberCycle? = null,
    var eventNotifications: Int? = null,
) {
    fun detached(): ClanMemberData = copy(citadel = citadel?.copy())
}

/**
 * Every persisted property is a `var`: the Mongo POJO codec constructs through the no-arg
 * constructor and then assigns via setters, so a `val` here would decode as its default and the
 * stored value would be silently discarded.
 */
@Serializable
class Clan(
    var name: String = "",
    var leaderUsername: String = "",
    var members: MutableMap<String, ClanMemberData> = mutableMapOf(),
    var bannedUsers: MutableSet<String> = mutableSetOf(),
    var settings: MutableMap<String, @Serializable(with = ClanSettingValueSerializer::class) Any> = mutableMapOf(),
    var vars: MutableMap<String, @Serializable(with = ClanSettingValueSerializer::class) Any> = mutableMapOf(),
    var ccChatRank: ClanRank = ClanRank.NONE,
    var ccKickRank: ClanRank = ClanRank.ADMIN,
    var motto: String = "",
    var citadel: ClanCitadel = ClanCitadel(),
    var motif: ClanMotif = ClanMotif(),
    var permissions: CitadelPermissions = CitadelPermissions(),
    var keywords: MutableList<ClanKeyword> = mutableListOf(),
    var events: MutableList<ClanEvent> = MutableList(MAX_EVENTS) { ClanEvent() },
    var vexillumEvent: Int = NO_VEXILLUM_EVENT,
    var lastVote: ClanVoteResult? = null,
    var ratedClanWars: ClanRatedWars = ClanRatedWars(),
    var activeVote: ClanVote? = null,
) {
    companion object {
        const val MAX_EVENTS = 8
        const val NO_VEXILLUM_EVENT = -1
        const val NO_FORUM_QFC = 0L
        const val MAX_MEMBERS = 100
        const val MIN_FILLER_SLOTS = 5
    }

    fun getVar(id: Int): Any = vars.getOrDefault(id.toString(), 0)
    fun setVar(id: Int, value: Any) { vars[id.toString()] = value }
    fun setVar(clanVar: ClanVar, value: Any) { vars[clanVar.id.toString()] = value }

    fun getSetting(setting: ClanSetting): Any = settings.getOrDefault(setting.name, setting.defaultValue)
    fun setSetting(setting: ClanSetting, value: Any) {
        settings[setting.name] = value
        synchronizeCitadelViews()
    }

    /** Legacy settings remain authoritative until all clan UI consumers use typed fields. */
    fun synchronizeCitadelViews() {
        motto = getSetting(ClanSetting.MOTTO) as? String ?: ""
        val colours = getMotifColors()
        motif = ClanMotif(getMotifTopIcon(), getMotifBottomIcon(), colours[0], colours[1], colours[2], colours[3])
        val settingsById = ClanSetting.entries.filter { it.id >= 0 }.associateBy { it.id }
        for (permission in CitadelPermission.entries) {
            val ranks = permission.ranks(permissions)
            for ((rank, id) in permission.clanSettings) {
                val setting = settingsById[id] ?: continue
                if (((getSetting(setting) as? Number)?.toInt() ?: 0) != 0) ranks.add(rank) else ranks.remove(rank)
            }
        }
    }

    fun hasPermissions(username: String, minRank: ClanRank): Boolean {
        val data = members[username] ?: return false
        return data.rank.ordinal >= minRank.ordinal
    }

    fun getRank(username: String): ClanRank = members[username]?.rank ?: ClanRank.NONE

    fun getMotifTopIcon(): Int = (getSetting(ClanSetting.MOTIF_TOP_ICON) as? Number)?.toInt() ?: 0
    fun getMotifBottomIcon(): Int = (getSetting(ClanSetting.MOTIF_BOTTOM_ICON) as? Number)?.toInt() ?: 0
    fun getMotifColors(): IntArray = intArrayOf(
        (getSetting(ClanSetting.MOTIF_TOP_COLOR) as? Number)?.toInt() ?: 0,
        (getSetting(ClanSetting.MOTIF_BOTTOM_COLOR) as? Number)?.toInt() ?: 0,
        (getSetting(ClanSetting.MOTIF_PRIMARY_COLOR) as? Number)?.toInt() ?: 0,
        (getSetting(ClanSetting.MOTIF_SECONDARY_COLOR) as? Number)?.toInt() ?: 0,
    )

    var timeOffsetMinutes: Int
        get() = (getSetting(ClanSetting.GAME_TIME) as? Number)?.toInt() ?: 0
        set(value) = setSetting(ClanSetting.GAME_TIME, value)

    var useClanTime: Boolean
        get() = ((getSetting(ClanSetting.USES_CLANTIMEZONE) as? Number)?.toInt() ?: 0) != 0
        set(value) = setSetting(ClanSetting.USES_CLANTIMEZONE, if (value) 1 else 0)

    var homeWorld: Int
        get() = (getSetting(ClanSetting.HOME_WORLD) as? Number)?.toInt() ?: 1
        set(value) = setSetting(ClanSetting.HOME_WORLD, value)

    var recruiting: Boolean
        get() = ((getSetting(ClanSetting.IS_RECRUITING) as? Number)?.toInt() ?: 1) != 0
        set(value) = setSetting(ClanSetting.IS_RECRUITING, if (value) 1 else 0)

    var nationalFlag: Int
        get() = (getSetting(ClanSetting.NATIONAL_FLAG) as? Number)?.toInt() ?: 0
        set(value) = setSetting(ClanSetting.NATIONAL_FLAG, value)

    var guestCitadelAccess: Int
        get() = (getSetting(ClanSetting.GUEST_CITADEL_ACCESS) as? Number)?.toInt() ?: 1
        set(value) = setSetting(ClanSetting.GUEST_CITADEL_ACCESS, value)

    var guestsCanEnter: Boolean
        get() = ((getSetting(ClanSetting.GUESTS_CAN_ENTER_CC) as? Number)?.toInt() ?: 1) != 0
        set(value) = setSetting(ClanSetting.GUESTS_CAN_ENTER_CC, if (value) 1 else 0)

    var forumQfc: Long
        get() = (getSetting(ClanSetting.FORUM_QFC) as? Number)?.toLong() ?: 0L
        set(value) = setSetting(ClanSetting.FORUM_QFC, value)

    var memberTalkRank: ClanRank
        get() = ccChatRank
        set(value) { ccChatRank = value }

    fun guestsCanTalk(): Boolean = (getSetting(ClanSetting.GUESTS_CAN_TALK_CC) as? Number)?.toInt() == 1
    fun allowGuestTalk(allowed: Boolean) = setSetting(ClanSetting.GUESTS_CAN_TALK_CC, if (allowed) 1 else 0)
    fun changeTalkRank(rank: ClanRank) { ccChatRank = rank }

    fun detached(): Clan = Clan(name, leaderUsername,
        members.mapValues { it.value.detached() }.toMutableMap(), bannedUsers.toMutableSet(),
        settings.toMutableMap(), vars.toMutableMap(), ccChatRank, ccKickRank, motto,
        citadel.copy(), motif.copy(), permissions.copy(), keywords.mapTo(ArrayList()) { it.copy() },
        events.mapTo(ArrayList()) { it.copy() }, vexillumEvent, lastVote?.copy(), ratedClanWars.copy(), activeVote?.copy())
}
