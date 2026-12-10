package org.drynor.core.clan

import org.drynor.core.formatPlayerNameForDisplay
import org.drynor.core.gameval.gen.Varbitclansetting
import org.drynor.core.gameval.gen.Varclansetting
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanMemberData
import org.drynor.core.model.ClanSetting
import org.drynor.core.model.NO_CLIENT_ID
import org.drynor.core.net.prot.ServerProt
import org.drynor.core.net.prot.dto.ClanChannelChatter
import org.drynor.core.net.prot.dto.ClanSettingsMember
import org.drynor.core.net.prot.dto.ClanVarSetting
import org.drynor.core.net.prot.packet.ClanChannelFull
import org.drynor.core.net.prot.packet.ClanSettingsFull
import org.drynor.core.net.prot.packet.MessageClanChannel
import org.drynor.core.net.prot.packet.MessageQuickChatClanChannel
import org.drynor.core.net.prot.packet.VarclanEnable
import org.drynor.core.net.prot.packet.VarclanSetByte
import org.drynor.core.net.prot.packet.VarclanSetInt
import org.drynor.core.net.prot.packet.VarclanSetLong
import org.drynor.core.net.prot.packet.VarclanSetString
import org.drynor.core.social.QuickChatMessage
import world.gregs.voidps.cache.Cache

/** The stack type of a clan var, which picks the `VarclanSet*` packet that carries it. */
enum class ClanVarKind { INT, LONG, STRING }

/**
 * The client packets both servers build from the shared clan state, so a member in a world and a
 * member on the lobby screen see exactly the same thing. Every builder is pure; the codec in
 * `Rev727ServerCodecsUpdate` writes the version byte and the setting type tags.
 */
object ClanPackets {
    val BATTLEFIELD_WORKING_COPY: IntRange = org.drynor.core.gameval.gen.Varclan.clan_field_temp_element_0..org.drynor.core.gameval.gen.Varclan.clan_field_temp_types_49

    /**
     * `ClanSettingsFull` for [clan]. [main] is true for a member's own clan, false for a guest or
     * an interface that only looks at the clan. [displayName] turns a username into what the
     * client shows; the lobby resolves it from the accounts, a world from its players. Members are
     * in join order (then username) so every send lists only real members in the same order.
     */
    fun settingsFull(
        clan: Clan,
        main: Boolean,
        updateCount: Int = 0,
        displayName: (String) -> String = { it.formatPlayerNameForDisplay() },
    ): ClanSettingsFull {
        val members = clan.members.entries
            .sortedWith(compareBy<Map.Entry<String, ClanMemberData>> { it.value.joinDate }.thenBy { it.key })
            .map { (username, data) -> ClanSettingsMember(displayName = displayName(username), rank = data.rank.iconId) }
            .toTypedArray()
        val banned = clan.bannedUsers.sorted().map(displayName).toTypedArray()
        val settings = clan.settings.mapNotNull { (key, value) -> clientSetting(key, value) }.toTypedArray()
        return ClanSettingsFull(
            main = main,
            clanName = clan.name,
            updateCount = updateCount,
            allowGuests = (clan.getSetting(ClanSetting.GUESTS_CAN_ENTER_CC) as? Number)?.toInt() == 1,
            talkRank = clan.ccChatRank.iconId,
            kickRank = clan.ccKickRank.iconId,
            members = members,
            bannedUsers = banned,
            settings = settings,
        )
    }

    /** The one-byte `ClanSettingsFull` that tells the client it is no longer in a clan. */
    fun settingsLeft(main: Boolean): ClanSettingsFull = ClanSettingsFull(main = main)

    /** `ClanChannelFull` for [state]; [main] as in [settingsFull]. */
    fun channelFull(state: ClanChannelState, main: Boolean): ClanChannelFull = ClanChannelFull(
        main = main,
        clanName = state.clanName,
        updateNum = state.updateNum,
        kickRank = state.kickRank.iconId,
        talkRank = state.talkRank.iconId,
        chatters = state.chatters
            .map { ClanChannelChatter(displayName = it.displayName, rank = it.rank.iconId, worldId = it.worldId) }
            .toTypedArray(),
    )

    /** The one-byte `ClanChannelFull` that tells the client it left the channel. */
    fun channelLeft(main: Boolean): ClanChannelFull = ClanChannelFull(main = main)

    /**
     * `VarclanEnable` followed by one `VarclanSet*` per var of [clan], the packet chosen by the
     * var's cache type ([varKind], the cache by default). A var the cache does not define, or
     * whose stored value does not fit its type, is skipped rather than sent wrong.
     */
    fun clanVarPackets(clan: Clan, varKind: (Int) -> ClanVarKind? = ::cacheVarKind): List<ServerProt> {
        val packets = ArrayList<ServerProt>(clan.vars.size + 1)
        packets += VarclanEnable()
        for ((key, value) in clan.vars) {
            val id = key.toIntOrNull() ?: continue
            packets += clanVarPacket(id, value, varKind(id) ?: continue) ?: continue
        }
        return packets
    }

    /** The single `VarclanSet*` for one var, or null if [value] does not fit [kind]. */
    fun clanVarPacket(id: Int, value: Any, kind: ClanVarKind): ServerProt? = when (kind) {
        ClanVarKind.STRING -> VarclanSetString(id, value.toString())
        ClanVarKind.LONG -> (value as? Number)?.let { VarclanSetLong(id, it.toLong()) }
        ClanVarKind.INT -> (value as? Number)?.toInt()?.let {
            if (it < Byte.MIN_VALUE || it > Byte.MAX_VALUE) VarclanSetInt(id, it) else VarclanSetByte(id, it)
        }
    }

    /** A line of clan chat as one recipient sees it; [guest] is true when they only listen in. */
    fun chatMessage(guest: Boolean, crown: Int, displayName: String, text: String): MessageClanChannel =
        MessageClanChannel(guest = guest, crown = crown, displayName = displayName, message = text)

    fun quickChatMessage(guest: Boolean, crown: Int, displayName: String, message: QuickChatMessage): MessageQuickChatClanChannel =
        MessageQuickChatClanChannel(guest = guest, crown = crown, displayName = displayName, message = message)

    /** The kind of clan var [id] according to the loaded cache, null for an id it does not define. */
    fun cacheVarKind(id: Int): ClanVarKind? {
        val type = Cache.clanVars.getOrNull(id)?.type ?: return null
        return when {
            type.stringStackSize > 0 -> ClanVarKind.STRING
            type.longStackSize > 0 -> ClanVarKind.LONG
            else -> ClanVarKind.INT
        }
    }

    /**
     * One stored setting as the client's var-setting: settings are keyed by enum name, the client
     * wants its own ids, and anything with no client id or an unexpected value is not sent.
     */
    private fun clientSetting(name: String, value: Any): ClanVarSetting? {
        val id = ClanSetting.forName(name)?.id ?: return null
        if (id == NO_CLIENT_ID) return null
        return when (value) {
            is Int -> ClanVarSetting(key = id, intValue = value)
            is Long -> ClanVarSetting(key = id, longValue = value)
            is String -> ClanVarSetting(key = id, stringValue = value)
            is Number -> ClanVarSetting(key = id, intValue = value.toInt())
            else -> null
        }
    }
    val EVENT_TYPE_SETTINGS = intArrayOf(
        Varbitclansetting.clan_event_type_1_varclan, Varbitclansetting.clan_event_type_2_varclan,
        Varbitclansetting.clan_event_type_3_varclan, Varbitclansetting.clan_event_type_4_varclan,
        Varbitclansetting.clan_event_type_5_varclan, Varbitclansetting.clan_event_type_6_varclan,
        Varbitclansetting.clan_event_type_7_varclan, Varbitclansetting.clan_event_type_8_varclan,
    )

    val EVENT_SUBTYPE_SETTINGS = intArrayOf(
        Varbitclansetting.clan_event_specific_1_varclan, Varbitclansetting.clan_event_specific_2_varclan,
        Varbitclansetting.clan_event_specific_3_varclan, Varbitclansetting.clan_event_specific_4_varclan,
        Varbitclansetting.clan_event_specific_5_varclan, Varbitclansetting.clan_event_specific_6_varclan,
        Varbitclansetting.clan_event_specific_7_varclan, Varbitclansetting.clan_event_specific_8_varclan,
    )

    val EVENT_PLACE_SETTINGS = intArrayOf(
        Varbitclansetting.clan_event_place_1_varclan, Varbitclansetting.clan_event_place_2_varclan,
        Varbitclansetting.clan_event_place_3_varclan, Varbitclansetting.clan_event_place_4_varclan,
        Varbitclansetting.clan_event_place_5_varclan, Varbitclansetting.clan_event_place_6_varclan,
        Varbitclansetting.clan_event_place_7_varclan, Varbitclansetting.clan_event_place_8_varclan,
    )

    val EVENT_WORLD_SETTINGS = intArrayOf(
        Varbitclansetting.clan_event_world_1_varclan, Varbitclansetting.clan_event_world_2_varclan,
        Varbitclansetting.clan_event_world_3_varclan, Varbitclansetting.clan_event_world_4_varclan,
        Varbitclansetting.clan_event_world_5_varclan, Varbitclansetting.clan_event_world_6_varclan,
        Varbitclansetting.clan_event_world_7_varclan, Varbitclansetting.clan_event_world_8_varclan,
    )

    val EVENT_DATE_SETTINGS = intArrayOf(
        Varbitclansetting.clan_event_date_1_varclan, Varbitclansetting.clan_event_date_2_varclan,
        Varbitclansetting.clan_event_date_3_varclan, Varbitclansetting.clan_event_date_4_varclan,
        Varbitclansetting.clan_event_date_5_varclan, Varbitclansetting.clan_event_date_6_varclan,
        Varbitclansetting.clan_event_date_7_varclan, Varbitclansetting.clan_event_date_8_varclan,
    )

    val EVENT_TIME_SETTINGS = intArrayOf(
        Varbitclansetting.clan_event_time_1_varclan, Varbitclansetting.clan_event_time_2_varclan,
        Varbitclansetting.clan_event_time_3_varclan, Varbitclansetting.clan_event_time_4_varclan,
        Varbitclansetting.clan_event_time_5_varclan, Varbitclansetting.clan_event_time_6_varclan,
        Varbitclansetting.clan_event_time_7_varclan, Varbitclansetting.clan_event_time_8_varclan,
    )

    val EVENT_MANDATORY_SETTINGS = intArrayOf(
        Varbitclansetting.clan_event_mandatory_1_varclan, Varbitclansetting.clan_event_mandatory_2_varclan,
        Varbitclansetting.clan_event_mandatory_3_varclan, Varbitclansetting.clan_event_mandatory_4_varclan,
        Varbitclansetting.clan_event_mandatory_5_varclan, Varbitclansetting.clan_event_mandatory_6_varclan,
        Varbitclansetting.clan_event_mandatory_7_varclan, Varbitclansetting.clan_event_mandatory_8_varclan,
    )

    val EVENT_RANK_SETTINGS = intArrayOf(
        Varclansetting.varclansetting_65, Varclansetting.varclansetting_66,
        Varclansetting.varclansetting_67, Varclansetting.varclansetting_68,
        Varclansetting.varclansetting_69, Varclansetting.varclansetting_70,
        Varclansetting.varclansetting_71, Varclansetting.varclansetting_72,
    )

    val EVENT_FORUM_SETTINGS = intArrayOf(
        Varclansetting.varclansetting_122, Varclansetting.varclansetting_123,
        Varclansetting.varclansetting_124, Varclansetting.varclansetting_125,
        Varclansetting.varclansetting_126, Varclansetting.varclansetting_127,
        Varclansetting.varclansetting_128, Varclansetting.varclansetting_129,
    )
}
