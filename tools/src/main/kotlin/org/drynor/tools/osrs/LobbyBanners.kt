package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.GraphicDefinition
import world.gregs.voidps.cache.definition.decoder.GraphicDecoder
import world.gregs.voidps.cache.secure.CRC
import world.gregs.voidps.cache.source.ArchiveMetadata
import world.gregs.voidps.cache.source.codec.GraphicCodec
import world.gregs.voidps.cache.store.Container
import world.gregs.voidps.cache.store.FileStore
import world.gregs.voidps.cache.store.ReferenceTable
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import javax.imageio.ImageIO

/** Offline bounded replacement; stop readers and retain the affected source assets in Git first. */
object LobbyBanners {
    internal val ids = listOf(11910, 11955, 11956, 11957, 11958)
    internal val chambersIds = listOf(11955, 11958)
    internal const val WIDTH = 589
    internal const val HEIGHT = 127

    fun run(args: List<String>) {
        require(args.size == 5 && args[0] in listOf("audit", "apply")) {
            "cache lobby-banners <audit|apply> <packed-cache> <cerberus.png> <kraken.png> <report.json>"
        }
        val cerberus = Path.of(args[2]).toRealPath()
        val kraken = Path.of(args[3]).toRealPath()
        replace(args[0] == "apply", Path.of(args[1]).toRealPath(),
            mapOf("cerberus" to cerberus, "kraken" to kraken),
            ids.associateWith { if (it == 11910 || it == 11957) "kraken" else "cerberus" }, Path.of(args[4]))
    }

    fun runChambers(args: List<String>) {
        require(args.size == 4 && args[0] in listOf("audit", "apply")) {
            "cache lobby-cox-banner <audit|apply> <packed-cache> <chambers.png> <report.json>"
        }
        replace(args[0] == "apply", Path.of(args[1]).toRealPath(),
            mapOf("chambers" to Path.of(args[2]).toRealPath()), chambersIds.associateWith { "chambers" }, Path.of(args[3]))
    }

    private fun replace(apply: Boolean, packed: Path, images: Map<String, Path>, names: Map<Int, String>, reportPath: Path) {
        val report = reportPath.toAbsolutePath().normalize()
        require(!Files.exists(report)) { "Refusing to overwrite an existing report: $report" }
        require(!report.startsWith(packed)) { "Report must be outside the packed cache" }
        val encoded = images.mapValues { (_, path) -> encode(path) }
        val selectedIds = names.keys
        val assets = selectedIds.map { InfernoAssetWriter.Asset(Index.GRAPHICS, it, 0, encoded.getValue(names.getValue(it)), true) }
        val before = snapshot(packed)
        val originalTable = FileCache(packed.toString(), writable = false).use { cache ->
            val table = requireNotNull(cache.referenceTable(Index.GRAPHICS))
            for (id in selectedIds) {
                val entry = requireNotNull(table.archive(id)) { "Missing banner $id" }
                require(entry.fileIds.contentEquals(intArrayOf(0))) { "Unexpected files in banner $id" }
                validateShape(id, requireNotNull(cache.data(Index.GRAPHICS, id, 0)))
            }
            table
        }
        if (apply) {
            InfernoAssetWriter.write(packed, assets)
            FileCache(packed.toString(), writable = false).use { cache ->
                val table = requireNotNull(cache.referenceTable(Index.GRAPHICS))
                for (asset in assets) {
                    val actual = requireNotNull(cache.data(asset.index, asset.archive, asset.file))
                    check(actual.contentEquals(asset.bytes)) { "Readback mismatch ${asset.archive}" }
                    validateShape(asset.archive, actual)
                    val old = requireNotNull(originalTable.archive(asset.archive))
                    val entry = requireNotNull(table.archive(asset.archive))
                    check(old.nameHash == entry.nameHash && old.files.map { it.id to it.nameHash } == entry.files.map { it.id to it.nameHash })
                    check(entry.version == old.version + 1)
                    val container = requireNotNull(cache.container(asset.index, asset.archive))
                    check(entry.crc == CRC.calculate(container, 0, container.size - 2))
                    if (table.whirlpool) check(Container.decode(container).whirlpool().contentEquals(entry.whirlpool))
                }
            }
        }
        val after = snapshot(packed)
        val affected = selectedIds.map { "${Index.GRAPHICS}/$it" }.toSet() + "255/${Index.GRAPHICS}"
        val unchangedBefore = before.filterKeys { it !in affected }
        val unchangedAfter = after.filterKeys { it !in affected }
        check(unchangedBefore == unchangedAfter) { "Unaffected cache containers changed; restore the recorded Git baseline before restarting" }
        val changes = (before.keys + after.keys).filter { before[it] != after[it] }.sorted()
        check(if (apply) changes.toSet() == affected else changes.isEmpty()) { "Unexpected changed-container set: $changes" }
        val body = buildJsonObject {
            put("status", if (apply) "applied-readback-verified" else "audit-only")
            put("cache", packed.toString())
            put("dimensions", "${WIDTH}x$HEIGHT")
            put("unaffectedContainerCount", unchangedBefore.size)
            put("unaffectedSignatureBefore", signature(unchangedBefore))
            put("unaffectedSignatureAfter", signature(unchangedAfter))
            put("changedContainers", buildJsonArray { changes.forEach { add(it) } })
            put("assets", buildJsonArray { assets.forEach { asset -> add(buildJsonObject {
                put("index", asset.index); put("archive", asset.archive); put("file", asset.file)
                put("art", names.getValue(asset.archive)); put("payloadSha256", hash(asset.bytes))
                put("inputPngSha256", hash(Files.readAllBytes(images.getValue(names.getValue(asset.archive)))))
                put("originalContainerSha256", before.getValue("${asset.index}/${asset.archive}"))
                put("resultContainerSha256", after.getValue("${asset.index}/${asset.archive}"))
            }) } })
        }
        Files.createDirectories(report.parent)
        Files.writeString(report, Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), body))
        println("Lobby banners ${if (apply) "applied and verified" else "audited"}: ${selectedIds.size} sprites, ${unchangedBefore.size} unaffected containers unchanged. $report")
    }

    internal fun encode(path: Path): ByteArray {
        require(path.fileName.toString().endsWith(".png", ignoreCase = true)) { "Expected a prepared PNG" }
        val image = requireNotNull(ImageIO.read(path.toFile())) { "Cannot decode $path" }
        require(image.width == WIDTH && image.height == HEIGHT) { "Expected ${WIDTH}x$HEIGHT: $path" }
        val colours = HashSet<Int>()
        for (y in 0 until HEIGHT) for (x in 0 until WIDTH) {
            val pixel = image.getRGB(x, y)
            require(pixel ushr 24 == 255) { "Banner must be opaque: $path" }
            colours.add(pixel and 0xffffff)
        }
        require(colours.size <= 255) { "Prepare an adaptive 255-colour PNG before packing; refusing first-seen palette quantization (${colours.size} colours)" }
        val scratch = Files.createTempDirectory("drynor-lobby-banner-")
        try {
            val folder = Files.createDirectories(scratch.resolve("0"))
            Files.copy(path, folder.resolve("0.png"))
            val bytes = GraphicCodec.pack(scratch, 0, ArchiveMetadata()).group
            val frame = validateShape(0, bytes).graphics!!.single()
            for (y in 0 until HEIGHT) for (x in 0 until WIDTH) {
                val expected = image.getRGB(x, y) and 0xffffff
                val actual = frame.palette[frame.raster[x + y * WIDTH].toInt() and 255]
                check(actual == if (expected == 0) 1 else expected) { "PNG pixel changed while encoding" }
            }
            return bytes
        } finally {
            val target = scratch.toRealPath()
            val temporary = Path.of(System.getProperty("java.io.tmpdir")).toRealPath()
            check(target.startsWith(temporary) && target != temporary)
            Files.walk(target).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach(Files::delete) }
        }
    }

    private fun validateShape(id: Int, bytes: ByteArray): GraphicDefinition = GraphicDefinition(id).also {
        GraphicDecoder().readLoop(it, BufferReader(bytes))
        require(it.width == WIDTH && it.height == HEIGHT && it.graphics?.size == 1) { "Unexpected native banner shape $id" }
        val frame = it.graphics!!.single()
        require(frame.width == WIDTH && frame.height == HEIGHT && frame.offsetX == 0 && frame.offsetY == 0)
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

    private fun signature(values: Map<String, String>) = hash(values.toSortedMap().entries.joinToString("\n") { "${it.key}:${it.value}" }.toByteArray())
    private fun hash(bytes: ByteArray) = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
}
