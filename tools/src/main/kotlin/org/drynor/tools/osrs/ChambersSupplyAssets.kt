package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.ItemDefinition
import world.gregs.voidps.cache.definition.decoder.ItemDecoder
import world.gregs.voidps.cache.definition.decoder.ModelDecoder
import world.gregs.voidps.cache.definition.encoder.ItemEncoder
import world.gregs.voidps.cache.definition.encoder.ModelEncoder
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Internal resources only. Lore books and their OSRS bank placeholders need a separate UI port. */
internal object ChambersSupplyAssets {
    private val loreBooks = (50886..50891).toSet() + (50893..50900)
    val sources = ((50853..50996).toSet() - loreBooks) + (51036..51042) + setOf(50800, 50801)

    fun run(sourcePath: Path, targetPath: Path, output: Path, install: Boolean, selection: Set<Int> = sources,
            name: String = "supplies") {
        require(selection == sources || selection == setOf(50799))
        require(name == if (selection == sources) "supplies" else "kindling")
        require(!Files.exists(output))
        require(sourcePath.toRealPath() != targetPath.toRealPath())
        require(!output.toAbsolutePath().normalize().startsWith(sourcePath.toRealPath()) &&
            !output.toAbsolutePath().normalize().startsWith(targetPath.toRealPath()))
        val assets = FileCache(sourcePath.toString(), writable = false).use { source ->
            FileCache(targetPath.toString(), writable = false).use { target ->
                val hashes = linkedMapOf<String, String>()
                val definitions = linkedMapOf<Int, ItemDefinition>()
                val pending = java.util.TreeSet(selection)
                while (pending.isNotEmpty()) {
                    val id = pending.pollFirst()
                    if (id in definitions) continue
                    require(definitions.size < 512) { "Supply item closure exceeded its limit" }
                    val bytes = requireNotNull(source.data(Index.ITEMS, id ushr 8, id and 255))
                    hashes["${Index.ITEMS}-${id ushr 8}-${id and 255}"] = hash(bytes)
                    val placeholders = mutableMapOf<Int, Int>()
                    val presentation = mutableMapOf<Int, Int>()
                    val item = OsrsItemConverter.decode(id, bytes, placeholders, presentation).also { item ->
                        require(placeholders.isEmpty() && presentation.isEmpty()) { "Unaudited supply link/offset $id" }
                        require(item.noteId < 0 && item.notedTemplateId < 0 && item.lendId < 0 && item.lendTemplateId < 0) {
                            "Supply $id has an unconverted item dependency"
                        }
                        require(item.primaryMaleModel < 0 && item.primaryFemaleModel < 0 && item.primaryMaleDialogueHead < 0 && item.primaryFemaleDialogueHead < 0) {
                            "Wearable item in supply selection $id"
                        }
                        require(item.originalTextureColours?.isNotEmpty() != true) { "Unaudited supply retexture $id" }
                    }
                    definitions[id] = item
                    item.stackIds?.forEachIndexed { slot, linked ->
                        if (item.stackAmounts!![slot] > 0) pending.add(linked)
                    }
                }
                val occupied = target.archiveIds(Index.ITEMS).flatMap { archive -> target.files(Index.ITEMS, archive).map { (archive shl 8) or it } }.toMutableSet()
                val itemIds = definitions.keys.sorted().associateWith { (30000..32766).first { it !in occupied }.also(occupied::add) }
                val modelIds = DeterministicIds.plan(definitions.values.map { it.modelId }.toSet(), target.archiveIds(Index.MODELS).toSet())
                val result = mutableListOf<InfernoAssetWriter.Asset>()
                for ((origin, id) in modelIds) {
                    val bytes = requireNotNull(source.data(Index.MODELS, origin))
                    hashes["${Index.MODELS}-$origin-0"] = hash(bytes)
                    val model = ModelDecoder.read(id, bytes)
                    require(model.faceTextures?.all { it == (-1).toShort() } != false && model.billboards.isNullOrEmpty() &&
                        model.particleEmitters.isNullOrEmpty() && model.particleEffectors.isNullOrEmpty()) { "Unaudited supply model $origin" }
                    val native = ModelEncoder.encode(model)
                    check(ModelEncoder.encode(ModelDecoder.read(id, native)).contentEquals(native))
                    result += InfernoAssetWriter.Asset(Index.MODELS, id, 0, native)
                }
                for ((origin, item) in definitions) {
                    item.id = itemIds.getValue(origin)
                    item.modelId = modelIds.getValue(item.modelId)
                    item.stackIds = item.stackIds?.mapIndexed { slot, linked ->
                        if (item.stackAmounts!![slot] > 0) itemIds.getValue(linked) else 0
                    }?.toIntArray()
                    item.exchangeable = false
                    val bytes = BufferWriter(1 shl 16).also { with(ItemEncoder()) { it.encode(item) } }.toArray()
                    val readback = ItemDefinition(item.id)
                    ItemDecoder().readLoop(readback, BufferReader(bytes))
                    check(readback == item)
                    result += InfernoAssetWriter.Asset(Index.ITEMS, item.id ushr 8, item.id and 255, bytes)
                }
                ZulrahActorPreview.validateFreshAssets(target, result)
                Files.createDirectory(output)
                result.forEach { Files.write(output.resolve("${it.index}-${it.archive}-${it.file}.bin"), it.bytes) }
                val bindings = buildJsonObject {
                    put("schemaVersion", 1)
                    put("items", JsonArray(itemIds.filterKeys { it in selection }.map { (origin, id) -> buildJsonObject {
                        put("source", origin); put("target", id); put("name", definitions.getValue(origin).name)
                    } }))
                    put("visualItemDependencies", JsonArray(itemIds.filterKeys { it !in selection }.map { (origin, id) -> buildJsonObject {
                        put("source", origin); put("target", id)
                    } }))
                }
                val json = Json { prettyPrint = true }
                Files.writeString(output.resolve("$name-bindings.json"), json.encodeToString(JsonObject.serializer(), bindings))
                Files.writeString(output.resolve("manifest.json"), json.encodeToString(JsonObject.serializer(), buildJsonObject {
                    put("scope", "chambers-internal-$name"); put("sourceCache", sourcePath.toString()); put("targetCache", targetPath.toString())
                    put("excludedLoreBooksAndPlaceholders", JsonArray(loreBooks.sorted().map(::JsonPrimitive)))
                    put("bindings", bindings)
                    put("sourceFiles", buildJsonObject { hashes.forEach { (address, digest) -> put(address, digest) } })
                    put("assets", JsonArray(result.map { asset -> buildJsonObject {
                        put("index", asset.index); put("archive", asset.archive); put("file", asset.file); put("sha256", hash(asset.bytes))
                    } }))
                    put("nativeReadbackVerified", true); put("renderingValidated", false)
                }))
                result
            }
        }
        if (install) {
            InfernoAssetWriter.write(targetPath, assets)
            FileCache(targetPath.toString(), writable = false).use { target ->
                assets.forEach { check(it.bytes.contentEquals(target.data(it.index, it.archive, it.file))) }
            }
        }
        println("Verified ${selection.size} Chambers $name items, ${assets.size} assets (installed=$install)")
    }

    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
