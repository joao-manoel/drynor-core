package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.read.Reader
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
import world.gregs.voidps.cache.source.ArchiveMetadata
import world.gregs.voidps.cache.source.codec.SourceArchive
import world.gregs.voidps.cache.source.codec.SourceCodecs
import world.gregs.voidps.cache.source.IndexNames
import world.gregs.voidps.cache.store.ArchiveGroup

/** Reuses installed Drynor equipment and native supplies; imports only missing reward objects and notes. */
internal object ChambersRewardAssets {
    val additions = setOf(51034, 51079, 51047, 51027, 51046, 52386, 50851)
    val gear = setOf(51000, 51012, 51015, 51018, 51021, 51024, 51003, 51043, 50997)
    val commons = setOf(560, 9075, 4698, 565, 566, 892, 11212, 11230, 3050, 208, 210, 212, 214, 3052,
        216, 2486, 218, 220, 443, 454, 445, 448, 450, 452, 1624, 1622, 1620, 1618, 7937, 8781, 8783,
        246, 12539, 21623, 23352, 23400, 23610, 23531, 23192, 14484)
    private val nativeRead = ItemDecoder::class.java.getDeclaredMethod("read", ItemDefinition::class.java,
        Int::class.javaPrimitiveType, Reader::class.java).also { it.isAccessible = true }

    internal fun donorNative(id: Int, bytes: ByteArray): ItemDefinition {
        val item = ItemDefinition(id)
        val reader = BufferReader(bytes)
        val decoder = ItemDecoder()
        while (true) {
            val opcode = reader.readUnsignedByte()
            if (opcode == 0) { require(reader.remaining == 0); return item }
            // Gielenor native items use one ushort cursor per ground/inventory option. 727 uses two indexed cursors.
            if (opcode in 142..146) {
                val cursor = reader.readUnsignedShort()
                if (item.primaryCursorOpcode < 0) { item.primaryCursorOpcode = opcode - 142; item.primaryCursor = cursor }
                else { require(item.secondaryCursorOpcode < 0); item.secondaryCursorOpcode = opcode - 142; item.secondaryCursor = cursor }
            } else if (opcode in 150..154) {
                val cursor = reader.readUnsignedShort()
                if (item.primaryInterfaceCursorOpcode < 0) { item.primaryInterfaceCursorOpcode = opcode - 150; item.primaryInterfaceCursor = cursor }
                else { require(item.secondaryInterfaceCursorOpcode < 0); item.secondaryInterfaceCursorOpcode = opcode - 150; item.secondaryInterfaceCursor = cursor }
            } else if (opcode == 44 || opcode == 45) { require(reader.readUnsignedShort() == 0) { "Nonzero donor item mask $id/$opcode" } } else nativeRead.invoke(decoder, item, opcode, reader)
        }
    }
    fun run(sourcePath: Path, targetPath: Path, gearReport: Path?, output: Path, install: Boolean, normalOnly: Boolean = false) {
        val additions = if (normalOnly) setOf(43421, 43573, 50899) else this.additions
        val commons = if (normalOnly) emptySet() else this.commons
        val gear = if (normalOnly) emptySet() else this.gear
        require(!Files.exists(output) && sourcePath.toRealPath() != targetPath.toRealPath())
        require(!output.toAbsolutePath().normalize().startsWith(sourcePath.toRealPath()) && !output.toAbsolutePath().normalize().startsWith(targetPath.toRealPath()))
        val root = if (normalOnly) Json.parseToJsonElement("""{"ids":{"items":{}},"expectedItems":[]}""").jsonObject
            else Json.parseToJsonElement(Files.readString(requireNotNull(gearReport))).jsonObject
        val gearIds = root.getValue("ids").jsonObject.getValue("items").jsonObject.map { it.key.toInt() to it.value.jsonPrimitive.int }.toMap()
        val hashes = linkedMapOf<String, String>()
        if (gearReport != null) hashes["equipment-report"] = hash(Files.readAllBytes(gearReport))
        hashes["reward-source"] = hash(Files.readAllBytes(sourcePath.toRealPath().parent.parent.resolve("src/com/rs/game/player/content/raids/cox/ChambersRewards.java")))
        val reused = linkedMapOf<String, String>()
        val pruned = linkedMapOf<Int, Map<Int, Int>>()
        val names = linkedMapOf<Int, String>()
        val mappings = linkedMapOf<Int, Int>()
        val all = FileCache(sourcePath.toString(), writable = false).use { source -> FileCache(targetPath.toString(), writable = false).use { target ->
            fun raw(index: Int, archive: Int, file: Int = 0) = requireNotNull(source.data(index, archive, file)).also { hashes["$index-$archive-$file"] = hash(it) }
            fun pin(index: Int, archive: Int, file: Int = 0) = requireNotNull(target.data(index, archive, file)).also { reused["$index-$archive-$file"] = hash(it) }
            fun actual(id: Int) = ItemDefinition(id).also { ItemDecoder().readLoop(it, BufferReader(pin(Index.ITEMS, id ushr 8, id and 255))) }
            fun models(item: ItemDefinition) = listOf(item.modelId, item.primaryMaleModel, item.secondaryMaleModel, item.tertiaryMaleModel,
                item.primaryFemaleModel, item.secondaryFemaleModel, item.tertiaryFemaleModel, item.primaryMaleDialogueHead,
                item.secondaryMaleDialogueHead, item.primaryFemaleDialogueHead, item.secondaryFemaleDialogueHead).filter { it > 0 }.toSet()
            val pendingNative = java.util.TreeSet(commons)
            val checkedNative = mutableSetOf<Int>()
            while (pendingNative.isNotEmpty()) {
                val id = pendingNative.pollFirst()
                if (!checkedNative.add(id)) continue
                require(checkedNative.size < 512)
                val current = actual(id)
                // Linked native notes/templates retain Drynor's existing presentation and customization.
                val expected = if (id in commons) donorNative(id, raw(Index.ITEMS, id ushr 8, id and 255)) else current.copy()
                if (id == 14484) {
                    // Existing Drynor female model/secondary attachment and removed equipment-script param are intentional.
                    expected.secondaryMaleModel = current.secondaryMaleModel
                    expected.primaryFemaleModel = current.primaryFemaleModel
                    expected.secondaryFemaleModel = current.secondaryFemaleModel
                    expected.params = expected.params?.filterKeys { it != 644 }
                }
                if (id == 11230) {
                    expected.femaleWieldX = current.femaleWieldX; expected.femaleWieldY = current.femaleWieldY; expected.femaleWieldZ = current.femaleWieldZ
                }
                require(expected == current.copy()) { "Unreviewed Drynor reward definition difference: $id (${expected.name})" }
                for (model in models(current)) {
                    val bytes = pin(Index.MODELS, model)
                    // Rewards use the existing native item, including its Drynor model adaptations.
                    raw(Index.MODELS, model)
                    ModelDecoder.read(model, bytes)
                }
                pendingNative.addAll((listOf(current.noteId, current.notedTemplateId, current.lendId, current.lendTemplateId) +
                    current.stackIds?.filterIndexed { slot, _ -> current.stackAmounts!![slot] > 0 }.orEmpty()).filter { it >= 0 && it !in checkedNative })
                if (id in commons) {
                    mappings[id] = id
                    names[id] = if (current.notedTemplateId >= 0) actual(current.noteId).name else current.name
                }
            }
            val expectedGear = root.getValue("expectedItems").jsonArray.associateBy { it.jsonObject.getValue("source").jsonPrimitive.int }
            for (id in gear) {
                val targetId = gearIds.getValue(id)
                val definition = actual(targetId)
                val sourceDefinition = OsrsItemConverter.decode(id, raw(Index.ITEMS, id ushr 8, id and 255), mutableMapOf(), mutableMapOf())
                val entry = expectedGear.getValue(id).jsonObject
                require(definition.name == entry.getValue("name").jsonPrimitive.content && definition.wearPos == entry.getValue("wearPos").jsonPrimitive.int)
                require(sourceDefinition.name == definition.name)
                models(definition).forEach { ModelDecoder.read(it, pin(Index.MODELS, it)) }
                mappings[id] = targetId; names[id] = definition.name
            }
            val definitions = linkedMapOf<Int, ItemDefinition>()
            val pending = java.util.TreeSet(additions)
            while (pending.isNotEmpty()) {
                val id = pending.pollFirst()
                if (id in definitions) continue
                require(definitions.size < 64)
                val links = mutableMapOf<Int, Int>()
                val presentation = mutableMapOf<Int, Int>()
                val definition = OsrsItemConverter.decode(id, raw(Index.ITEMS, id ushr 8, id and 255), links, presentation)
                if (normalOnly && id in additions) require(definition.name == mapOf(43421 to "Saltpetre", 43573 to "Dynamite", 50899 to "Dark journal").getValue(id))
                require(presentation.isEmpty() && definition.primaryMaleModel < 0 && definition.primaryFemaleModel < 0 && (definition.originalTextureColours?.isEmpty() != false))
                if (links.isNotEmpty()) { require(links.keys.all { it in setOf(148, 149) }); pruned[id] = links }
                definitions[id] = definition
                pending.addAll((listOf(definition.noteId, definition.notedTemplateId) + definition.stackIds?.filterIndexed { slot, _ -> definition.stackAmounts!![slot] > 0 }.orEmpty()).filter { it >= 0 && it !in definitions })
            }
            val occupied = target.archiveIds(Index.ITEMS).flatMap { a -> target.files(Index.ITEMS, a).map { (a shl 8) or it } }.toMutableSet()
            val itemIds = definitions.keys.sorted().associateWith { (30000..32766).first { it !in occupied }.also(occupied::add) }
            val modelIds = DeterministicIds.plan(definitions.values.flatMap(::models).toSet(), target.archiveIds(Index.MODELS).toSet())
            val assets = mutableListOf<InfernoAssetWriter.Asset>()
            for ((origin, id) in modelIds) {
                val mesh = ModelDecoder.read(id, raw(Index.MODELS, origin))
                require(mesh.faceTextures?.all { it == (-1).toShort() } != false && mesh.particleEmitters.isNullOrEmpty() && mesh.particleEffectors.isNullOrEmpty() && mesh.billboards.isNullOrEmpty())
                val bytes = ModelEncoder.encode(mesh)
                check(ModelEncoder.encode(ModelDecoder.read(id, bytes)).contentEquals(bytes))
                assets += InfernoAssetWriter.Asset(Index.MODELS, id, 0, bytes)
            }
            for ((origin, definition) in definitions) {
                definition.id = itemIds.getValue(origin)
                if (definition.modelId > 0) definition.modelId = modelIds.getValue(definition.modelId)
                definition.noteId = if (definition.noteId < 0) -1 else itemIds.getValue(definition.noteId)
                definition.notedTemplateId = if (definition.notedTemplateId < 0) -1 else itemIds.getValue(definition.notedTemplateId)
                definition.stackIds = definition.stackIds?.mapIndexed { slot, id -> if (definition.stackAmounts!![slot] > 0) itemIds.getValue(id) else 0 }?.toIntArray()
                val bytes = BufferWriter(1 shl 16).also { with(ItemEncoder()) { it.encode(definition) } }.toArray()
                val decoded = ItemDefinition(definition.id)
                ItemDecoder().readLoop(decoded, BufferReader(bytes)); check(decoded == definition)
                assets += InfernoAssetWriter.Asset(Index.ITEMS, definition.id ushr 8, definition.id and 255, bytes)
                if (origin in additions) {
                    mappings[origin] = if (normalOnly && origin in setOf(43421, 43573)) definition.noteId else definition.id
                    names[origin] = definition.name
                }
            }
            ZulrahActorPreview.validateFreshAssets(target, assets)
            Files.createDirectory(output)
            assets.forEach { Files.write(output.resolve("${it.index}-${it.archive}-${it.file}.bin"), it.bytes) }
            if (normalOnly) for ((key, group) in assets.groupBy { it.index to it.archive }) {
                val (index, archive) = key
                val codec = SourceCodecs.codec(index)
                val directory = output.resolve("source").resolve(IndexNames.name(index))
                val ordered = group.sortedBy { it.file }
                val ids = ordered.map { it.file }.toIntArray()
                val files = ordered.map { it.bytes }
                val unpacked = codec.unpack(directory, SourceArchive(index, archive, null, ids, ArchiveGroup.join(files), files, emptyList(), ArchiveMetadata()))
                require(unpacked.pristine.isEmpty()) { "Normal reward source requires pristine sidecars" }
                for (file in unpacked.files) { val path = directory.resolve(file.path); Files.createDirectories(path.parent); Files.write(path, file.bytes) }
                val packed = codec.pack(directory, archive, ArchiveMetadata())
                val check = ArchiveGroup.split(packed.group, packed.fileIds).files
                require(packed.fileIds.contentEquals(ids) && check.zip(files).all { (a,b) -> a.contentEquals(b) })
            }
            val json = Json { prettyPrint = true }
            val bindings = buildJsonObject { put("schemaVersion", 1); put("items", buildJsonArray { mappings.forEach { (source, target) -> add(buildJsonObject {
                put("source", source); put("target", target); put("name", names.getValue(source))
            }) } }) }
            Files.writeString(output.resolve("rewards-bindings.json"), json.encodeToString(JsonObject.serializer(), bindings))
            Files.writeString(output.resolve("manifest.json"), json.encodeToString(JsonObject.serializer(), buildJsonObject {
                put("scope", if (normalOnly) "chambers-normal-reward-additions" else "chambers-rewards"); put("bindings", bindings)
                if (normalOnly) put("sourceGitBaseline", "6a12222faabd02fd23a8453b5ce62b6eeb9e8ebb")
                put("sourceFiles", buildJsonObject { hashes.forEach { (address, sha) -> put(address, sha) } })
                put("reusedFiles", buildJsonObject { reused.forEach { (address, sha) -> put(address, sha) } })
                put("preservedDrynorAdaptations", "14484 female/secondary models and removed param644;11230 female wield offsets;linked native item definitions preserved and pinned without donor replacement")
                put("prunedPlaceholders", buildJsonObject { pruned.forEach { (id, values) -> put(id.toString(), buildJsonObject { values.forEach { (op, value) -> put(op.toString(), value) } }) } })
                put("assets", buildJsonArray { assets.forEach { add(buildJsonObject { put("index", it.index); put("archive", it.archive); put("file", it.file); put("sha256", hash(it.bytes)) }) } })
                put("nativeReadbackVerified", true); put("clientValidated", false)
            }))
            assets
        } }
        if (install) {
            InfernoAssetWriter.write(targetPath, all)
            FileCache(targetPath.toString(), writable = false).use { target -> all.forEach { check(it.bytes.contentEquals(target.data(it.index, it.archive, it.file))) } }
        }
        println("Verified ${mappings.size} Chambers reward roots and ${all.size} new assets (installed=$install)")
    }
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
