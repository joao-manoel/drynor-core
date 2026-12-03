package org.drynor.tools.osrs

import org.drynor.tools.rsinterface.InterfaceStore
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.store.Container
import world.gregs.voidps.cache.store.FileStore
import world.gregs.voidps.cache.store.ReferenceTable
import java.io.File
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat

/** Bounded offline edit of the active guide; never rebuilds a stale source cache. */
object DrynorGuideLayout {
    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size == 2) { "DrynorGuideLayout <packed-cache> <output-directory>" }
        val path = Path.of(args[0])
        val output = File(args[1]).also { it.mkdirs() }
        check(!File(output, "after.json").exists()) { "Layout output already exists" }
        val before = snapshot(path)
        val assets = FileCache(path.toString(), writable = false).use { cache ->
            val store = InterfaceStore(cache)
            val doc = store.open(3073)
            check(doc.componentCount == 722)
            store.exportJson(doc, File(output, "before.json"))
            val c = doc.components
            // Forty pixels move from the details panel to Locations; the outer frame stays fixed-size safe.
            c[91].baseWidth = 162
            c[42].baseWidth = 161
            c[22].basePositionX = 296
            c[18].basePositionX = 285
            for (row in 92..692 step 6) {
                c[row].baseWidth = 165
                for (i in 1..4) c[row + i].baseWidth = 166
                c[row + 5].baseWidth = 157
            }
            for (id in listOf(19, 20, 23, 24, 25, 26) + (698..707)) {
                c[id].basePositionX += 40
                c[id].baseWidth -= 40
            }
            c[24].basePositionY = 88
            c[24].baseHeight = 132
            c[24].horizontalTextAlign = 0
            c[24].text = "Choose a location."
            c[25].hidden = true
            for (id in listOf(28, 30, 34)) {
                c[id].basePositionX += 40
                c[id].baseWidth -= 40
            }
            c[33].baseWidth = 79
            c[35].baseWidth = 79
            c[36].basePositionX = 314
            c[36].baseWidth = 78
            c[37].baseWidth = 78
            c[38].baseWidth = 76
            c[39].basePositionX = 0
            c[40].hidden = true
            // Recent labels used to be wider than their entire parent.
            for (id in listOf(46, 50, 54)) {
                c[id].basePositionX = 3
                c[id].baseWidth = 91
            }
            store.exportJson(doc, File(output, "intended.json"))
            c.mapIndexedNotNull { id, component ->
                val bytes = store.encode(component)
                if (bytes.contentEquals(cache.data(3, 3073, id))) null
                else InfernoAssetWriter.Asset(3, 3073, id, bytes, true)
            }
        }
        check(assets.isNotEmpty())
        InfernoAssetWriter.write(path, assets)
        FileCache(path.toString(), writable = false).use { cache ->
            for (asset in assets) check(asset.bytes.contentEquals(cache.data(3, 3073, asset.file)))
            InterfaceStore(cache).let { it.exportJson(it.open(3073), File(output, "after.json")) }
        }
        check(File(output, "after.json").readText() == File(output, "intended.json").readText())
        val after = snapshot(path)
        val changed = (before.keys + after.keys).filter { before[it] != after[it] }.toSet()
        check(changed == setOf("3/3073", "255/3")) { "Unexpected changes: $changed; restore rollback" }
        File(output, "validation.txt").writeText("Readback verified. Changed containers: $changed. Components: ${assets.size}. Unaffected: ${before.size - 2}.\n")
        println("Guide layout applied and readback verified: ${assets.size} components; $changed")
    }

    private fun snapshot(path: Path): Map<String, String> = buildMap {
        FileStore.open(path.toFile(), writable = false).use { store ->
            for (index in 0 until store.indexCount()) {
                val reference = store.read(255, index) ?: continue
                put("255/$index", hash(reference))
                val table = ReferenceTable.decode(Container.decode(reference).data())
                for (archive in table.archives) put("$index/${archive.id}", hash(requireNotNull(store.read(index, archive.id))))
            }
        }
    }

    private fun hash(bytes: ByteArray) = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
}
