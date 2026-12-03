package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import org.drynor.cs2.Cs2Codec
import org.drynor.cs2.Cs2Op
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.InterfaceComponentDefinition
import world.gregs.voidps.cache.definition.decoder.InterfaceDecoder
import world.gregs.voidps.cache.definition.encoder.InterfaceEncoder
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import world.gregs.voidps.cache.source.ArchiveMetadata
import world.gregs.voidps.cache.source.codec.SourceArchive
import world.gregs.voidps.cache.source.codec.SourceCodecs
import world.gregs.voidps.cache.source.IndexNames
import world.gregs.voidps.cache.store.ArchiveGroup

/** Donor layout with native scroll/hover callbacks. Never copies scrambled donor CS2 bytecode. */
internal object ChambersRewardInterfaceAssets {
    const val ID = 3077
    fun run(sourcePath: Path, targetPath: Path, output: Path, install: Boolean) {
        require(!Files.exists(output) && sourcePath.toRealPath() != targetPath.toRealPath())
        val pinned = linkedMapOf<String, String>()
        val origins = linkedMapOf<String, String>()
        val before = FileCache(targetPath.toString(), writable = false).use { cache -> snapshot(cache) }
        val assets = FileCache(sourcePath.toString(), writable = false).use { source ->
            FileCache(targetPath.toString(), writable = false).use { target ->
                require(target.files(Index.INTERFACES, ID).isEmpty()) { "Reward interface ID occupied" }
                val files = source.files(Index.INTERFACES, ID)
                require(files.toSet() == (0..19).toSet())
                val result = mutableListOf<InfernoAssetWriter.Asset>()
                val sprites = mutableMapOf<Int, Int>()
                val occupied = target.archiveIds(Index.GRAPHICS).toMutableSet()
                val roots = mutableSetOf<Int>()
                fun pin(index: Int, archive: Int) = requireNotNull(target.data(index, archive, 0)).also { pinned["$index-$archive-0"] = hash(it) }
                fun sprite(origin: Int): Int = sprites.getOrPut(origin) {
                    val bytes = requireNotNull(source.data(Index.GRAPHICS, origin, 0))
                    origins["8-$origin-0"] = hash(bytes)
                    val alias = target.archiveIds(Index.GRAPHICS).firstOrNull { bytes.contentEquals(target.data(Index.GRAPHICS, it, 0)) }
                    if (alias != null) { pin(Index.GRAPHICS, alias); alias }
                    else (1..65534).first { it !in occupied }.also { id -> occupied += id; result += InfernoAssetWriter.Asset(Index.GRAPHICS, id, 0, bytes) }
                }
                for (file in files) {
                    val raw = requireNotNull(source.data(Index.INTERFACES, ID, file))
                    origins["3-$ID-$file"] = hash(raw)
                    val component = InterfaceComponentDefinition(id = (ID shl 16) or file)
                    with(InterfaceDecoder()) { component.read(BufferReader(raw)) }
                    require(component.type != 6) { "Unexpected party model dependency" }
                    // Native44 accepts component+graphic and preserves the client's selected sprite theme.
                    for (hook in component.hooks().values) if (hook.script == 44) {
                        require(hook.args.size == 2 && hook.args[0] == -2147483645)
                        hook.args[1] = sprite(hook.args[1] as Int)
                    }
                    component.hasScript = component.hooks().isNotEmpty()
                    for (hook in component.hooks().values) {
                        require(hook.script in setOf(29, 44))
                        val script = Cs2Codec.decode(pin(Index.CLIENT_SCRIPTS, hook.script))
                        require(hook.args.count { it is Int } == script.intArgsCount &&
                            hook.args.count { it is String } == script.stringArgsCount && script.longArgsCount == 0)
                        roots += hook.script
                    }
                    if (component.type == 5 && component.defaultImage >= 0) {
                        val origin = component.defaultImage
                        component.defaultImage = sprite(origin)
                    }
                    if (component.type == 4 && component.fontId >= 0) for (index in listOf(Index.GRAPHICS, Index.FONT_METRICS))
                        require(pin(index, component.fontId).contentEquals(source.data(index, component.fontId, 0)))
                    val bytes = BufferWriter(1 shl 16).also { with(InterfaceEncoder()) { it.encode(component) } }.toArray()
                    val check = InterfaceComponentDefinition(id = component.id)
                    with(InterfaceDecoder()) { check.read(BufferReader(bytes)) }
                    require(check == component) { "Reward component roundtrip $file" }
                    result += InfernoAssetWriter.Asset(Index.INTERFACES, ID, file, bytes)
                }
                val pending = ArrayDeque(roots)
                val visited = mutableSetOf<Int>()
                while (pending.isNotEmpty()) {
                    val id = pending.removeFirst()
                    if (!visited.add(id)) continue
                    require(visited.size < 256)
                    val bytes = pin(Index.CLIENT_SCRIPTS, id)
                    val script = Cs2Codec.decode(bytes)
                    check(bytes.contentEquals(Cs2Codec.encode(script)))
                    pending.addAll(script.instructions.filter { it.op == Cs2Op.GOSUB_WITH_PARAMS }.map { it.intOperand })
                }
                ZulrahActorPreview.validateFreshAssets(target, result)
                Files.createDirectory(output)
                result.forEach { Files.write(output.resolve("${it.index}-${it.archive}-${it.file}.bin"), it.bytes) }
                for ((key, group) in result.groupBy { it.index to it.archive }) {
                    val (index, archive) = key
                    val codec = SourceCodecs.codec(index)
                    val directory = output.resolve("source").resolve(IndexNames.name(index))
                    val ordered = group.sortedBy { it.file }
                    val ids = ordered.map { it.file }.toIntArray()
                    val files = ordered.map { it.bytes }
                    val unpacked = codec.unpack(directory, SourceArchive(index, archive, null, ids, ArchiveGroup.join(files), files, emptyList(), ArchiveMetadata()))
                    require(unpacked.pristine.isEmpty()) { "Imported source requires pristine sidecars" }
                    for (file in unpacked.files) { val path = directory.resolve(file.path); Files.createDirectories(path.parent); Files.write(path, file.bytes) }
                    val packed = codec.pack(directory, archive, ArchiveMetadata())
                    val check = ArchiveGroup.split(packed.group, packed.fileIds).files
                    require(packed.fileIds.contentEquals(ids) && check.zip(files).all { (a,b) -> a.contentEquals(b) })
                }
                Files.writeString(output.resolve("manifest.json"), Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), buildJsonObject {
                    put("scope", "chambers-reward-interface"); put("interface", ID)
                    put("nativeCallbacks", JsonArray(roots.sorted().map(::JsonPrimitive)))
                    put("sourceGitBaseline", "9d1b082c5ed3a086a87e6ec4e88691932567521b")
                    put("baselineArchives", buildJsonObject { before.forEach { (key,value) -> put(key,value) } })
                    put("sourceFiles", buildJsonObject { origins.forEach { (key, value) -> put(key, value) } })
                    put("reusedFiles", buildJsonObject { pinned.forEach { (key, value) -> put(key, value) } })
                    put("assets", JsonArray(result.map { buildJsonObject { put("index", it.index); put("archive", it.archive); put("file", it.file); put("sha256", hash(it.bytes)) } }))
                    put("clientValidated", false)
                }))
                result
            }
        }
        if (install) {
            InfernoAssetWriter.write(targetPath, assets)
            FileCache(targetPath.toString(), writable = false).use { cache ->
                assets.forEach { check(it.bytes.contentEquals(cache.data(it.index, it.archive, it.file))) }
                val after = snapshot(cache)
                val additions = assets.map { "${it.index}-${it.archive}" }.toSet()
                check(before.all { (key,value) -> after[key] == value }) { "Existing archive changed" }
                check(after.keys - before.keys == additions) { "Unexpected archive additions" }
                Files.writeString(output.resolve("verified-install.txt"), "${before.size} existing archive SHA-256 hashes unchanged; ${additions.size} new archives read back; no full source repack.\n")
            }
        }
        println("Verified ${assets.size} Raiding Reward assets (installed=$install)")
    }
    private fun snapshot(cache: world.gregs.voidps.cache.Cache): Map<String,String> = buildMap {
        for (index in cache.indices()) for (archive in cache.archiveIds(index)) put("$index-$archive", hash(requireNotNull(cache.container(index, archive))))
    }
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
