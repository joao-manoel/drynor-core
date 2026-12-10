package rs.drynor.core.persistence

import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import kotlinx.io.Buffer
import org.drynor.core.clan.ClanPackets
import org.drynor.core.clan.ClanSettingLayout
import org.drynor.core.gameval.gen.Varbitclansetting
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanEvent
import org.drynor.core.model.ClanRank
import org.drynor.core.model.ClanSetting
import org.drynor.core.net.prot.packet.ClanSettingsFull
import org.drynor.core.net.prot.revision.rev727.register727
import rs.drynor.core.protocol.ClanWire
import rs.drynor.core.protocol.PacketBody
import world.gregs.voidps.cache.definition.cs2.CS2Type
import world.gregs.voidps.cache.definition.data.ClanVarDefinition
import kotlin.test.*

class ClanNoticeboardProjectionTest {
    // The canonical native layouts are independently checked against config archive 54.
    private val json = ClanJson(definition = { id ->
        val bits = ClanSettingLayout.bits[id]
        ClanVarDefinition(id = id, type = if (id in ClanPackets.EVENT_FORUM_SETTINGS || id == 2) CS2Type.LONG else CS2Type.INT,
            baseVar = bits?.baseVar ?: -1, startBit = bits?.startBit ?: 0, endBit = bits?.endBit ?: 0)
    })
    private val event = ClanEvent(3, 2, 10, 1, 9500, 123, ClanRank.CAPTAIN, true, 9007199254740993L)

    @Test fun `persisted typed event reaches native packet fields and preserves long QFC`() {
        val clan = Clan(name = "Drynor").apply {
            events[2] = event.copy()
            vexillumEvent = 3
            settings[ClanSetting.EVENT2_WORLD.name] = 99
        }
        val reloaded = json.native(Gson().toJson(clan))
        assertEquals(event, reloaded.events[2])
        val protocol = register727()
        val encoded = PacketBody.encode(protocol, ClanWire.settings(reloaded, false, packedSettings = json.wireSettings(reloaded)))
        val source = Buffer().apply { write(encoded.bytes) }
        val decoded = runBlocking { protocol.decodeServerProt(encoded.opcode, source) } as ClanSettingsFull
        val fields = assertNotNull(decoded.settings).associateBy { it.key }
        fun native(id: Int): Int {
            val bits = ClanSettingLayout.bits[id] ?: return assertNotNull(fields.getValue(id).intValue)
            return (assertNotNull(fields.getValue(bits.baseVar).intValue) ushr bits.startBit) and bits.mask
        }
        assertEquals(137, encoded.opcode)
        assertEquals(0, encoded.bytes[0].toInt()) // listened/guest settings, used by noticeboard CS2
        assertEquals(event.type, native(ClanPackets.EVENT_TYPE_SETTINGS[2]))
        assertEquals(event.subtype, native(ClanPackets.EVENT_SUBTYPE_SETTINGS[2]))
        assertEquals(event.place, native(ClanPackets.EVENT_PLACE_SETTINGS[2]))
        assertEquals(event.world, native(ClanPackets.EVENT_WORLD_SETTINGS[2]))
        assertEquals(event.runeday, native(ClanPackets.EVENT_DATE_SETTINGS[2]))
        assertEquals(event.time, native(ClanPackets.EVENT_TIME_SETTINGS[2]))
        assertEquals(1, native(ClanPackets.EVENT_MANDATORY_SETTINGS[2]))
        assertEquals(event.minimumRank.iconId, native(ClanPackets.EVENT_RANK_SETTINGS[2]))
        assertEquals(3, native(Varbitclansetting.clan_event_vexillum_varclan))
        assertEquals(event.forumQfc, assertNotNull(fields.getValue(ClanPackets.EVENT_FORUM_SETTINGS[2]).longValue))
        assertTrue(source.exhausted())
        assertEquals(event, json.legacy(json.legacy(reloaded).toString()).events[2])
    }

    @Test fun `explicit typed clear overrides stale legacy event settings`() {
        val clan = Clan().apply {
            settings[ClanSetting.EVENT2_WORLD.name] = 99
            settings[ClanSetting.EVENT2_FORUM_QFC.name] = event.forumQfc
            settings[ClanSetting.HIGHLIGHTED_EVENT.name] = 3
        }
        val projected = json.wireSettings(json.legacy(json.legacy(clan).toString()))
        val world = ClanSettingLayout.of(ClanPackets.EVENT_WORLD_SETTINGS[2])
        assertEquals(0, ((projected.getValue(world.baseVar) as Int) ushr world.startBit) and world.mask)
        assertEquals(0L, projected[ClanPackets.EVENT_FORUM_SETTINGS[2]])
        val selected = ClanSettingLayout.of(Varbitclansetting.clan_event_vexillum_varclan)
        assertEquals(selected.mask, ((projected.getValue(selected.baseVar) as Int) ushr selected.startBit) and selected.mask)
    }

    @Test fun `legacy documents without typed events migrate native packed fields`() {
        val clan = Clan().apply { events[2] = event.copy(); vexillumEvent = 3 }
        val old = json.legacy(clan).apply { remove("events"); remove("vexillumEvent") }
        val migrated = json.legacy(old.toString())
        assertEquals(event, migrated.events[2])
        assertEquals(3, migrated.vexillumEvent)
    }
}
