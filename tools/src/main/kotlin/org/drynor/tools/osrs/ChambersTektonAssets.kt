package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.buffer.write.Writer
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.*
import world.gregs.voidps.cache.definition.decoder.*
import world.gregs.voidps.cache.definition.encoder.AnimationEncoder
import world.gregs.voidps.cache.definition.encoder.ModelEncoder
import world.gregs.voidps.cache.definition.encoder.ObjectEncoder
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Complete visual closure required by the Tekton combat bridge, without modifying existing assets. */
internal object ChambersTektonAssets {
    private val sequences = setOf(27473, 27474, 27475, 27478, 27479, 27482, 27483, 27484,
        27487, 27488, 27492, 27493, 27494, 27495, 27506)
    private val scenery = setOf(129890, 130017, 130021)
    private val nativeEffects = setOf(659, 660)

    fun run(sourcePath: Path, targetPath: Path, output: Path, install: Boolean) {
        require(!Files.exists(output)) { "Refusing to replace stage $output" }
        val assets = FileCache(sourcePath.toString(), writable = false).use { source ->
            FileCache(targetPath.toString(), writable = false).use { target ->
                val verifiedNativeClosure = linkedMapOf<Triple<Int, Int, Int>, String>()
                for (effect in nativeEffects) verifyNativeEffect(source, target, effect, verifiedNativeClosure)
                val definitions = scenery.associateWith { id -> requireNotNull(source.data(Index.OBJECTS, id ushr 8, id and 255)) }
                val dependencies = definitions.mapValues { (_, bytes) -> OsrsObjectDependencies.parse(bytes) }
                check(dependencies.values.all { it.morphs.isEmpty() && it.textures.isEmpty() && it.sprites.isEmpty() && it.mapIcons.isEmpty() })
                val selected = sequences + dependencies.values.flatMap { it.animations.map { raw -> raw + 20_000 } }
                val sounds = selected.flatMap { sequence -> OsrsSequenceDependencies.parse(requireNotNull(source.data(Index.ANIMATIONS,
                    sequence ushr 7, sequence and 127))).sounds }.toSet() + dependencies.values.flatMap { it.sounds }
                for (sound in sounds) identical(source, target, Index.SYNTH_SOUNDS, sound, 0, verifiedNativeClosure)
                val animation = ZulrahAnimationAssets.plan(source, target, selected, verifiedSoundIds = sounds)
                val result = animation.assets.map { asset ->
                    if (asset.index != Index.ANIMATIONS) asset else {
                        val id = (asset.archive shl 7) or asset.file
                        val converted = AnimationDefinition(id)
                        AnimationDecoder().readLoop(converted, BufferReader(asset.bytes))
                        converted.sounds = converted.sounds?.map { row -> row?.map(ChambersOlmAssets::nativeSound)?.toIntArray() }?.toTypedArray()
                        val bytes = encode { with(AnimationEncoder()) { it.encode(converted) } }
                        val actual = AnimationDefinition(id)
                        AnimationDecoder().readLoop(actual, BufferReader(bytes))
                        check(actual.sounds.contentDeepEquals(converted.sounds))
                        asset.copy(bytes = bytes)
                    }
                }.toMutableList()
                val objects = ChambersOlmAssets.objectIds(scenery, target.archiveIds(Index.OBJECTS).flatMap { archive ->
                    target.files(Index.OBJECTS, archive).map { (archive shl 8) or it }
                }.toSet() + ChambersOlmAssets.reservedObjectIds())
                val models = DeterministicIds.plan(dependencies.values.flatMap { it.models.map { raw -> raw + 200_000 } }.toSet(),
                    target.archiveIds(Index.MODELS).toSet())
                val origins = models.entries.associate { (from, to) -> to to from }
                val variants = linkedMapOf<Pair<Int, Int>, Int>()
                val used = mutableSetOf<Int>()
                var nextModel = maxOf(target.lastArchiveId(Index.MODELS), models.values.max()) + 1
                for ((from, sourceBytes) in definitions) {
                    val id = objects.getValue(from)
                    val definition = OsrsObjectConverter.convert(id, sourceBytes, models, animation.sequenceMap, objects, verifiedSoundIds = sounds)
                    definition.modelIds?.forEachIndexed { row, entries ->
                        val shape = requireNotNull(definition.modelTypes)[row].toInt()
                        entries.forEachIndexed { slot, native ->
                            val origin = origins.getValue(native)
                            val offset = (if (shape == 22) -4 else 1) - slot
                            entries[slot] = variants.getOrPut(origin to offset) {
                                if (used.add(origin)) models.getValue(origin) else nextModel++
                            }
                        }
                    }
                    val bytes = encode { with(ObjectEncoder()) { it.encode(definition) } }
                    val actual = ObjectDefinition(id)
                    ObjectDecoder().readLoop(actual, BufferReader(bytes))
                    check(encode { with(ObjectEncoder()) { it.encode(actual) } }.contentEquals(bytes))
                    result += InfernoAssetWriter.Asset(Index.OBJECTS, id ushr 8, id and 255, bytes)
                }
                for ((variant, id) in variants) {
                    val (origin, offset) = variant
                    val raw = requireNotNull(source.data(Index.MODELS, origin))
                    val mesh = if (raw.size == 18 && raw.all { it == 0.toByte() }) {
                        ModelDecoder.read(1077, requireNotNull(target.data(Index.MODELS, 1077))).also {
                            check(it.vertexCount == 0 && it.faceCount == 0)
                        }.copy(id = id)
                    } else ModelDecoder.read(id, raw)
                    check(mesh.faceTextures?.all { it == (-1).toShort() } != false) { "Unaudited Tekton material $origin" }
                    check(mesh.billboards.isNullOrEmpty() && mesh.particleEmitters.isNullOrEmpty() && mesh.particleEffectors.isNullOrEmpty())
                    val translated = if (mesh.vertexCount == 0) mesh else mesh.copy(
                        version = maxOf(mesh.version, ModelDecoder.UPSCALE_BELOW_VERSION), newFormat = true,
                        footerFlags = mesh.footerFlags or ModelDecoder.FLAG_VERSION,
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
                val bindings = buildJsonObject {
                    put("schemaVersion", 1)
                    put("npcs", mappings((27540..27545).associateWith { it }))
                    put("animations", mappings(animation.sequenceMap)); put("effects", mappings(nativeEffects.associateWith { it }))
                    put("objects", mappings(objects))
                }
                Files.writeString(output.resolve("tekton-bindings.json"), Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), bindings))
                Files.writeString(output.resolve("manifest.json"), Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), buildJsonObject {
                    put("scope", "tekton-combat-visual-closure"); put("sourceCache", sourcePath.toString()); put("targetCache", targetPath.toString())
                    put("bindings", bindings); put("animations", animation.report)
                    put("sourceObjectHashes", buildJsonObject { definitions.forEach { (id, bytes) -> put(id.toString(), hash(bytes)) } })
                    put("reusedNativeClosure", JsonArray(verifiedNativeClosure.map { (address, sha) -> buildJsonObject {
                        put("index", address.first); put("archive", address.second); put("file", address.third); put("sha256", sha)
                    } }))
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
                for (asset in assets) check(asset.bytes.contentEquals(target.data(asset.index, asset.archive, asset.file)))
            }
        }
        println("Verified ${assets.size} Tekton combat visual assets (installed=$install)")
    }

    private fun verifyNativeEffect(source: Cache, target: Cache, id: Int, verified: MutableMap<Triple<Int, Int, Int>, String>) {
        val bytes = identical(source, target, Index.SPOTANIMS, id ushr 8, id and 255, verified)
        val effect = SpotAnimDefinition(id)
        SpotAnimDecoder().readLoop(effect, BufferReader(bytes))
        val modelBytes = identical(source, target, Index.MODELS, effect.modelId, 0, verified)
        val model = ModelDecoder.read(effect.modelId, modelBytes)
        check(model.billboards.isNullOrEmpty() && model.particleEmitters.isNullOrEmpty() && model.particleEffectors.isNullOrEmpty())
        val sourceMaterials = MaterialDecoder().load(source)
        val targetMaterials = MaterialDecoder().load(target)
        val seen = mutableSetOf<Int>()
        fun material(id: Int) {
            if (!seen.add(id)) return
            check(sourceMaterials[id].defined && sourceMaterials[id] == targetMaterials[id]) { "Different effect material $id" }
            val graph = TextureDefinition(id)
            TextureDecoder().readLoop(graph, BufferReader(identical(source, target, Index.TEXTURES, id, 0, verified)))
            for (operation in graph.operations) for (record in operation.opcodes) if (record.opcode == 0) {
                if (operation.type == 36) material(requireNotNull(record.value))
                if (operation.type in setOf(18, 39)) identical(source, target, Index.GRAPHICS, requireNotNull(record.value), 0, verified)
            }
        }
        model.faceTextures?.filter { it >= 0 }?.distinct()?.forEach { material(it.toInt()) }
        if (effect.animationId >= 0) {
            val animationBytes = identical(source, target, Index.ANIMATIONS, effect.animationId ushr 7, effect.animationId and 127, verified)
            val animation = AnimationDefinition(effect.animationId)
            AnimationDecoder().readLoop(animation, BufferReader(animationBytes))
            for (packed in (animation.frames ?: intArrayOf()).toSet() + (animation.expressionFrames ?: intArrayOf()).toSet()) {
                val frameBytes = identical(source, target, Index.ANIMATION_FRAMES, packed ushr 16, packed and 65535, verified)
                val frame = AnimationFrameDefinition(packed)
                AnimationFrameDecoder().readLoop(frame, BufferReader(frameBytes))
                identical(source, target, Index.ANIMATION_SKELETONS, frame.baseId, 0, verified)
            }
            for (sound in animation.sounds.orEmpty().filterNotNull().flatMap { it.toList() }.filter { it != 0 })
                identical(source, target, Index.SYNTH_SOUNDS, sound ushr 8, 0, verified)
        }
    }

    private fun identical(source: Cache, target: Cache, index: Int, archive: Int, file: Int,
                          verified: MutableMap<Triple<Int, Int, Int>, String>): ByteArray {
        val bytes = requireNotNull(source.data(index, archive, file)) { "Missing donor $index/$archive/$file" }
        check(bytes.contentEquals(target.data(index, archive, file))) { "Different native dependency $index/$archive/$file" }
        verified[Triple(index, archive, file)] = hash(bytes)
        return bytes
    }
    private fun mappings(values: Map<Int, Int>) = JsonArray(values.toSortedMap().map { (source, target) ->
        buildJsonObject { put("source", source); put("target", target) }
    })
    private fun encode(block: (Writer) -> Unit) = BufferWriter(1 shl 20).also(block).toArray()
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
