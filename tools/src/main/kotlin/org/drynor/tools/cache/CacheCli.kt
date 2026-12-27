package org.drynor.tools.cache

import org.drynor.core.EnvVars
import org.drynor.tools.osrs.DonatorAssets
import org.drynor.tools.osrs.LobbyBanners
import org.drynor.tools.rsinterface.InterfaceStore
import world.gregs.voidps.cache.source.ArchiveMetadata
import world.gregs.voidps.cache.source.SourceFiles
import world.gregs.voidps.cache.source.codec.SourceArchive
import world.gregs.voidps.cache.source.codec.SourceCodecs
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.source.Builder
import world.gregs.voidps.cache.source.Packer
import world.gregs.voidps.cache.source.SourceTree
import world.gregs.voidps.cache.source.Unpacker
import world.gregs.voidps.cache.source.Verifier
import java.io.File
import java.nio.file.Files
import kotlin.system.exitProcess

/**
 * `tools cache ...` - the cache source tree from the command line.
 *
 * The tree is the whole packed cache unpacked into one file per asset; `docs/cache-source.md` is
 * the contract it upholds. Everything here is a thin shell over
 * [world.gregs.voidps.cache.source]: [Unpacker] one way, [Packer] and [Builder] the other,
 * [Verifier] to prove the two agree byte for byte, and a read-only inventory for `status`.
 *
 * ```
 * cache unpack <tree> [packedDir]     unpack a packed cache (default CACHE_PATH) into a tree
 * cache pack <tree> <outDir>          full pack
 * cache build <tree> <outDir>         incremental pack (what the server runs on startup)
 * cache verify <tree> <packedDir>     container-level parity report against a packed cache
 * cache status <tree>                 codec per index, pristine counts, stale sidecars
 * ```
 *
 * Only `unpack` opens a packed cache, which is why `Main` dispatches this before it loads one.
 */
fun runCache(args: List<String>) {
    when (args.firstOrNull()?.lowercase()) {
        "trivia-guide" -> TriviaGuideAssets.run(args.drop(1))
        "bank-presets" -> BankPresetAssets.run(args.drop(1))
        "bank-last-preset" -> BankLastPresetAssets.run(args.drop(1))
        "donator-assets" -> DonatorAssets.run(args.drop(1))
        "lobby-banners" -> LobbyBanners.run(args.drop(1))
        "lobby-cox-banner" -> LobbyBanners.runChambers(args.drop(1))
        "unpack" -> unpack(args.drop(1))
        "export-interface" -> exportInterface(args.drop(1))
        "export-archive" -> exportArchive(args.drop(1))
        "citadel-habitat-maps" -> CitadelHabitatMaps.run(args.drop(1))
        "content-assets" -> BankPresetAssets.run(args.drop(1), content = true)
        "archive-range" -> {
            require(args.size == 3) { "cache archive-range <index> <packedDir>" }
            FileCache.load(args[2]).use { cache ->
                val ids = cache.archiveIds(args[1].toInt())
                println("index=${args[1]} count=${ids.size} max=${ids.maxOrNull()}")
            }
        }
        "import-archive" -> importArchive(args.drop(1))
        "compare" -> compareCaches(args.drop(1))
        "preserve-archive" -> preserveArchive(args.drop(1))
        "pack" -> pack(args.drop(1))
        "build" -> build(args.drop(1))
        "verify" -> verify(args.drop(1))
        "status" -> status(args.drop(1))
        else -> printCacheUsage()
    }
}

fun printCacheUsage() {
    println(
        """
        cache unpack <tree> [packedDir]  Unpack a packed cache into a source tree.
        cache trivia-guide <audit|apply> <packed> <tree> <report-dir>  Clone NPC 6139 as independent Drynor Guide 16020; explicit offline overlay only.
        cache donator-assets <audit|apply> <gielenor-packed> <drynor-packed> <report.json>  Transfer six chat icons and eleven bonds after backup/readers-stop.
        cache lobby-banners <audit|apply> <packed-cache> <cerberus.png> <kraken.png> <report.json>  Replace five 589x127 lobby sprites only; stop readers and record Git source baseline before apply.
        cache lobby-cox-banner <audit|apply> <packed-cache> <chambers.png> <report.json>  Replace slots 11955/11958 only; preserve Cerberus and Kraken, stop readers and record Git source baseline before apply.
                                         packedDir defaults to CACHE_PATH (${EnvVars.cachePath}).
        cache export-interface <id> <packedDir> <output.json>  Export one interface without unpacking unrelated cache indices.
        cache export-archive <index> <archive> <packedDir> <outputDir>  Read one runtime archive into editable source files.
        cache import-archive <index> <archive> <donorDir> <tree>  Add one missing donor archive to an isolated cache source tree.
        cache compare <oldDir> <newDir>  List payload differences between two packed caches.
        cache preserve-archive <index> <archive> <packedDir> <tree>  Keep an incompatible archive's original container.
        cache pack <tree> <outDir>       Pack a source tree into a cache, from scratch.
        cache build <tree> <outDir>      Rebuild a cache, repacking only what changed.
        cache verify <tree> <packedDir>  Prove packing <tree> reproduces <packedDir> exactly.
                                         Exits 1 on any difference.
        cache status <tree>              Per index: codec, archives, files, pristine, opaque.
        """.trimIndent()
    )
}

private fun preserveArchive(args: List<String>) {
    val index = args.getOrNull(0)?.toIntOrNull()
    val archive = args.getOrNull(1)?.toIntOrNull()
    val packed = args.getOrNull(2)
    val target = args.getOrNull(3)
    if (index == null || archive == null || packed == null || target == null) {
        println("usage: cache preserve-archive <index> <archive> <packedDir> <tree>")
        return
    }
    val tree = SourceTree.open(File(target))
    val metadata = tree.metadata(index)
    val entry = metadata.archive(archive) ?: error("Archive $index/$archive is absent from $target")
    FileCache.load(packed).use { cache ->
        val bytes = cache.container(index, archive) ?: error("Archive $index/$archive is absent from $packed")
        val version = cache.archiveVersion(index, archive) and 0xffff
        val trailer = if (bytes.size >= 2 && version ==
            (((bytes[bytes.size - 2].toInt() and 0xff) shl 8) or (bytes[bytes.size - 1].toInt() and 0xff))
        ) 2 else 0
        entry.opaque = true
        entry.pristine = emptyMap()
        entry.fileIds(cache.files(index, archive))
        Files.write(tree.indexDirectory(index).resolve("$archive${SourceTree.OPAQUE_EXTENSION}"), bytes.copyOf(bytes.size - trailer))
        tree.writeMetadata(metadata)
        println("Preserved $index/$archive as an opaque container")
    }
}

private fun compareCaches(args: List<String>) {
    val oldDir = args.getOrNull(0)
    val newDir = args.getOrNull(1)
    if (oldDir == null || newDir == null) {
        println("usage: cache compare <oldDir> <newDir>")
        return
    }
    FileCache.load(oldDir).use { old ->
        FileCache.load(newDir).use { current ->
            var changed = 0
            var added = 0
            var removed = 0
            for (index in 0 until maxOf(old.indexCount(), current.indexCount())) {
                val oldArchives = old.archives(index).toSet()
                val newArchives = current.archives(index).toSet()
                for (archive in oldArchives + newArchives) {
                    if (archive !in oldArchives) {
                        println("added $index/$archive")
                        added++
                        continue
                    }
                    if (archive !in newArchives) {
                        println("removed $index/$archive")
                        removed++
                        continue
                    }
                    if (old.container(index, archive)?.contentEquals(current.container(index, archive) ?: byteArrayOf()) == true) continue
                    val oldFiles = old.files(index, archive)
                    val newFiles = current.files(index, archive)
                    val equal = oldFiles.contentEquals(newFiles) && oldFiles.all { file ->
                        val before = old.data(index, archive, file)
                        val after = current.data(index, archive, file)
                        before != null && after != null && before.contentEquals(after)
                    }
                    if (!equal) {
                        println("changed $index/$archive")
                        changed++
                    }
                }
            }
            println("Differences: $added added, $removed removed, $changed changed archives")
        }
    }
}

private fun importArchive(args: List<String>) {
    val index = args.getOrNull(0)?.toIntOrNull()
    val archive = args.getOrNull(1)?.toIntOrNull()
    val donor = args.getOrNull(2)
    val target = args.getOrNull(3)
    if (index == null || archive == null || donor == null || target == null) {
        println("usage: cache import-archive <index> <archive> <donorDir> <tree>")
        return
    }
    val tree = SourceTree.open(File(target))
    val metadata = tree.metadata(index)
    check(metadata.archive(archive) == null) { "Target index $index archive $archive already exists" }
    FileCache.load(donor).use { cache ->
        val ids = cache.files(index, archive)
        check(ids.isNotEmpty()) { "Donor index $index archive $archive is empty" }
        val bytes = ids.map { file -> cache.data(index, archive, file) ?: error("Missing donor file $file") }
        val entry = ArchiveMetadata(version = cache.archiveVersion(index, archive))
        val codec = SourceCodecs.codec(index)
        val output = codec.unpack(tree.indexDirectory(index), SourceArchive(index, archive, null, ids, byteArrayOf(), bytes, emptyList(), entry))
        for (file in output.files) {
            SourceFiles.write(tree.indexDirectory(index).resolve(file.path), file.bytes)
        }
        entry.pristine = output.pristine
        metadata.archives[archive] = entry
        tree.writeMetadata(metadata)
        println("Imported index $index archive $archive (${ids.size} files) into $target")
    }
}

private fun exportArchive(args: List<String>) {
    require(args.size == 4) { "cache export-archive <index> <archive> <packedDir> <outputDir>" }
    val index = args[0].toInt()
    val archive = args[1].toInt()
    val output = File(args[3]).toPath().toAbsolutePath()
    require(!Files.exists(output)) { "Export output already exists" }
    FileCache.load(args[2]).use { cache ->
        val ids = cache.files(index, archive)
        require(ids.isNotEmpty()) { "Runtime archive $index/$archive is absent" }
        val files = ids.map { requireNotNull(cache.data(index, archive, it)) }
        val metadata = ArchiveMetadata(version = cache.archiveVersion(index, archive))
        val unpacked = SourceCodecs.codec(index).unpack(output,
            SourceArchive(index, archive, null, ids, world.gregs.voidps.cache.store.ArchiveGroup.join(files), files, emptyList(), metadata))
        for (file in unpacked.files) {
            val target = output.resolve(file.path).normalize()
            require(target.startsWith(output))
            SourceFiles.write(target, file.bytes)
        }
        println("Exported runtime $index/$archive: ${ids.size} files; no runtime changes")
    }
}

private fun exportInterface(args: List<String>) {
    val id = args.getOrNull(0)?.toIntOrNull()
    val packed = args.getOrNull(1)
    val output = args.getOrNull(2)
    if (id == null || packed == null || output == null) {
        println("usage: cache export-interface <id> <packedDir> <output.json>")
        return
    }
    FileCache.load(packed).use { cache ->
        val store = InterfaceStore(cache)
        check(store.exists(id)) { "Interface $id does not exist in $packed" }
        val document = store.open(id)
        store.exportJson(document, File(output))
        println("Exported interface $id with ${document.componentCount} components to $output")
    }
}

/** `cache unpack <tree> [packedDir]` - a packed cache into a source tree. */
private fun unpack(args: List<String>) {
    val treePath = args.getOrNull(0)
    if (treePath == null) {
        println("usage: cache unpack <tree> [packedDir]")
        return
    }
    val packed = args.getOrNull(1) ?: EnvVars.cachePath
    println("Unpacking ${File(packed).absolutePath} into ${File(treePath).absolutePath}")
    val tree = SourceTree.create(File(treePath))
    // The keys are the only thing the tree cannot derive: the `l`/`n` map archives are stored
    // decrypted with their key in the metadata, so an unpack without them leaves every encrypted
    // archive opaque and the tree becomes a worse copy of the cache than it should be.
    val keys = Unpacker.mapKeys()
    println("map keys: ${keys.size} regions")
    val cache = FileCache.load(packed)
    val report = try {
        Unpacker.unpack(cache, tree, keys) { println("  $it") }
    } finally {
        cache.close()
    }
    println()
    println("  indices  : ${report.indices}")
    println("  archives : ${report.archives}")
    println("  files    : ${report.files} (${report.bytes} bytes)")
    println("  written  : ${report.written}")
    println("  deleted  : ${report.deleted}")
    println("  opaque   : ${report.opaque}")
    println("  pristine : ${report.pristine} files, ${report.inexact} archives")
    println("  missing  : ${report.missing}")
    println("  time     : ${report.millis} ms")
}

/** `cache pack <tree> <outDir>` - every archive, from scratch. */
private fun pack(args: List<String>) {
    val treePath = args.getOrNull(0)
    val output = args.getOrNull(1)
    if (treePath == null || output == null) {
        println("usage: cache pack <tree> <outDir>")
        return
    }
    val tree = open(treePath) ?: return
    println("Packing $tree into ${File(output).absolutePath}")
    val result = Packer.pack(tree, File(output)) { println("  $it") }
    println()
    println("  indices  : ${result.indices}")
    println("  archives : ${result.archives}")
    println("  bytes    : ${result.bytes}")
    println("  time     : ${result.millis} ms")
}

/** `cache build <tree> <outDir>` - what the server runs on startup. */
private fun build(args: List<String>) {
    val treePath = args.getOrNull(0)
    val output = args.getOrNull(1)
    if (treePath == null || output == null) {
        println("usage: cache build <tree> <outDir>")
        return
    }
    val tree = open(treePath) ?: return
    println("Building $tree into ${File(output).absolutePath}")
    val result = Builder.build(tree, File(output)) { println("  $it") }
    println()
    if (result.full) {
        println("  full pack     : ${result.reason}")
    } else {
        println("  incremental   : ${if (result.unchanged) "nothing changed" else "patched"}")
    }
    println("  changed files : ${result.changedFiles} (${result.hashedFiles} hashed)")
    println("  archives      : ${result.archives} repacked, ${result.removed} removed")
    println("  tables        : ${result.indices} rewritten")
    println("  time          : ${result.millis} ms")
}

/** `cache verify <tree> <packedDir>` - the parity guarantee, as an exit code. */
private fun verify(args: List<String>) {
    val treePath = args.getOrNull(0)
    val packed = args.getOrNull(1)
    if (treePath == null || packed == null) {
        println("usage: cache verify <tree> <packedDir>")
        return
    }
    val tree = open(treePath) ?: return
    println("Verifying $tree against ${File(packed).absolutePath}")
    val report = Verifier.verify(tree, File(packed), report = { println("  $it") })
    println()
    println("  containers   : ${report.identical} identical, ${report.recompiled} recompiled, " +
        "${report.different} different, ${report.missing} missing, ${report.extra} extra")
    println("  tables       : ${report.tables}/${report.indices.size} identical" +
        if (report.tablesRecompiled > 0) ", ${report.tablesRecompiled} recompiled" else "")
    println("  version table: " + when {
        report.versionTablesMatch -> "matches"
        report.versionTableAccountedFor -> "recompiled"
        else -> "DIFFERS"
    })
    println("  time         : ${report.millis} ms")
    if (report.parity) {
        val total = report.identical + report.recompiled + report.indices.size
        println()
        if (report.recompiled == 0) {
            println("Parity: every one of the $total containers came out byte for byte identical.")
        } else {
            println(
                "Parity: $total containers and tables, byte for byte except the ${report.recompiled} " +
                    "clientscripts the compiler reproduces equivalently, the reference table carrying " +
                    "their CRCs and the version table derived from it."
            )
        }
        return
    }
    println()
    println("PARITY FAILED - the tree does not reproduce ${File(packed).absolutePath}.")
    exitProcess(1)
}

/**
 * `cache status <tree>` - what the tree holds and what it is still keeping original bytes for.
 *
 * The pristine count is the number of editable files whose codec could not reproduce the shipped
 * bytes, so a `.pristine` sidecar is carrying them; the goal is zero, and index 12 - which is
 * compiled from its TypeScript on every pack and keeps no sidecar - contributes none. A *stale*
 * sidecar is one whose editable file no longer hashes to the value `index.json` recorded, which is
 * how a pack knows to compile the edit rather than emit the original - it is reported here so an
 * edit that has not been packed yet is visible.
 */
private fun status(args: List<String>) {
    val treePath = args.getOrNull(0)
    if (treePath == null) {
        println("usage: cache status <tree>")
        return
    }
    val tree = open(treePath) ?: return
    // Every number here is a property of the tree's contract - which archive a path belongs to is
    // the codec's answer and nobody else's - so the tree derives them and this only prints them.
    val status = tree.status()
    println("$tree, format ${tree.format}, ${tree.indexCount} indices")
    println(
        "gamevals: " + if (status.gamevals < 0) {
            "MISSING (${tree.gamevals.toAbsolutePath()})"
        } else {
            "${status.gamevals} catalogs"
        }
    )
    println()
    println(
        "%-3s %-21s %-15s %9s %9s %9s %7s %7s".format(
            "id", "index", "codec", "archives", "files", "pristine", "opaque", "stale"
        )
    )
    for (index in status.indices) {
        println(
            "%-3d %-21s %-15s %9d %9d %9d %7d %7d".format(
                index.index, index.name, index.codec, index.archives, index.files,
                index.pristine, index.opaque, index.stale.size
            )
        )
    }
    println(
        "%-3s %-21s %-15s %9d %9d %9d %7d %7d".format(
            "", "total", "", status.archives, status.files, status.pristine, status.opaque,
            status.stale.size
        )
    )
    val stale = status.stale
    for (example in stale.take(STALE_EXAMPLES)) {
        println("  stale: $example")
    }
    if (stale.size > STALE_EXAMPLES) {
        println("  ... and ${stale.size - STALE_EXAMPLES} more")
    }
}

/** Open the tree at [path], or explain why it is not one. */
private fun open(path: String): SourceTree? {
    return try {
        SourceTree.open(File(path))
    } catch (e: Exception) {
        println("Not a cache source tree: ${e.message}")
        null
    }
}

/** How many stale sidecars are named individually. */
private const val STALE_EXAMPLES = 10
