package org.drynor.tools.cache

import org.drynor.core.map.RegionLoader
import org.drynor.tools.osrs.InfernoAssetWriter
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.source.ArchiveMetadata
import world.gregs.voidps.cache.source.SourceTree
import world.gregs.voidps.cache.source.codec.MapCodec
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Add the habitat atlas by name, never by upstream archive numbers. Existing maps are immutable. */
internal object CitadelHabitatMaps {
    fun run(args: List<String>) {
        require(args.size == 4 && args[0] in setOf("audit", "apply")) {
            "cache citadel-habitat-maps <audit|apply> <source> <packed> <report>"
        }
        val tree = SourceTree.open(File(args[1]))
        val packed = Path.of(args[2]).toRealPath()
        val report = Path.of(args[3]).toAbsolutePath()
        Files.createDirectories(report)
        val metadata = tree.metadata(5)
        val assets = mutableListOf<InfernoAssetWriter.Asset>()
        val manifest = mutableListOf<String>()
        val before = FileCache(packed.toString(), writable = false).use { cache ->
            var next = maxOf(cache.archiveIds(5).maxOrNull() ?: -1, metadata.archives.keys.maxOrNull() ?: -1) + 1
            for (x in 93..109) for ((prefix, file) in listOf("m" to "terrain", "l" to "locs")) {
                val name = "${prefix}${x}_63"
                val current = cache.archiveId(5, name)
                val id = if (current >= 0) current else next++
                val meta = ArchiveMetadata(version = 1, nameHash = name.hashCode())
                val candidate = MapCodec.pack(tree.indexDirectory(5), id, meta)
                require(candidate.fileIds.contentEquals(intArrayOf(0)))
                val bytes = candidate.group
                // Earlier source imports may bind the same name to an occupied upstream ID.
                // Keep one canonical binding without replacing that runtime archive.
                metadata.archives.entries.removeIf { it.key != id && it.value.nameHash == meta.nameHash }
                if (current >= 0) {
                    require(bytes.contentEquals(cache.data(5, current, 0))) { "Existing map differs: $name; merge required" }
                    metadata.archives[id] = meta
                    continue
                }
                require(!metadata.archives.containsKey(id))
                metadata.archives[id] = meta
                assets += InfernoAssetWriter.Asset(5, id, 0, bytes, archiveName = name)
                manifest += "$id $name maps/${x}_63/$file.json ${hash(bytes)}"
                Files.write(report.resolve("5-$id-0.bin"), bytes)
            }
            snapshot(cache)
        }
        Files.write(report.resolve("maps.txt"), manifest)
        Files.write(report.resolve("before-archives.txt"), before.map { "${it.key} ${it.value}" })
        println("Habitat atlas: ${assets.size} additions; ${before.size} existing archives preserved")
        if (args[0] != "apply") return
        require(before == FileCache(packed.toString(), writable = false).use(::snapshot))
        InfernoAssetWriter.write(packed, assets)
        FileCache(packed.toString(), writable = false).use { cache ->
            val after = snapshot(cache)
            require(before.all { (key, value) -> after[key] == value }) { "Existing archive changed" }
            require(after.size == before.size + assets.size)
            assets.forEach { asset ->
                require(cache.archiveId(5, asset.archiveName!!) == asset.archive)
                require(asset.bytes.contentEquals(cache.data(5, asset.archive, 0)))
            }
            for (x in 93..109) {
                val region = requireNotNull(RegionLoader.loadRegion(cache, x, 63, useCache = false))
                require(region.objects.isNotEmpty())
                require((0 until 64).any { tx -> (0 until 64).any { ty ->
                    val tile = RegionLoader.getTileInfo(region.tiles, tx, ty, 0)
                    tile.underlayId != 0 || tile.overlayId != 0
                } }) { "Empty terrain in habitat atlas $x,63" }
            }
        }
        tree.writeMetadata(metadata)
        Files.writeString(report.resolve("verified-install.txt"),
            "${assets.size} map archives added; ${before.size} existing archive hashes unchanged; 17 atlas regions decoded.\n")
    }
    private fun snapshot(cache: world.gregs.voidps.cache.Cache): Map<String, String> = buildMap {
        for (index in cache.indices()) for (archive in cache.archiveIds(index))
            put("$index/$archive", hash(requireNotNull(cache.container(index, archive))))
    }
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
