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

/** Donor layout with native scroll/hover callbacks. Never copies scrambled donor CS2 bytecode. */
internal object ChambersPartyAssets {
    const val ID = 3078
    fun run(sourcePath: Path, targetPath: Path, output: Path, install: Boolean) {
        require(!Files.exists(output) && sourcePath.toRealPath() != targetPath.toRealPath())
        val pinned = linkedMapOf<String, String>()
        val origins = linkedMapOf<String, String>()
        val assets = FileCache(sourcePath.toString(), writable = false).use { source ->
            FileCache(targetPath.toString(), writable = false).use { target ->
                require(target.files(Index.INTERFACES, ID).isEmpty()) { "Party interface ID occupied" }
                val files = source.files(Index.INTERFACES, ID)
                require(files.toSet() == (0..1023).toSet())
                val result = mutableListOf<InfernoAssetWriter.Asset>()
                val sprites = mutableMapOf<Int, Int>()
                val occupied = target.archiveIds(Index.GRAPHICS).toMutableSet()
                val roots = mutableSetOf<Int>()
                fun pin(index: Int, archive: Int) = requireNotNull(target.data(index, archive, 0)).also { pinned["$index-$archive-0"] = hash(it) }
                for (file in files) {
                    val raw = requireNotNull(source.data(Index.INTERFACES, ID, file))
                    origins["3-$ID-$file"] = hash(raw)
                    val component = InterfaceComponentDefinition(id = (ID shl 16) or file)
                    with(InterfaceDecoder()) { component.read(BufferReader(raw)) }
                    require(component.type != 6) { "Unexpected party model dependency" }
                    // Native1962 checks inventory item2996 and colors a component. It is not a party initializer.
                    if (component.onLoadScript?.script == 1962) component.onLoadScript = null
                    if (component.mouseLeaveScript?.script == 1962) component.mouseLeaveScript = null
                    component.hasScript = component.hooks().isNotEmpty()
                    for (hook in component.hooks().values) {
                        require(hook.script in setOf(30, 45, 92, 94, 96, 1357))
                        val script = Cs2Codec.decode(pin(Index.CLIENT_SCRIPTS, hook.script))
                        require(hook.args.count { it is Int } == script.intArgsCount &&
                            hook.args.count { it is String } == script.stringArgsCount && script.longArgsCount == 0)
                        roots += hook.script
                    }
                    if (component.type == 5 && component.defaultImage >= 0) {
                        val origin = component.defaultImage
                        component.defaultImage = sprites.getOrPut(origin) {
                            val bytes = requireNotNull(source.data(Index.GRAPHICS, origin, 0))
                            origins["8-$origin-0"] = hash(bytes)
                            if (bytes.contentEquals(target.data(Index.GRAPHICS, origin, 0))) { pin(Index.GRAPHICS, origin); origin }
                            else (1..65534).first { it !in occupied }.also { id -> occupied += id; result += InfernoAssetWriter.Asset(Index.GRAPHICS, id, 0, bytes) }
                        }
                    }
                    if (component.type == 4 && component.fontId >= 0) for (index in listOf(Index.GRAPHICS, Index.FONT_METRICS))
                        require(pin(index, component.fontId).contentEquals(source.data(index, component.fontId, 0)))
                    val bytes = BufferWriter(1 shl 16).also { with(InterfaceEncoder()) { it.encode(component) } }.toArray()
                    val check = InterfaceComponentDefinition(id = component.id)
                    with(InterfaceDecoder()) { check.read(BufferReader(bytes)) }
                    require(check == component) { "Party component roundtrip $file" }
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
                Files.writeString(output.resolve("manifest.json"), Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), buildJsonObject {
                    put("scope", "chambers-raiding-party-tab"); put("interface", ID)
                    put("nativeCallbacks", JsonArray(roots.sorted().map(::JsonPrimitive)))
                    put("removedInventoryColourHook", 1962)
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
            FileCache(targetPath.toString(), writable = false).use { cache -> assets.forEach { check(it.bytes.contentEquals(cache.data(it.index, it.archive, it.file))) } }
        }
        println("Verified ${assets.size} Raiding Party assets (installed=$install)")
    }
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
