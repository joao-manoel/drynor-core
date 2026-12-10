package rs.drynor.core.persistence

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanEvent
import org.drynor.core.model.ClanRank
import org.drynor.core.clan.ClanEvents
import org.drynor.core.clan.ClanPackets
import org.drynor.core.gameval.gen.Varbitclansetting
import org.drynor.core.model.ClanSetting
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.definition.data.ClanVarDefinition

/** Converts the old numeric/packed storage and HTTP contract at the boundary only. */
class ClanJson(
    private val definition: (Int) -> ClanVarDefinition? = { Cache.clanVarSettings.getOrNull(it) },
    private val gson: Gson = Gson(),
) {
    // The old world exposed some permission ids that the modern client no longer transmits.
    private val oldIds = ClanJson::class.java.getResourceAsStream("/drynor/migrations/legacy-clan-setting-ids.json").use { stream -> requireNotNull(stream); JsonParser.parseReader(stream.reader()).asJsonObject.entrySet().associate { it.key to it.value.asInt } }
    private fun oldId(setting: ClanSetting) = if (setting.id >= 0) setting.id else oldIds[setting.name] ?: -1
    fun native(json: String): Clan {
        val objectValue = JsonParser.parseString(json).asJsonObject
        val clan = gson.fromJson(objectValue, Clan::class.java)
        clan.settings = values(objectValue.getAsJsonObject("settings"), true)
        clan.vars = values(objectValue.getAsJsonObject("vars"), false)
        clan.synchronizeCitadelViews()
        if (!objectValue.has("events")) restoreLegacyEvents(clan)
        return clan
    }

    fun legacy(json: String): Clan {
        val source = JsonParser.parseString(json).asJsonObject
        val native = source.deepCopy().apply {
            add("leaderUsername", remove("clanLeaderUsername"))
            remove("settings"); remove("vars"); remove("updateBlock")
        }
        val clan = gson.fromJson(native, Clan::class.java)
        val raw = values(source.getAsJsonObject("settings"), false)
        clan.settings = raw.mapKeys { "raw:${it.key}" }.toMutableMap()
        if (raw.isNotEmpty()) {
            for (setting in ClanSetting.entries.filter { oldId(it) >= 0 }) {
                val id = oldId(setting)
                val layout = definition(id) ?: continue
                val value = if (layout.baseVar >= 0) {
                    val bits = (raw[layout.baseVar.toString()] as? Number)?.toInt() ?: 0
                    (bits ushr layout.startBit) and mask(layout.endBit - layout.startBit + 1)
                } else raw[id.toString()] ?: zero(setting)
                clan.settings[setting.name] = normalize(setting, value)
            }
        }
        clan.vars = values(source.getAsJsonObject("vars"), false)
        clan.synchronizeCitadelViews()
        if (!source.has("events")) restoreLegacyEvents(clan)
        return clan
    }

    fun legacy(clan: Clan): JsonObject {
        val result = gson.toJsonTree(clan).asJsonObject
        result.add("clanLeaderUsername", result.remove("leaderUsername"))
        val raw = clan.settings.filterKeys { it.startsWith("raw:") }.mapKeys { it.key.removePrefix("raw:") }.toMutableMap()
        val fields = clan.settings.mapNotNull { (key, value) ->
            val setting = ClanSetting.forName(key) ?: return@mapNotNull null
            val id = oldId(setting)
            if (id < 0) return@mapNotNull null
            val layout = requireNotNull(definition(id)) { "Missing clan setting definition $id" }
            Triple(setting, value, layout)
        }
        // Legacy documents may store both VAR_3 and its named flags. Apply base words first,
        // then named fields so a stale aggregate never erases a saved flag, colour or permission.
        for ((setting, value, layout) in fields.sortedBy { it.third.baseVar >= 0 }) {
            val id = oldId(setting)
            if (layout.baseVar >= 0) {
                val width = layout.endBit - layout.startBit + 1
                val shifted = mask(width) shl layout.startBit
                val old = (raw[layout.baseVar.toString()] as? Number)?.toInt() ?: 0
                raw[layout.baseVar.toString()] = (old and shifted.inv()) or (((value as Number).toInt() shl layout.startBit) and shifted)
            } else raw[id.toString()] = normalize(setting, value)
        }
        projectEvents(clan, raw)
        result.add("settings", gson.toJsonTree(raw))
        return result
    }

    /** Typed numbers for the old packet encoder; never round-trip 64-bit values through Double. */
    fun legacySettings(clan: Clan): Map<Int, Any> = values(legacy(clan).getAsJsonObject("settings"), false).map { (key, value) ->
        val id = key.toInt()
        val layout = definition(id)
        val typed = if (value is Number && (layout?.type?.longStackSize ?: 0) > 0) value.toLong() else value
        id to typed
    }.toMap()

    /** Only cache-defined ids can be sent to the client; unknown persisted fields stay in storage. */
    fun wireSettings(clan: Clan): Map<Int, Any> = legacySettings(clan).filterKeys { definition(it) != null }

    /** Native event commands own these fields, including an explicit clear of every slot. */
    private fun projectEvents(clan: Clan, raw: MutableMap<String, Any>) {
        fun write(id: Int, value: Number) {
            val layout = definition(id) ?: return
            if (layout.baseVar >= 0) {
                val field = mask(layout.endBit - layout.startBit + 1) shl layout.startBit
                val key = layout.baseVar.toString()
                val before = (raw[key] as? Number)?.toInt() ?: 0
                raw[key] = (before and field.inv()) or ((value.toInt() shl layout.startBit) and field)
            } else raw[id.toString()] = if ((layout.type?.longStackSize ?: 0) > 0) value.toLong() else value.toInt()
        }
        for (slot in 0 until Clan.MAX_EVENTS) {
            val event = ClanEvents.event(clan, slot + 1)
            write(ClanPackets.EVENT_TYPE_SETTINGS[slot], event.type)
            write(ClanPackets.EVENT_SUBTYPE_SETTINGS[slot], event.subtype)
            write(ClanPackets.EVENT_PLACE_SETTINGS[slot], event.place)
            write(ClanPackets.EVENT_WORLD_SETTINGS[slot], event.world)
            write(ClanPackets.EVENT_DATE_SETTINGS[slot], event.runeday)
            write(ClanPackets.EVENT_TIME_SETTINGS[slot], event.time)
            write(ClanPackets.EVENT_MANDATORY_SETTINGS[slot], if (event.mandatory) 1 else 0)
            write(ClanPackets.EVENT_RANK_SETTINGS[slot], event.minimumRank.iconId)
            write(ClanPackets.EVENT_FORUM_SETTINGS[slot], event.forumQfc)
        }
        write(Varbitclansetting.clan_event_vexillum_varclan, clan.vexillumEvent)
        write(Varbitclansetting.clan_event_time_varclan, if (clan.useClanTime) 1 else 0)
    }

    /** Only documents without the typed collection are migrated; empty typed events mean cleared. */
    private fun restoreLegacyEvents(clan: Clan) {
        fun value(id: Int): Long = ClanSetting.entries.firstOrNull { oldId(it) == id }
            ?.let { (clan.getSetting(it) as? Number)?.toLong() } ?: 0L
        clan.events = (0 until Clan.MAX_EVENTS).mapTo(ArrayList()) { slot ->
            val event = ClanEvent(
                type = value(ClanPackets.EVENT_TYPE_SETTINGS[slot]).toInt(),
                subtype = value(ClanPackets.EVENT_SUBTYPE_SETTINGS[slot]).toInt(),
                place = value(ClanPackets.EVENT_PLACE_SETTINGS[slot]).toInt(),
                world = value(ClanPackets.EVENT_WORLD_SETTINGS[slot]).toInt(),
                runeday = value(ClanPackets.EVENT_DATE_SETTINGS[slot]).toInt(),
                time = value(ClanPackets.EVENT_TIME_SETTINGS[slot]).toInt(),
                minimumRank = ClanRank.fromIconId(value(ClanPackets.EVENT_RANK_SETTINGS[slot]).toInt()),
                mandatory = value(ClanPackets.EVENT_MANDATORY_SETTINGS[slot]) != 0L,
                forumQfc = value(ClanPackets.EVENT_FORUM_SETTINGS[slot]),
            )
            if (event.empty() && event.type == 0 && event.subtype == 0 && event.place == 0 && event.world == 0 &&
                event.runeday == 0 && event.time == 0 && !event.mandatory && event.forumQfc == 0L) ClanEvent() else event
        }
        val selected = value(Varbitclansetting.clan_event_vexillum_varclan).toInt()
        clan.vexillumEvent = selected.takeIf { it in ClanEvents.SLOTS } ?: Clan.NO_VEXILLUM_EVENT
    }

    private fun values(objectValue: JsonObject?, settings: Boolean): MutableMap<String, Any> =
        objectValue?.entrySet()?.associate { (key, json) ->
            require(json.isJsonPrimitive) { "Clan values must be scalar" }
            val primitive = json.asJsonPrimitive
            val value: Any = if (primitive.isString) primitive.asString else {
                require(primitive.isNumber && primitive.asBigDecimal.stripTrailingZeros().scale() <= 0) { "Clan numbers must be integral" }
                val number = primitive.asBigDecimal.longValueExact()
                if (number in Int.MIN_VALUE..Int.MAX_VALUE) number.toInt() else number
            }
            key to if (settings) ClanSetting.forName(key)?.let { normalize(it, value) } ?: value else value
        }?.toMutableMap() ?: mutableMapOf()

    private fun normalize(setting: ClanSetting, value: Any): Any {
        if (value is Number && (definition(oldId(setting))?.type?.longStackSize ?: 0) > 0) return value.toLong()
        return when (setting.defaultValue) {
        is Long -> (value as Number).toLong()
        is Int -> {
            val number = (value as Number).toLong()
            require(number in Int.MIN_VALUE..Int.MAX_VALUE)
            number.toInt()
        }
        else -> value.toString()
        }
    }

    private fun zero(setting: ClanSetting): Any = when (setting.defaultValue) { is Long -> 0L; is Int -> 0; else -> "" }
    private fun mask(width: Int): Int { require(width in 1..32); return if (width == 32) -1 else (1 shl width) - 1 }
}
