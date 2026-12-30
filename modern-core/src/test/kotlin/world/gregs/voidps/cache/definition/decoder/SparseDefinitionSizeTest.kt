package world.gregs.voidps.cache.definition.decoder

import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.MemoryCache
import world.gregs.voidps.cache.store.ArchiveEntry
import world.gregs.voidps.cache.store.FileEntry
import world.gregs.voidps.cache.store.ReferenceTable
import kotlin.test.Test
import kotlin.test.assertEquals

class SparseDefinitionSizeTest {
    @Test fun `sparse imported ids remain within loaded table bounds`() {
        val cache = MemoryCache(22)
        for (index in listOf(Index.NPCS, Index.ANIMATIONS, Index.OBJECTS, Index.SPOTANIMS, Index.ITEMS)) {
            val table = ReferenceTable()
            table.add(ArchiveEntry(3).also { archive ->
                archive.files.add(FileEntry(0))
                archive.files.add(FileEntry(117))
            })
            cache.indexTable(index, table)
        }
        assertEquals(3 * 128 + 117, NPCDecoder().size(cache))
        assertEquals(3 * 128 + 117, AnimationDecoder().size(cache))
        assertEquals(3 * 256 + 117, ObjectDecoder().size(cache))
        assertEquals(3 * 256 + 117, SpotAnimDecoder().size(cache))
        assertEquals(3 * 256 + 117, ItemDecoder().size(cache))
    }
    @Test fun `absent indexes have no definitions`() {
        val cache = MemoryCache(22)
        assertEquals(-1, NPCDecoder().size(cache))
        assertEquals(-1, AnimationDecoder().size(cache))
        assertEquals(-1, ObjectDecoder().size(cache))
        assertEquals(-1, SpotAnimDecoder().size(cache))
        assertEquals(-1, ItemDecoder().size(cache))
    }

    @Test fun `sparse item beyond previous dense range loads its name and cape slot`() {
        val cache = MemoryCache(22)
        cache.indexTable(Index.ITEMS, ReferenceTable().also { table ->
            table.add(ArchiveEntry(117).also { it.files.add(FileEntry(48)) })
        })
        cache.data[Index.ITEMS] = arrayOfNulls(118)
        cache.data[Index.ITEMS]!![117] = arrayOfNulls(49)
        cache.data[Index.ITEMS]!![117]!![48] = byteArrayOf(2) + "Infernal cape".toByteArray(Charsets.US_ASCII) + byteArrayOf(0, 13, 1, 0)
        val items = ItemDecoder().load(cache)
        assertEquals(30001, items.size)
        assertEquals("Infernal cape", items[30000].name)
        assertEquals(1, items[30000].wearPos)
        assertEquals("null", items[29999].name)
    }

    @Test fun `sparse Premier varbit is loaded past holes in the last archive`() {
        val cache = MemoryCache(23)
        cache.indexTable(Index.VAR_BIT, ReferenceTable().also { table ->
            table.add(ArchiveEntry(11).also { archive ->
                archive.files.add(FileEntry(0))
                archive.files.add(FileEntry(614))
            })
        })
        cache.data[Index.VAR_BIT] = arrayOfNulls(12)
        cache.data[Index.VAR_BIT]!![11] = arrayOfNulls(615)
        cache.data[Index.VAR_BIT]!![11]!![614] = byteArrayOf(1, 10, -85, 3, 3, 0)
        val loaded = VarBitDecoder().load(cache)
        assertEquals(11879, loaded.size)
        assertEquals(2731, loaded[11878].index)
        assertEquals(3, loaded[11878].startBit)
        val previous = org.drynor.core.cache.DefinitionTables.varbits
        try {
            org.drynor.core.cache.DefinitionTables.varbits = loaded
            val vars = org.drynor.core.model.Vars().initWithoutSession(2732)
            vars.setVarBit(11878, 1)
            assertEquals(8, vars.getVar(2731))
            assertEquals(1, vars.getVarBit(11878))
            vars.setVarBit(11878, 0)
            assertEquals(0, vars.getVar(2731))
        } finally { org.drynor.core.cache.DefinitionTables.varbits = previous }
        assertEquals(-1, VarBitDecoder().size(MemoryCache(23)))
    }
}
