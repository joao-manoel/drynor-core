package org.drynor.core.clan

import org.drynor.core.model.Clan
import org.drynor.core.model.ClanEvent

data class ClanEventReminder(val slot: Int, val offsetMinutes: Long, val text: String)

object ClanEventReminders {
    private const val MINUTES_PER_HOUR = 60L
    private const val MINUTES_PER_DAY = 24L * MINUTES_PER_HOUR
    private const val TIME_DIGIT = 10
    private const val UNNAMED_EVENT = "Your clan event"

    val OFFSETS_MINUTES: List<Long> = listOf(MINUTES_PER_DAY, 12L * MINUTES_PER_HOUR, 60L, 30L, 15L, 5L, 0L, -30L)

    fun startMinute(event: ClanEvent): Long? {
        if (event.empty() || event.runeday == 0) return null
        val day = event.runeday + ClanEvents.RUNEDAY_EPOCH_DAY
        return day * MINUTES_PER_DAY + event.time / TIME_DIGIT * MINUTES_PER_HOUR + event.time % TIME_DIGIT * TIME_DIGIT
    }

    fun due(clan: Clan, afterMinute: Long, throughMinute: Long, enums: ClanEventEnums): List<ClanEventReminder> {
        if (throughMinute <= afterMinute) return emptyList()
        val due = ArrayList<ClanEventReminder>()
        for (slot in ClanEvents.SLOTS) {
            val event = ClanEvents.event(clan, slot)
            val start = startMinute(event) ?: continue
            for (offset in OFFSETS_MINUTES) {
                if (start - offset in (afterMinute + 1)..throughMinute) due += ClanEventReminder(slot, offset, text(event, offset, enums))
            }
        }
        return due
    }

    fun recipients(clan: Clan, channel: ClanChannelState, slot: Int): List<ClanChatter> = channel.chatters.filter {
        !it.guest && ClanEvents.notified(ClanEvents.notifications(clan, it.username), slot)
    }

    fun text(event: ClanEvent, offsetMinutes: Long, enums: ClanEventEnums): String {
        val name = enums.typeName(event.type)?.takeIf { it.isNotBlank() } ?: UNNAMED_EVENT
        val where = "on world ${event.world}"
        return when {
            offsetMinutes > 0 -> "Clan event reminder: $name starts in ${duration(offsetMinutes)} $where."
            offsetMinutes == 0L -> "Clan event: $name is starting now $where."
            else -> "Clan event: $name started ${duration(-offsetMinutes)} ago $where."
        }
    }

    private fun duration(minutes: Long): String = when {
        minutes % MINUTES_PER_DAY == 0L -> plural(minutes / MINUTES_PER_DAY, "day")
        minutes % MINUTES_PER_HOUR == 0L -> plural(minutes / MINUTES_PER_HOUR, "hour")
        else -> plural(minutes, "minute")
    }

    private fun plural(count: Long, unit: String): String = if (count == 1L) "1 $unit" else "$count ${unit}s"
}
