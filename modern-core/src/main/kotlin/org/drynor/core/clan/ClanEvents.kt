package org.drynor.core.clan

import org.drynor.core.clan.citadel.CitadelGate
import org.drynor.core.gameval.gen.Enum
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanEvent
import org.drynor.core.model.CitadelPermission
import org.drynor.core.model.ClanRank
import org.drynor.core.model.Rights
import java.time.DateTimeException
import java.time.LocalDate

object ClanEvents {
    const val RUNEDAY_EPOCH_DAY = 11_745L
    const val NO_NOTIFICATIONS = 0
    const val YEAR_KEY_BASE = 2000
    const val NO_SUBTYPE = 0
    private const val TIME_DIGIT = 10
    private const val UNSET = 0

    const val BAD_SLOT = "There is no such noticeboard event."
    const val BAD_EVENT = "That noticeboard event cannot be shown on the board."
    const val BAD_DATE = "That date does not exist."

    fun incomplete(slot: Int): String = "Event $slot needs a type, sub type, place, world and date."

    fun unoffered(slot: Int): String = "Event $slot has a choice the noticeboard does not offer."

    val SLOTS: IntRange = 1..Clan.MAX_EVENTS

    fun runeday(epochDay: Long): Int = (epochDay - RUNEDAY_EPOCH_DAY).toInt()

    fun runeday(yearKey: Int, month: Int, day: Int): Int? = try {
        runeday(LocalDate.of(YEAR_KEY_BASE + yearKey, month, day).toEpochDay())
    } catch (_: DateTimeException) {
        null
    }

    fun date(runeday: Int): LocalDate = LocalDate.ofEpochDay(runeday + RUNEDAY_EPOCH_DAY)

    fun time(hour: Int, minute: Int): Int = hour * TIME_DIGIT + minute / TIME_DIGIT

    fun event(clan: Clan, slot: Int): ClanEvent = clan.events.getOrNull(slot - 1) ?: ClanEvent()

    fun notifications(clan: Clan, username: String): Int = clan.members[username]?.eventNotifications ?: NO_NOTIFICATIONS

    fun notified(mask: Int, slot: Int): Boolean = mask and bit(slot) != 0

    fun notificationRefusal(clan: Clan, username: String, slot: Int): String? = when {
        !ClanRules.isMember(clan, username) -> ClanRules.NOT_IN_CLAN
        slot !in SLOTS -> BAD_SLOT
        else -> null
    }

    fun judgeNotification(clan: Clan, username: String, slot: Int): ClanDecision = decide(notificationRefusal(clan, username, slot))

    fun setNotification(clan: Clan, username: String, slot: Int, enabled: Boolean): ClanDecision {
        val decision = judgeNotification(clan, username, slot)
        if (!decision.allowed) return decision
        val member = clan.members[username] ?: return ClanDecision.Denied(ClanRules.NOT_IN_CLAN)
        val mask = member.eventNotifications ?: NO_NOTIFICATIONS
        member.eventNotifications = if (enabled) mask or bit(slot) else mask and bit(slot).inv()
        return decision
    }

    fun staffRefusal(actorRights: Rights, clan: Clan?, slot: Int, event: ClanEvent): String? = when {
        actorRights.ordinal < CitadelGate.STAFF.ordinal -> ClanRules.NO_PERMISSION
        clan == null -> ClanRules.CLAN_NOT_FOUND
        slot !in SLOTS -> BAD_SLOT
        !fits(event) -> BAD_EVENT
        else -> null
    }

    fun judgeStaff(actorRights: Rights, clan: Clan?, slot: Int, event: ClanEvent): ClanDecision =
        decide(staffRefusal(actorRights, clan, slot, event))

    fun staffSet(actorRights: Rights, clan: Clan?, slot: Int, event: ClanEvent, onVexillum: Boolean): ClanDecision {
        val decision = judgeStaff(actorRights, clan, slot, event)
        if (!decision.allowed || clan == null) return decision
        replace(clan, slot, event)
        if (onVexillum && !event.empty()) clan.vexillumEvent = slot
        else if (clan.vexillumEvent == slot) clan.vexillumEvent = Clan.NO_VEXILLUM_EVENT
        return decision
    }

    fun replace(clan: Clan, slot: Int, event: ClanEvent) {
        while (clan.events.size < Clan.MAX_EVENTS) clan.events += ClanEvent()
        clan.events[slot - 1] = event.copy()
        for (member in clan.members.values) {
            val mask = member.eventNotifications ?: continue
            member.eventNotifications = mask and bit(slot).inv()
        }
    }

    fun administrateRefusal(clan: Clan, username: String): String? =
        if (ClanRules.isMember(clan, username) && CitadelPermission.ADD_NOTICE.granted(clan, ClanRules.rankOf(clan, username))) null
        else ClanRules.NO_PERMISSION

    fun eventRefusal(slot: Int, event: ClanEvent, enums: ClanEventEnums): String? {
        if (event == ClanEvent()) return null
        val subtypes = enums.subtypeEnum(event.type)
        if (event.empty() || event.runeday == UNSET || subtypes != null && event.subtype == NO_SUBTYPE) return incomplete(slot)
        val offered = event.type in enums.keys(Enum.clan_noticeboard_event_type) &&
            (if (subtypes == null) event.subtype == NO_SUBTYPE else event.subtype in enums.keys(subtypes)) &&
            event.place in enums.keys(Enum.enum_3696) &&
            event.world in enums.keys(Enum.clan_noticeboard_event_world) &&
            event.time in enums.keys(Enum.clan_noticeboard_event_time) &&
            event.minimumRank.iconId in enums.keys(Enum.clan_core_rank_int_to_rank_plus) &&
            date(event.runeday).year - YEAR_KEY_BASE in enums.keys(Enum.enum_3699) &&
            event.forumQfc >= Clan.NO_FORUM_QFC &&
            fits(event)
        return if (offered) null else unoffered(slot)
    }

    fun noticeboardRefusal(clan: Clan, username: String, events: List<ClanEvent>, vexillumEvent: Int, enums: ClanEventEnums): String? {
        administrateRefusal(clan, username)?.let { return it }
        if (events.size != Clan.MAX_EVENTS) return BAD_SLOT
        if (vexillumEvent != Clan.NO_VEXILLUM_EVENT && vexillumEvent !in SLOTS) return BAD_SLOT
        return events.withIndex().firstNotNullOfOrNull { (index, event) ->
            if (event == event(clan, index + 1)) null else eventRefusal(index + 1, event, enums)
        }
    }

    fun judgeNoticeboard(clan: Clan, username: String, events: List<ClanEvent>, vexillumEvent: Int, enums: ClanEventEnums): ClanDecision =
        decide(noticeboardRefusal(clan, username, events, vexillumEvent, enums))

    fun setNoticeboard(clan: Clan, username: String, events: List<ClanEvent>, vexillumEvent: Int, enums: ClanEventEnums): ClanDecision {
        val decision = judgeNoticeboard(clan, username, events, vexillumEvent, enums)
        if (!decision.allowed) return decision
        for (slot in SLOTS) {
            val event = events[slot - 1]
            if (event != event(clan, slot)) replace(clan, slot, event)
        }
        clan.vexillumEvent = if (vexillumEvent in SLOTS && !events[vexillumEvent - 1].empty()) vexillumEvent else Clan.NO_VEXILLUM_EVENT
        return decision
    }

    private fun fits(event: ClanEvent): Boolean =
        fits(ClanPackets.EVENT_TYPE_SETTINGS, event.type) &&
            fits(ClanPackets.EVENT_SUBTYPE_SETTINGS, event.subtype) &&
            fits(ClanPackets.EVENT_PLACE_SETTINGS, event.place) &&
            fits(ClanPackets.EVENT_WORLD_SETTINGS, event.world) &&
            fits(ClanPackets.EVENT_DATE_SETTINGS, event.runeday) &&
            fits(ClanPackets.EVENT_TIME_SETTINGS, event.time) &&
            event.minimumRank != ClanRank.JMOD &&
            event.forumQfc >= Clan.NO_FORUM_QFC

    private fun fits(settings: IntArray, value: Int): Boolean = value in 0..ClanSettingLayout.of(settings.first()).mask

    private fun bit(slot: Int): Int = 1 shl (slot - 1)

    private fun decide(refusal: String?): ClanDecision = refusal?.let { ClanDecision.Denied(it) } ?: ClanDecision.Allowed
}
