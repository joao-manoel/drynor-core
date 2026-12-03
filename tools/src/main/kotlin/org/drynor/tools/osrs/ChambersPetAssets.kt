package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.buffer.write.Writer
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.Config
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.*
import world.gregs.voidps.cache.definition.decoder.*
import world.gregs.voidps.cache.definition.encoder.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Complete donor dust appearance set. CustomNPCs client overrides are baked into private assets. */
internal object ChambersPetAssets {
    val forms = setOf(27520, 28196, 28197, 28202, 28203, 28199, 28200, 28205, 21220, 21221, 21222)
    private val custom = mapOf(21220 to "Twisted olmlet", 21221 to "Elder olmlet", 21222 to "Ancestral olmlet")
    private val texturedColours = intArrayOf(-32661, 20411, 24, 12, 33, 15296)
    private val recolourFrom = intArrayOf(-32655, -31645, -32678, 18370, 13248, -32647, -32715, -32690)
    private val elderColours = intArrayOf(5, 4, 5, 5, 5, 7, 8, 10)
    private val ancestralColours = intArrayOf(-22518, -22520, -22522, -22524, -22522, -22520, -22518, -22515)

    fun run(sourcePath: Path, targetPath: Path, output: Path, install: Boolean) {
        require(!Files.exists(output) && sourcePath.toRealPath() != targetPath.toRealPath())
        require(!output.toAbsolutePath().normalize().startsWith(sourcePath.toRealPath()) && !output.toAbsolutePath().normalize().startsWith(targetPath.toRealPath()))
        val sources = linkedMapOf<String, String>()
        val reused = linkedMapOf<Triple<Int, Int, Int>, String>()
        val root = sourcePath.toRealPath().parent.parent
        val client = root.parent.resolve("gielenor-client/src")
        for (path in listOf(root.resolve("src/com/rs/game/player/content/pet/Pets.java"),
            root.resolve("src/com/rs/game/npc/others/Pet.java"), root.resolve("src/com/rs/game/player/content/custom/CustomNPCs.java"),
            root.resolve("src/com/rs/net/decoders/handlers/NPCHandler.java"), client.resolve("CustomNPCs.java"),
            client.resolve("NPCConfig.java"), client.resolve("Model.java"), client.resolve("TextureLoader.java"), client.resolve("TextureData.java")))
            sources[path.toString()] = hash(Files.readAllBytes(path))
        val assets = FileCache(sourcePath.toString(), writable = false).use { source -> FileCache(targetPath.toString(), writable = false).use { target ->
            val beforeSource = InfernoDependencyPlan.snapshot(source)
            val beforeTarget = InfernoDependencyPlan.snapshot(target)
            fun raw(index: Int, archive: Int, file: Int = 0) = requireNotNull(source.data(index, archive, file)) { "Missing donor $index/$archive/$file" }
                .also { sources["$index-$archive-$file"] = hash(it) }
            val definitions = (forms - custom.keys).sorted().associateWith { raw(Index.NPCS, it ushr 7, it and 127) }
            val deps = definitions.mapValues { OsrsNpcDependencies.parse(it.value) }
            require(deps.values.all { it.morphs.isEmpty() && it.headIcons.isEmpty() && it.textures.isEmpty() })
            val models = DeterministicIds.plan(deps.values.flatMap { it.models.map { raw -> raw + 200000 } }.toSet(), target.archiveIds(Index.MODELS).toSet())
            val sequences = deps.values.flatMap { it.animations.map { raw -> raw + 20000 } }.toSet() + setOf(27453, 27490, 27486)
            val sounds = sequences.flatMap { OsrsSequenceDependencies.parse(raw(Index.ANIMATIONS, it ushr 7, it and 127)).sounds }.toSet()
            for (sound in sounds) {
                val bytes = raw(Index.SYNTH_SOUNDS, sound)
                require(bytes.contentEquals(target.data(Index.SYNTH_SOUNDS, sound))) { "Divergent pet sound $sound" }
                reused[Triple(Index.SYNTH_SOUNDS, sound, 0)] = hash(bytes)
            }
            val animation = ZulrahAnimationAssets.plan(source, target, sequences, sceneOnlySequences = sequences, verifiedSoundIds = sounds)
            val result = animation.assets.map { asset ->
                if (asset.index != Index.ANIMATIONS) asset else {
                    val sequence = AnimationDefinition((asset.archive shl 7) or asset.file)
                    AnimationDecoder().readLoop(sequence, BufferReader(asset.bytes))
                    sequence.sounds = sequence.sounds?.map { row -> row?.map { packed ->
                        require(packed and 128 == 0)
                        (packed and -256) or (((packed ushr 4) and 7) shl 5) or (packed and 15)
                    }?.toIntArray() }?.toTypedArray()
                    val bytes = encode { with(AnimationEncoder()) { it.encode(sequence) } }
                    val checked = AnimationDefinition(sequence.id).also { AnimationDecoder().readLoop(it, BufferReader(bytes)) }
                    check(checked.sounds.contentDeepEquals(sequence.sounds))
                    asset.copy(bytes = bytes)
                }
            }.toMutableList()
            for ((origin, id) in models) {
                raw(Index.MODELS, origin)
                val mesh = ChambersEncounterAssets.convertOsrsModel(source, target, origin, id, reused)
                val bytes = ModelEncoder.encode(mesh)
                check(ModelEncoder.encode(ModelDecoder.read(id, bytes)).contentEquals(bytes))
                result += InfernoAssetWriter.Asset(Index.MODELS, id, 0, bytes)
            }
            val occupied = target.archiveIds(Index.NPCS).flatMap { archive -> target.files(Index.NPCS, archive).map { (archive shl 7) or it } }.toMutableSet()
            val npcIds = forms.sorted().associateWith { origin ->
                (if (origin !in occupied) origin else (16000..32766).first { it !in occupied && it !in forms }).also(occupied::add)
            }
            val basOccupied = target.files(Index.CONFIGS, Config.RENDER_ANIMATIONS).toMutableSet()
            fun nextBas() = (1..65534).first { it !in basOccupied }.also(basOccupied::add)
            val converted = definitions.mapValues { (origin, bytes) ->
                OsrsNpcConverter.convert(npcIds.getValue(origin), bytes, models, animation.sequenceMap, nextBas(), preview = false).also {
                    if (origin == 28205) {
                        it.bas.standAnimation = animation.sequenceMap.getValue(27453)
                        it.bas.walkAnimation = animation.sequenceMap.getValue(27453)
                        it.bas.walkDir3 = animation.sequenceMap.getValue(27453)
                    }
                    if (origin == 28202) {
                        it.bas.standAnimation = animation.sequenceMap.getValue(27490)
                        it.bas.walkAnimation = animation.sequenceMap.getValue(27486)
                        it.bas.walkDir3 = animation.sequenceMap.getValue(27486)
                    }
                }
            }.toMutableMap()
            var nextModel = maxOf(target.lastArchiveId(Index.MODELS), models.values.max()) + 1
            for ((origin, name) in custom) {
                val base = converted.getValue(27520)
                val material = when (origin) { 21220 -> 2247; 21221 -> infernalMaterial(source, target, ::raw, reused); else -> 2238 }
                if (origin != 21221) ChambersEncounterAssets.verifyMaterial(source, target, material, reused)
                val bodies = (base.npc.modelIds ?: intArrayOf()).toSet().associateWith { old ->
                    ModelDecoder.read(old, result.single { it.index == Index.MODELS && it.archive == old }.bytes)
                }
                val bounds = TextureBounds.of(bodies.values)
                val variants = bodies.mapValues { (_, body) ->
                    val id = nextModel++
                    var mesh = body.copy(id = id)
                    // NPCConfig merges the body parts first. All parts must share that merged UV plane.
                    // Its separate dialogue-head builder does not call setTexture.
                    texturedColours.forEach { colour -> mesh = textureColour(mesh, colour, material, bounds) }
                    val encoded = ModelEncoder.encode(mesh)
                    val read = ModelDecoder.read(id, encoded)
                    check(ModelEncoder.encode(read).contentEquals(encoded) && read.vertexX.contentEquals(mesh.vertexX) && read.faceTextures.contentEquals(mesh.faceTextures))
                    result += InfernoAssetWriter.Asset(Index.MODELS, id, 0, encoded)
                    id
                }
                val bas = base.bas.copy(id = nextBas())
                val npc = base.npc.copy(id = npcIds.getValue(origin), name = name, renderEmote = bas.id,
                    modelIds = base.npc.modelIds?.map(variants::getValue)?.toIntArray())
                if (origin != 21220) {
                    npc.originalColours = recolourFrom.map(Int::toShort).toShortArray()
                    npc.modifiedColours = (if (origin == 21221) elderColours else ancestralColours).map(Int::toShort).toShortArray()
                }
                converted[origin] = ConvertedNpc(npc, bas, emptyList())
            }
            val spot = SpotAnimDefinition(1368).also { SpotAnimDecoder().readLoop(it, BufferReader(raw(Index.SPOTANIMS, 1368 ushr 8, 1368 and 255))) }
            ((spot.originalTextureColours ?: shortArrayOf()) + (spot.modifiedTextureColours ?: shortArrayOf())).distinct().forEach {
                ChambersEncounterAssets.verifyMaterial(source, target, it.toInt() and 65535, reused)
            }
            val native = ChambersNativeAnimations.plan(source, target, setOf(6600) + setOf(spot.animationId).filter { it >= 0 }, emptySet(), result, ::raw, reused)
            result += native.assets
            val dustModelId = nextModel++
            val dustMesh = ModelDecoder.read(dustModelId, raw(Index.MODELS, spot.modelId))
            require(dustMesh.billboards.isNullOrEmpty() && dustMesh.particleEmitters.isNullOrEmpty() && dustMesh.particleEffectors.isNullOrEmpty())
            dustMesh.faceTextures?.filter { it != (-1).toShort() }?.distinct()?.forEach { ChambersEncounterAssets.verifyMaterial(source, target, it.toInt() and 65535, reused) }
            val dustBytes = ModelEncoder.encode(dustMesh)
            check(ModelEncoder.encode(ModelDecoder.read(dustModelId, dustBytes)).contentEquals(dustBytes))
            result += InfernoAssetWriter.Asset(Index.MODELS, dustModelId, 0, dustBytes)
            val usedEffects = target.archiveIds(Index.SPOTANIMS).flatMap { archive -> target.files(Index.SPOTANIMS, archive).map { (archive shl 8) or it } }.toSet()
            val effectId = (1..65534).first { it !in usedEffects }
            spot.id = effectId; spot.modelId = dustModelId
            if (spot.animationId >= 0) spot.animationId = native.sequences.getValue(spot.animationId)
            val spotBytes = encode { with(SpotAnimEncoder()) { it.encode(spot) } }
            val checkedSpot = SpotAnimDefinition(effectId).also { SpotAnimDecoder().readLoop(it, BufferReader(spotBytes)) }
            check(checkedSpot == spot)
            result += InfernoAssetWriter.Asset(Index.SPOTANIMS, effectId ushr 8, effectId and 255, spotBytes)
            for ((_, entry) in converted) {
                val npc = entry.npc
                npc.options = arrayOf("Talk-to", "Pick-up", "Metamorphosis", null, null, "Examine")
                // NPCDecoder retains the ten wire option slots separately (Examine is implicit).
                npc.rawOptions = arrayOfNulls<String>(10).also { raw -> for (slot in 0..4) raw[slot] = npc.options[slot] }
                npc.opcodeOrder = null; npc.shadowedPayloads = null
                npc.combat = 0; npc.drawMinimapDot = false
                val bytes = encode { with(NPCEncoder()) { it.encode(npc) } }
                val decoded = NPCDefinition(npc.id).also { NPCDecoder().readLoop(it, BufferReader(bytes)) }
                check(decoded == npc) { "Pet NPC ${npc.id} native roundtrip differs: " + NPCDefinition::class.java.declaredFields
                    .filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
                    .onEach { it.isAccessible = true }
                    .filterNot { java.util.Objects.deepEquals(it.get(decoded), it.get(npc)) }.joinToString { it.name } }
                result += InfernoAssetWriter.Asset(Index.NPCS, npc.id ushr 7, npc.id and 127, bytes)
                val basBytes = encode { with(BASEncoder()) { it.encode(entry.bas) } }
                val basRead = BASDefinition(entry.bas.id).also { BASDecoder().readLoop(it, BufferReader(basBytes)) }
                check(basRead == entry.bas)
                result += InfernoAssetWriter.Asset(Index.CONFIGS, Config.RENDER_ANIMATIONS, entry.bas.id, basBytes)
            }
            ZulrahActorPreview.validateFreshAssets(target, result)
            check(beforeSource == InfernoDependencyPlan.snapshot(source) && beforeTarget == InfernoDependencyPlan.snapshot(target))
            Files.createDirectory(output)
            result.forEach { Files.write(output.resolve("${it.index}-${it.archive}-${it.file}.bin"), it.bytes) }
            val json = Json { prettyPrint = true }
            val bindings = buildJsonObject {
                put("schemaVersion", 1); put("npcs", mappings(npcIds)); put("animations", mappings(native.sequences)); put("effects", mappings(mapOf(1368 to effectId)))
            }
            Files.writeString(output.resolve("olmlet-bindings.json"), json.encodeToString(JsonObject.serializer(), bindings))
            Files.writeString(output.resolve("manifest.json"), json.encodeToString(JsonObject.serializer(), buildJsonObject {
                put("scope", "olmlet-dust-forms"); put("bindings", bindings)
                put("osrsAnimationClosure", animation.report)
                put("sourceFiles", buildJsonObject { sources.forEach { (address, sha) -> put(address, sha) } })
                put("reusedFiles", buildJsonObject { reused.forEach { (address, sha) -> put("${address.first}-${address.second}-${address.third}", sha) } })
                put("assets", JsonArray(result.map { buildJsonObject { put("index", it.index); put("archive", it.archive); put("file", it.file); put("sha256", hash(it.bytes)) } }))
                put("clientOverridesIncluded", true); put("nativeReadbackVerified", true); put("clientValidated", false)
            }))
            result
        } }
        if (install) {
            InfernoAssetWriter.write(targetPath, assets)
            FileCache(targetPath.toString(), writable = false).use { target -> assets.forEach { check(it.bytes.contentEquals(target.data(it.index, it.archive, it.file))) } }
        }
        println("Verified ${forms.size} Olmlet dust forms and ${assets.size} native assets (installed=$install)")
    }

    /** Exact per-color Model.setTexture projection; source adds three UV vertices even without matching faces. */
    internal data class TextureBounds(val middleX: Int, val minY: Int, val maxY: Int, val minZ: Int, val maxZ: Int) {
        companion object {
            fun of(meshes: Collection<ModelDefinition>): TextureBounds {
                require(meshes.isNotEmpty() && meshes.all { it.vertexCount > 0 })
                return TextureBounds((meshes.minOf { it.vertexX.min() } + meshes.maxOf { it.vertexX.max() }) / 2,
                    meshes.minOf { it.vertexY.min() }, meshes.maxOf { it.vertexY.max() },
                    meshes.minOf { it.vertexZ.min() }, meshes.maxOf { it.vertexZ.max() })
            }
        }
    }
    /** Donor2710 is synthetic, absent from its material blob. Prove the already installed cape composition. */
    private fun infernalMaterial(source: Cache, target: Cache, read: (Int, Int, Int) -> ByteArray,
                                 verified: MutableMap<Triple<Int, Int, Int>, String>): Int {
        fun pin(index: Int, archive: Int, file: Int = 0) = requireNotNull(target.data(index, archive, file)).also {
            verified[Triple(index, archive, file)] = hash(it)
        }
        val cape = ItemDefinition(30000).also { ItemDecoder().readLoop(it, BufferReader(pin(Index.ITEMS, 30000 ushr 8, 30000 and 255))) }
        require(cape.name == "Infernal cape")
        val mesh = ModelDecoder.read(cape.modelId, pin(Index.MODELS, cape.modelId))
        val id = requireNotNull(mesh.faceTextures?.filter { it != (-1).toShort() }?.distinct()?.singleOrNull()).toInt() and 65535
        read(Index.TEXTURE_DEFINITIONS, 0, 0); pin(Index.TEXTURE_DEFINITIONS, 0, 0)
        val sourceMaterials = MaterialDecoder().load(source)
        val targetMaterials = MaterialDecoder().load(target)
        require(targetMaterials.getOrNull(id)?.copy(id = 40) == sourceMaterials[40]) { "Installed Infernal cape material differs from donor40" }
        val expected = TextureDefinition(id).also { TextureDecoder().readLoop(it, BufferReader(read(Index.TEXTURES, 40, 0))) }
        val actual = TextureDefinition(id).also { TextureDecoder().readLoop(it, BufferReader(pin(Index.TEXTURES, id))) }
        require(expected.operations.size == actual.operations.size)
        var substitutions = 0
        expected.operations.forEachIndexed { slot, operation ->
            require(operation.type != 36) { "Unexpected recursive Infernal texture" }
            if (operation.type in setOf(18, 39)) for (record in operation.opcodes) if (record.opcode == 0) {
                require(record.value == 485)
                val replacement = actual.operations[slot].opcodes.single { it.opcode == 0 }.value!!
                require(read(Index.GRAPHICS, 20318, 0).contentEquals(pin(Index.GRAPHICS, replacement))) { "Installed Infernal cape sprite differs" }
                record.value = replacement; substitutions++
            }
        }
        require(substitutions == 1 && actual == expected) { "Installed Infernal cape texture differs from donor composition" }
        return id
    }
    internal fun textureColour(mesh: ModelDefinition, colour: Int, material: Int,
                               bounds: TextureBounds = TextureBounds.of(listOf(mesh))): ModelDefinition {
        require(mesh.vertexCount > 0 && mesh.textureTriangleCount < 255 && mesh.vertexCount + 3 < 65536)
        val v = mesh.vertexCount
        val pointer = mesh.textureTriangleCount
        val colors = mesh.faceColors.copyOf()
        val textures = mesh.faceTextures?.copyOf() ?: ShortArray(mesh.faceCount) { -1 }
        val pointers = mesh.faceTexturePointers?.copyOf() ?: ByteArray(mesh.faceCount) { -1 }
        for (i in 0 until mesh.faceCount) if (colour == textures[i].toInt() || colour == colors[i].toInt()) {
            textures[i] = material.toShort(); pointers[i] = pointer.toByte(); colors[i] = 127
        }
        return mesh.copy(version = maxOf(13, mesh.version), newFormat = true, footerFlags = mesh.footerFlags or ModelDecoder.FLAG_VERSION,
            vertexCount = v + 3, vertexX = mesh.vertexX + intArrayOf(bounds.middleX, bounds.middleX, bounds.middleX),
            vertexY = mesh.vertexY + intArrayOf(bounds.minY, bounds.maxY, bounds.minY),
            vertexZ = mesh.vertexZ + intArrayOf(bounds.minZ, bounds.minZ, bounds.maxZ),
            vertexSkins = mesh.vertexSkins?.plus(intArrayOf(0, 0, 0)), vertexFlags = null,
            unusedTexturePointers = null,
            textureTriangleCount = pointer + 1, texturesMapping = (mesh.texturesMapping ?: byteArrayOf()) + byteArrayOf(0),
            textureFaceX = (mesh.textureFaceX ?: shortArrayOf()) + shortArrayOf(v.toShort()),
            textureFaceY = (mesh.textureFaceY ?: shortArrayOf()) + shortArrayOf((v + 1).toShort()),
            textureFaceZ = (mesh.textureFaceZ ?: shortArrayOf()) + shortArrayOf((v + 2).toShort()),
            faceTextures = textures, faceTexturePointers = pointers, faceColors = colors, textureFlag = 1)
    }
    private fun mappings(map: Map<Int, Int>) = JsonArray(map.toSortedMap().map { (source, target) -> buildJsonObject { put("source", source); put("target", target) } })
    private fun encode(block: (Writer) -> Unit) = BufferWriter(1 shl 20).also(block).toArray()
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
