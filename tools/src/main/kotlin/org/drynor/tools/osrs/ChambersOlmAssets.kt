package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.buffer.write.Writer
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.AnimationDefinition
import world.gregs.voidps.cache.definition.data.ObjectDefinition
import world.gregs.voidps.cache.definition.decoder.AnimationDecoder
import world.gregs.voidps.cache.definition.decoder.ModelDecoder
import world.gregs.voidps.cache.definition.decoder.ObjectDecoder
import world.gregs.voidps.cache.definition.encoder.AnimationEncoder
import world.gregs.voidps.cache.definition.encoder.ModelEncoder
import world.gregs.voidps.cache.definition.encoder.ObjectEncoder
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Olm is animated scenery with separate invisible NPC combat targets in the donor. */
internal object ChambersOlmAssets {
    private val dynamicObjects = setOf(129880, 129881, 129883, 129884, 129886, 129887)
    private val dormantObjects = setOf(129882, 129885, 129888)

    fun run(sourcePath: Path, targetPath: Path, output: Path, install: Boolean) {
        require(!Files.exists(output)) { "Refusing to replace an existing stage: $output" }
        val assets = FileCache(sourcePath.toString(), writable = false).use { source ->
            FileCache(targetPath.toString(), writable = false).use { target ->
                val sourceDefinitions = dynamicObjects.associateWith { id ->
                    requireNotNull(source.data(Index.OBJECTS, id ushr 8, id and 255))
                }
                val dependencies = sourceDefinitions.mapValues { (_, bytes) -> OsrsObjectDependencies.parse(bytes) }
                check(dependencies.values.all { it.morphs.isEmpty() && it.textures.isEmpty() &&
                    it.sounds.isEmpty() && it.sprites.isEmpty() && it.mapIcons.isEmpty() })
                val objects = objectIds(dynamicObjects, target.archiveIds(Index.OBJECTS).flatMap { archive ->
                    target.files(Index.OBJECTS, archive).map { (archive shl 8) or it }
                }.toSet() + reservedObjectIds()) + dormantObjects.associateWith { it }
                for (id in dormantObjects) {
                    val bytes = requireNotNull(target.data(Index.OBJECTS, id ushr 8, id and 255))
                    val actual = ObjectDefinition(id)
                    ObjectDecoder().readLoop(actual, BufferReader(bytes))
                    check(actual.name == OsrsObjectDependencies.parse(requireNotNull(source.data(Index.OBJECTS,
                        id ushr 8, id and 255))).name) { "Unexpected dormant Olm object $id" }
                }
                // Includes the head's directional transitions and final-phase empowered animations.
                val sequences = (27334..27383).filter { source.data(Index.ANIMATIONS, it ushr 7, it and 127) != null }.toSet()
                check(dependencies.values.flatMap { it.animations.map { raw -> raw + 20_000 } }.all { it in sequences })
                val verifiedSounds = sequences.flatMap { id ->
                    OsrsSequenceDependencies.parse(requireNotNull(source.data(Index.ANIMATIONS, id ushr 7, id and 127))).sounds
                }.toSet()
                for (sound in verifiedSounds) check(requireNotNull(source.data(Index.SYNTH_SOUNDS, sound, 0))
                    .contentEquals(target.data(Index.SYNTH_SOUNDS, sound, 0))) { "Different Olm sound $sound" }
                val animation = ZulrahAnimationAssets.plan(source, target, sequences, verifiedSoundIds = verifiedSounds)
                val result = animation.assets.map { asset ->
                    if (asset.index != Index.ANIMATIONS) asset else {
                        val id = (asset.archive shl 7) or asset.file
                        val definition = AnimationDefinition(id)
                        AnimationDecoder().readLoop(definition, BufferReader(asset.bytes))
                        definition.sounds = definition.sounds?.map { row -> row?.map(::nativeSound)?.toIntArray() }?.toTypedArray()
                        val bytes = encode { with(AnimationEncoder()) { it.encode(definition) } }
                        val actual = AnimationDefinition(id)
                        AnimationDecoder().readLoop(actual, BufferReader(bytes))
                        check(actual.sounds.contentDeepEquals(definition.sounds))
                        asset.copy(bytes = bytes)
                    }
                }.toMutableList()
                val models = DeterministicIds.plan(dependencies.values.flatMap { it.models.map { raw -> raw + 200_000 } }.toSet(),
                    target.archiveIds(Index.MODELS).toSet())
                val origins = models.entries.associate { (origin, id) -> id to origin }
                val variants = linkedMapOf<Pair<Int, Int>, Int>()
                val used = mutableSetOf<Int>()
                var nextModel = maxOf(target.lastArchiveId(Index.MODELS), models.values.max()) + 1
                for ((origin, bytes) in sourceDefinitions) {
                    val id = objects.getValue(origin)
                    val definition = OsrsObjectConverter.convert(id, bytes, models, animation.sequenceMap, objects)
                    definition.modelIds?.forEachIndexed { row, entries ->
                        val shape = requireNotNull(definition.modelTypes)[row].toInt()
                        entries.forEachIndexed { slot, native ->
                            val sourceModel = origins.getValue(native)
                            // Gielenor ObjectConfig applies this after model upscaling, per model slot.
                            val offset = modelYOffset(origin, shape, slot)
                            entries[slot] = variants.getOrPut(sourceModel to offset) {
                                if (used.add(sourceModel)) models.getValue(sourceModel) else nextModel++
                            }
                        }
                    }
                    val converted = encode { with(ObjectEncoder()) { it.encode(definition) } }
                    val actual = ObjectDefinition(id)
                    ObjectDecoder().readLoop(actual, BufferReader(converted))
                    check(actual.modelIds.contentDeepEquals(definition.modelIds) && actual.singleAnimation == definition.singleAnimation)
                    check(encode { with(ObjectEncoder()) { it.encode(actual) } }.contentEquals(converted))
                    result += InfernoAssetWriter.Asset(Index.OBJECTS, id ushr 8, id and 255, converted)
                }
                for ((variant, id) in variants) {
                    val (origin, offset) = variant
                    val mesh = ModelDecoder.read(id, requireNotNull(source.data(Index.MODELS, origin)))
                    check(mesh.faceTextures?.all { it == (-1).toShort() } != false)
                    check(mesh.billboards.isNullOrEmpty() && mesh.particleEmitters.isNullOrEmpty() && mesh.particleEffectors.isNullOrEmpty())
                    val translated = mesh.copy(version = maxOf(mesh.version, ModelDecoder.UPSCALE_BELOW_VERSION),
                        newFormat = true, footerFlags = mesh.footerFlags or ModelDecoder.FLAG_VERSION,
                        vertexY = IntArray(mesh.vertexCount) { mesh.vertexY[it] + offset }, vertexFlags = null)
                    val bytes = ModelEncoder.encode(translated)
                    val actual = ModelDecoder.read(id, bytes)
                    check(actual.vertexX.contentEquals(mesh.vertexX) && actual.vertexY.contentEquals(translated.vertexY) && actual.vertexZ.contentEquals(mesh.vertexZ))
                    check(ModelEncoder.encode(actual).contentEquals(bytes))
                    result += InfernoAssetWriter.Asset(Index.MODELS, id, 0, bytes)
                }
                ZulrahActorPreview.validateFreshAssets(target, result)
                Files.createDirectory(output)
                for (asset in result) Files.write(output.resolve("${asset.index}-${asset.archive}-${asset.file}.bin"), asset.bytes)
                Files.writeString(output.resolve("object-ids.txt"), objects.toSortedMap().entries.joinToString("\n") { "${it.key}=${it.value}" })
                Files.writeString(output.resolve("animation-ids.txt"), animation.sequenceMap.toSortedMap().entries.joinToString("\n") { "${it.key}=${it.value}" })
                Files.writeString(output.resolve("manifest.json"), Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), buildJsonObject {
                    put("scope", "great-olm-scenery-and-sequences")
                    put("sourceCache", sourcePath.toString()); put("targetCache", targetPath.toString())
                    put("objects", mappings(objects)); put("animations", animation.report)
                    put("sourceObjectHashes", buildJsonObject { sourceDefinitions.forEach { (id, bytes) -> put(id.toString(), hash(bytes)) } })
                    put("verifiedNativeSounds", JsonArray(verifiedSounds.sorted().map(::JsonPrimitive)))
                    put("assets", JsonArray(result.map { buildJsonObject {
                        put("index", it.index); put("archive", it.archive); put("file", it.file); put("sha256", hash(it.bytes))
                    } }))
                    put("combatEffectsIncluded", false)
                    put("nativeReadbackVerified", true)
                }))
                result
            }
        }
        if (install) {
            InfernoAssetWriter.write(targetPath, assets)
            FileCache(targetPath.toString(), writable = false).use { target ->
                for (asset in assets) check(asset.bytes.contentEquals(target.data(asset.index, asset.archive, asset.file)))
            }
        }
        println("Verified ${assets.size} Great Olm scenery/animation assets (installed=$install)")
    }

    internal fun objectIds(sources: Set<Int>, occupied: Set<Int>): Map<Int, Int> {
        require(sources.all { it in 0..131071 })
        val available = (99999 downTo 0).filter { it !in occupied && it !in sources }.iterator()
        return sources.sorted().associateWith { source ->
            if (source !in occupied) source else {
                check(available.hasNext()) { "No free native object IDs within the 17-bit packed map limit" }
                available.next()
            }
        }
    }

    internal fun reservedObjectIds(): Set<Int> {
        val path = Path.of("../drynor-client-v2/src/main/resources/zeah/object-model-offset-audit.json")
        require(Files.isRegularFile(path)) { "The installed client's Zeah object allocation manifest is required" }
        val report = Json.parseToJsonElement(Files.readString(path)).jsonObject
        return report.getValue("selectedMappings").jsonArray.map {
            it.jsonObject.getValue("plannedTargetId").jsonPrimitive.int
        }.toSet()
    }

    internal fun modelYOffset(sourceObject: Int, shape: Int, slot: Int): Int {
        require(sourceObject in 129880..129888 && slot >= 0)
        // ObjectConfig translates each joined mesh by -slot, then applies the generic
        // OSRS shape offset and the additional -2 correction for Olm scenery.
        return (if (shape == 22) -4 else 1) - slot - 2
    }

    internal fun nativeSound(packed: Int): Int {
        require(packed and 128 == 0) { "Unexpected OSRS sound flag" }
        return (packed and -256) or (((packed ushr 4) and 7) shl 5) or (packed and 15)
    }
    private fun mappings(values: Map<Int, Int>) = JsonArray(values.toSortedMap().map { (source, target) ->
        buildJsonObject { put("source", source); put("target", target) }
    })
    private fun encode(block: (Writer) -> Unit) = BufferWriter(1 shl 20).also(block).toArray()
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
