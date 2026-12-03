package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.buffer.write.Writer
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.Config
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.*
import world.gregs.voidps.cache.definition.decoder.*
import world.gregs.voidps.cache.definition.encoder.AnimationEncoder
import world.gregs.voidps.cache.definition.encoder.ModelEncoder
import world.gregs.voidps.cache.definition.encoder.ItemEncoder
import world.gregs.voidps.cache.definition.encoder.ObjectEncoder
import world.gregs.voidps.cache.definition.encoder.SpotAnimEncoder
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Installs no gameplay and never replaces an occupied destination definition. */
internal object ChambersMysticsAssets {
    internal data class Selection(val name: String, val npcs: Set<Int>, val npcName: String,
                                 val sequences: Set<Int>, val effects: Set<Int>, val scenery: Set<Int>,
                                 val requireAttack: Boolean = true, val verifySourceNpcs: Boolean = false,
                                 val nativeSequences: Set<Int> = emptySet(), val nativeEffects: Set<Int> = emptySet(),
                                 val playerAnimations: Set<Int> = emptySet(), val sourceHashes: Map<String, String> = emptyMap(),
                                 val nativeBases: Set<Int> = emptySet())
    private val mystics = Selection("mystics", (27604..27606).toSet(), "mystic",
        setOf(25523, 25489, 25527, 25487, 27506), setOf(6321, 6322, 5169, 5131, 5168, 5130), setOf(129796))
    private val scavengers = Selection("scavengers", setOf(27548, 27549), "scavenger",
        setOf(20255, 20256, 20258), emptySet(), emptySet())
    private val storageUnits = Selection("storage", emptySet(), "", emptySet(), emptySet(), setOf(129770, 129779, 129780))
    private val resourceNodes = Selection("resources", emptySet(), "", setOf(22280, 22282, 22291, 20830),
        emptySet(), setOf(129765, 129772) + (129997..130011))

    fun run(sourcePath: Path, targetPath: Path, output: Path, install: Boolean, scavenger: Boolean = false, storage: Boolean = false,
            resources: Boolean = false) {
        val selection = when { resources -> resourceNodes; storage -> storageUnits; scavenger -> scavengers; else -> mystics }
        runSelection(sourcePath, targetPath, output, install, selection, resources)
    }

    internal fun runSelection(sourcePath: Path, targetPath: Path, output: Path, install: Boolean, selection: Selection,
                              resources: Boolean = false) {
        val sourceReal = sourcePath.toRealPath()
        val targetReal = targetPath.toRealPath()
        val destination = output.toAbsolutePath().normalize()
        require(sourceReal != targetReal && !destination.startsWith(sourceReal) && !destination.startsWith(targetReal))
        require(!Files.exists(destination)) { "Refusing to replace stage $destination" }
        val assets = FileCache(sourceReal.toString(), writable = false).use { source ->
            FileCache(targetReal.toString(), writable = false).use { target ->
                val beforeSource = InfernoDependencyPlan.snapshot(source)
                val beforeTarget = InfernoDependencyPlan.snapshot(target)
                val reused = linkedMapOf<Triple<Int, Int, Int>, String>()
                val sourceHashes = linkedMapOf<Triple<Int, Int, Int>, String>()
                fun sourceData(index: Int, archive: Int, file: Int = 0): ByteArray =
                    requireNotNull(source.data(index, archive, file)) { "Missing donor $index/$archive/$file" }
                        .also { sourceHashes[Triple(index, archive, file)] = hash(it) }
                fun targetData(index: Int, archive: Int, file: Int = 0): ByteArray =
                    requireNotNull(target.data(index, archive, file)) { "Missing installed dependency $index/$archive/$file" }
                        .also { reused[Triple(index, archive, file)] = hash(it) }

                val reusedWaterSource = if (resources) {
                    val id = 129878
                    val raw = targetData(Index.OBJECTS, id ushr 8, id and 255)
                    val definition = ObjectDefinition(id)
                    ObjectDecoder().readLoop(definition, BufferReader(raw))
                    require(definition.name == "Geyser") { "Unexpected native water source $id" }
                    val models = definition.modelIds?.flatMap { it.toList() }?.toSet().orEmpty()
                    require(models.isNotEmpty())
                    val modelHashes = models.associateWith { model ->
                        val bytes = targetData(Index.MODELS, model)
                        ModelDecoder.read(model, bytes)
                        hash(bytes)
                    }
                    buildJsonObject {
                        put("source", id); put("target", id); put("name", definition.name)
                        put("targetDefinitionSha256", hash(raw))
                        put("targetModelSha256", buildJsonObject { modelHashes.forEach { (model, sha) -> put(model.toString(), sha) } })
                        put("converted", false); put("sourceVisualEquivalenceClaimed", false)
                    }
                } else null

                // Farming animations replace the held tool. Native952/5343 have different
                // geometry, so import private appearance-only definitions instead of reusing them.
                val prunedToolLinks = mutableListOf<JsonObject>()
                val visualTools = if (resources) setOf(35343, 30952).associateWith { id ->
                    val links = mutableMapOf<Int, Int>()
                    val presentation = mutableMapOf<Int, Int>()
                    val item = OsrsItemConverter.decode(id, sourceData(Index.ITEMS, id ushr 8, id and 255), links, presentation)
                    // These two donor definitions link to bank-note/placeholder forms. They are
                    // not followed: this private copy is only an appearance replacement, never
                    // a bankable resource or an obtainable tool. Reject every unaudited link.
                    val expectedPlaceholder = if (id == 35343) 43881 else 43876
                    require(links == mapOf(148 to expectedPlaceholder) && presentation.isEmpty() && item.stackIds == null &&
                        item.noteId == id + 1 && item.notedTemplateId < 0 && item.lendId < 0 && item.lendTemplateId < 0 &&
                        item.singleNoteId < 0 && item.singleNoteTemplateId < 0 && item.originalTextureColours?.isNotEmpty() != true)
                    require(item.name == if (id == 35343) "Seed dibber" else "Spade")
                    prunedToolLinks += buildJsonObject {
                        put("source", id); put("noteId", item.noteId)
                        put("placeholderOpcode", 148); put("placeholderId", expectedPlaceholder)
                        put("reason", "private-animation-appearance-only")
                    }
                    item.noteId = -1
                    item
                } else emptyMap()
                val occupiedItems = occupied(target, Index.ITEMS, 8).toMutableSet()
                val toolItems = visualTools.keys.sorted().associateWith { (30000..32766).first { it !in occupiedItems }.also(occupiedItems::add) }
                fun toolModelReferences(item: ItemDefinition) = listOf(item.modelId, item.primaryMaleModel, item.secondaryMaleModel,
                    item.tertiaryMaleModel, item.primaryFemaleModel, item.secondaryFemaleModel, item.tertiaryFemaleModel,
                    item.primaryMaleDialogueHead, item.secondaryMaleDialogueHead, item.primaryFemaleDialogueHead, item.secondaryFemaleDialogueHead)
                    .filter { it >= 0 }
                val toolModels = DeterministicIds.plan(visualTools.values.flatMap(::toolModelReferences).toSet(), target.archiveIds(Index.MODELS).toSet())
                val toolAssets = mutableListOf<InfernoAssetWriter.Asset>()
                for ((origin, native) in toolModels) {
                    val model = ModelDecoder.read(native, sourceData(Index.MODELS, origin))
                    requirePlainModel(model, origin)
                    val bytes = ModelEncoder.encode(model)
                    check(ModelEncoder.encode(ModelDecoder.read(native, bytes)).contentEquals(bytes))
                    toolAssets += InfernoAssetWriter.Asset(Index.MODELS, native, 0, bytes)
                }
                for ((origin, item) in visualTools) {
                    fun remap(model: Int) = if (model < 0) model else toolModels.getValue(model)
                    item.id = toolItems.getValue(origin)
                    item.modelId = remap(item.modelId)
                    item.primaryMaleModel = remap(item.primaryMaleModel); item.secondaryMaleModel = remap(item.secondaryMaleModel)
                    item.tertiaryMaleModel = remap(item.tertiaryMaleModel)
                    item.primaryFemaleModel = remap(item.primaryFemaleModel); item.secondaryFemaleModel = remap(item.secondaryFemaleModel)
                    item.tertiaryFemaleModel = remap(item.tertiaryFemaleModel)
                    item.primaryMaleDialogueHead = remap(item.primaryMaleDialogueHead); item.secondaryMaleDialogueHead = remap(item.secondaryMaleDialogueHead)
                    item.primaryFemaleDialogueHead = remap(item.primaryFemaleDialogueHead); item.secondaryFemaleDialogueHead = remap(item.secondaryFemaleDialogueHead)
                    item.options = arrayOf(null, null, null, null, "Drop")
                    item.floorOptions = arrayOf(null, null, "Take", null, null, "Examine")
                    item.exchangeable = false; item.wearPos = -1; item.wearPos2 = -1; item.wearPos3 = -1
                    item.params = null; item.paramRecords = null
                    val bytes = encode { with(ItemEncoder()) { it.encode(item) } }
                    val decoded = ItemDefinition(item.id)
                    ItemDecoder().readLoop(decoded, BufferReader(bytes))
                    check(decoded == item)
                    toolAssets += InfernoAssetWriter.Asset(Index.ITEMS, item.id ushr 8, item.id and 255, bytes)
                }
                val equipment = if (resources) mapOf(22280 to emptyMap(), 22282 to emptyMap(),
                    22291 to mapOf(5855 to toolItems.getValue(35343)), 20830 to mapOf(1464 to toolItems.getValue(30952))) else emptyMap()
                // The planner checks that replacement items exist. This read-only overlay exposes
                // only the private definitions in this same atomic stage, never an unverified ID.
                val stagedItems = toolAssets.filter { it.index == Index.ITEMS }.associate { Triple(it.index, it.archive, it.file) to it.bytes }
                val planningTarget = object : Cache by target {
                    override fun data(index: Int, archive: Int, file: Int, xtea: IntArray?): ByteArray? =
                        stagedItems[Triple(index, archive, file)] ?: target.data(index, archive, file, xtea)
                }

                // The foundation NPCs were converted earlier. Pin their actual installed visual
                // closure instead of interpreting donor OSRS bytes as a native NPC at the same ID.
                for (id in selection.npcs.sorted()) {
                    sourceData(Index.NPCS, id ushr 7, id and 127)
                    val npc = NPCDefinition(id)
                    NPCDecoder().readLoop(npc, BufferReader(targetData(Index.NPCS, id ushr 7, id and 127)))
                    require(npc.name.contains(selection.npcName, true) && (!selection.requireAttack || npc.options.any { it == "Attack" })) {
                        "Unexpected installed ${selection.name} NPC $id"
                    }
                    if (selection.verifySourceNpcs) ChambersEncounterAssets.verifyReusedNpc(source, target, id, reused)
                    for (model in (npc.modelIds ?: intArrayOf()) + (npc.dialogueModels ?: intArrayOf()))
                        ModelDecoder.read(model, targetData(Index.MODELS, model))
                    require(npc.renderEmote >= 0)
                    val bas = BASDefinition(npc.renderEmote)
                    BASDecoder().readLoop(bas, BufferReader(targetData(Index.CONFIGS, Config.RENDER_ANIMATIONS, npc.renderEmote)))
                    for (sequenceId in listOf(bas.standAnimation, bas.walkAnimation).filter { it >= 0 }) {
                        val sequence = AnimationDefinition(sequenceId)
                        AnimationDecoder().readLoop(sequence, BufferReader(targetData(Index.ANIMATIONS, sequenceId ushr 7, sequenceId and 127)))
                        for (packed in sequence.frames ?: intArrayOf()) {
                            val frame = AnimationFrameDefinition(packed)
                            AnimationFrameDecoder().readLoop(frame, BufferReader(targetData(Index.ANIMATION_FRAMES, packed ushr 16, packed and 65535)))
                            val base = AnimationBaseDefinition(frame.baseId)
                            AnimationBaseDecoder().readLoop(base, BufferReader(targetData(Index.ANIMATION_SKELETONS, frame.baseId)))
                        }
                    }
                }
                for (id in selection.nativeEffects) ChambersEncounterAssets.verifyNativeEffect(source, target, id, reused)

                // GraphicsConfig.method4915 chooses OSRS grammar for IDs >=5000; its ushort
                // model/sequence fields add 200000/20000. Native SpotAnim uses big-smart fields.
                val spots = selection.effects.sorted().associateWith { id ->
                    require(id >= 5000)
                    OsrsSpotConverter.parse(id, sourceData(Index.SPOTANIMS, id ushr 8, id and 255))
                }
                require(spots.values.all { it.originalTextureColours?.isEmpty() != false }) {
                    "Mystic effect texture replacements require a separate material audit"
                }
                val sourceObjects = selection.scenery.sorted().associateWith { id -> sourceData(Index.OBJECTS, id ushr 8, id and 255) }
                val objectDeps = sourceObjects.mapValues { OsrsObjectDependencies.parse(it.value) }
                require(objectDeps.values.all { it.morphs.isEmpty() && (selection.verifySourceNpcs || it.textures.isEmpty()) &&
                    (selection.verifySourceNpcs || it.sprites.isEmpty()) && it.mapIcons.isEmpty() }) { "Unaudited object morph/icon/retexture in ${selection.name}" }
                val sceneAssets = mutableListOf<InfernoAssetWriter.Asset>()
                val sceneIds = objectDeps.values.flatMap { it.sprites }.map { if (it == 88) 0 else it }.toSet()
                val occupiedScenes = target.files(Index.CONFIGS, 34).toMutableSet()
                val occupiedGraphics = target.archiveIds(Index.GRAPHICS).toMutableSet()
                val graphicsMap = mutableMapOf<Int, Int>()
                val sceneMap = sceneIds.sorted().associateWith { origin ->
                    val raw = sourceData(Index.CONFIGS, 34, origin)
                    val references = ZeahIconRemapPreview.remapConfig(34, raw, emptyMap()).second
                    for (graphic in references.filter { it >= 0 }) if (graphic !in graphicsMap) {
                        val bytes = sourceData(Index.GRAPHICS, graphic)
                        if (bytes.contentEquals(target.data(Index.GRAPHICS, graphic))) {
                            targetData(Index.GRAPHICS, graphic)
                            graphicsMap[graphic] = graphic
                        } else {
                            val native = (32766 downTo 1).first { it !in occupiedGraphics }.also(occupiedGraphics::add)
                            graphicsMap[graphic] = native
                            sceneAssets += InfernoAssetWriter.Asset(Index.GRAPHICS, native, 0, bytes)
                        }
                    }
                    val id = (65534 downTo 1).first { it !in occupiedScenes }.also(occupiedScenes::add)
                    val (bytes, _) = ZeahIconRemapPreview.remapConfig(34, raw, graphicsMap)
                    check(ZeahIconRemapPreview.remapConfig(34, bytes, emptyMap()).second == references.map { graphicsMap[it] ?: it }.toSet())
                    sceneAssets += InfernoAssetWriter.Asset(Index.CONFIGS, 34, id, bytes)
                    id
                }
                if (selection.verifySourceNpcs) for (material in objectDeps.values.flatMap { it.textures }.toSet())
                    ChambersEncounterAssets.verifyMaterial(source, target, GielenorVisualProfile.runtimeMaterial(material), reused)
                val selected = selection.sequences + spots.values.map { it.animationId }.filter { it >= 0 } +
                    objectDeps.values.flatMap { it.animations.map { raw -> raw + 20000 } }
                val sounds = selected.flatMap { id ->
                    OsrsSequenceDependencies.parse(sourceData(Index.ANIMATIONS, id ushr 7, id and 127)).sounds
                }.toSet() + objectDeps.values.flatMap { it.sounds }
                for (sound in sounds) require(sourceData(Index.SYNTH_SOUNDS, sound).contentEquals(targetData(Index.SYNTH_SOUNDS, sound))) {
                    "Different ${selection.name} native sound $sound"
                }
                val zeroPlayerEquipment = if (selection.verifySourceNpcs) selection.playerAnimations.filter { id ->
                    OsrsSequenceDependencies.parse(sourceData(Index.ANIMATIONS, id ushr 7, id and 127)).equipment == setOf(0)
                }.associateWith { emptyMap<Int, Int>() } else emptyMap()
                // NPC/scene animation consumers do not read player held-item replacements.
                // Player animations remain separate and may only hide hands with explicit zero.
                val nonPlayerSequences = if (selection.verifySourceNpcs) selected - selection.playerAnimations else emptySet()
                val animation = if (selected.isEmpty()) ZulrahAnimationAssets.Result(emptyMap(), emptyList(), JsonObject(emptyMap()))
                    else ZulrahAnimationAssets.plan(source, planningTarget, selected, verifiedSoundIds = sounds,
                        equipmentOverrides = equipment + zeroPlayerEquipment, sceneOnlySequences = nonPlayerSequences)
                val result = animation.assets.map { asset ->
                    if (asset.index != Index.ANIMATIONS) asset else {
                        val id = (asset.archive shl 7) or asset.file
                        val definition = AnimationDefinition(id)
                        AnimationDecoder().readLoop(definition, BufferReader(asset.bytes))
                        definition.sounds = definition.sounds?.map { row -> row?.map(ChambersOlmAssets::nativeSound)?.toIntArray() }?.toTypedArray()
                        val bytes = encode { with(AnimationEncoder()) { it.encode(definition) } }
                        val actual = AnimationDefinition(id)
                        AnimationDecoder().readLoop(actual, BufferReader(bytes))
                        check(actual.sounds.contentDeepEquals(definition.sounds))
                        asset.copy(bytes = bytes)
                    }
                }.toMutableList().also { it.addAll(toolAssets) }
                val nativeAnimation = ChambersNativeAnimations.plan(source, target, selection.nativeSequences,
                    selection.nativeBases, result, ::sourceData, reused)
                result.addAll(nativeAnimation.assets)
                result.addAll(sceneAssets)

                val modelSources = spots.values.map { it.modelId }.toSet() +
                    objectDeps.values.flatMap { it.models.map { raw -> raw + 200000 } }
                val occupiedModels = (target.archiveIds(Index.MODELS).toSet() + toolModels.values).toMutableSet()
                val spotModels = DeterministicIds.plan(spots.values.map { it.modelId }.toSet(), occupiedModels)
                occupiedModels.addAll(spotModels.values)
                for ((origin, native) in spotModels) {
                    val mesh = if (selection.verifySourceNpcs) {
                        sourceData(Index.MODELS, origin)
                        ChambersEncounterAssets.convertOsrsModel(source, target, origin, native, reused)
                    } else ModelDecoder.read(native, sourceData(Index.MODELS, origin)).also { requirePlainModel(it, origin) }
                    val bytes = ModelEncoder.encode(mesh)
                    check(ModelEncoder.encode(ModelDecoder.read(native, bytes)).contentEquals(bytes))
                    result += InfernoAssetWriter.Asset(Index.MODELS, native, 0, bytes)
                }
                val objectReservations = if (selection.scenery.isEmpty()) emptySet() else
                    occupied(target, Index.OBJECTS, 8) + ChambersOlmAssets.reservedObjectIds()
                val objects = (if (selection.scenery.isEmpty()) emptyMap() else if (selection.verifySourceNpcs)
                    ChambersEncounterAssets.objectIds(selection.scenery, objectReservations)
                else ChambersOlmAssets.objectIds(selection.scenery, objectReservations)) +
                    if (resources) mapOf(129878 to 129878) else emptyMap()
                val objectModels = DeterministicIds.plan(modelSources - spots.values.map { it.modelId }.toSet(), occupiedModels)
                occupiedModels.addAll(objectModels.values)
                val variants = linkedMapOf<Pair<Int, Int>, Int>()
                val sourceModels = spotModels + objectModels
                val inverseModels = sourceModels.entries.associate { it.value to it.key }
                var nextModel = (occupiedModels.maxOrNull() ?: -1) + 1
                for ((origin, raw) in sourceObjects) {
                    val id = objects.getValue(origin)
                    val definition = OsrsObjectConverter.convert(id, raw, sourceModels, animation.sequenceMap, objects,
                        verifiedSoundIds = sounds, auditedMapsceneIds = sceneMap)
                    definition.modelIds?.forEachIndexed { row, models ->
                        val shape = requireNotNull(definition.modelTypes)[row].toInt()
                        models.forEachIndexed { slot, model ->
                            val sourceModel = inverseModels.getValue(model)
                            // Gielenor's ObjectConfig applies model-index translation before the
                            // generic OSRS shape offset. Keep each scenery variant private.
                            val offset = if (selection.verifySourceNpcs) ChambersEncounterAssets.modelYOffset(origin, shape, slot)
                                else (if (shape == 22) -4 else 1) - slot
                            models[slot] = variants.getOrPut(sourceModel to offset) { nextModel++ }
                        }
                    }
                    val bytes = encode { with(ObjectEncoder()) { it.encode(definition) } }
                    val actual = ObjectDefinition(id)
                    ObjectDecoder().readLoop(actual, BufferReader(bytes))
                    check(encode { with(ObjectEncoder()) { it.encode(actual) } }.contentEquals(bytes))
                    result += InfernoAssetWriter.Asset(Index.OBJECTS, id ushr 8, id and 255, bytes)
                }
                for ((variant, native) in variants) {
                    val (origin, offset) = variant
                    val mesh = if (selection.verifySourceNpcs) {
                        sourceData(Index.MODELS, origin)
                        ChambersEncounterAssets.convertOsrsModel(source, target, origin, native, reused)
                    } else ModelDecoder.read(native, sourceData(Index.MODELS, origin)).also { requirePlainModel(it, origin) }
                    val translated = mesh.copy(version = maxOf(mesh.version, ModelDecoder.UPSCALE_BELOW_VERSION),
                        newFormat = true, footerFlags = mesh.footerFlags or ModelDecoder.FLAG_VERSION,
                        vertexY = IntArray(mesh.vertexCount) { mesh.vertexY[it] + offset }, vertexFlags = null)
                    val bytes = ModelEncoder.encode(translated)
                    val actual = ModelDecoder.read(native, bytes)
                    check(actual.vertexX.contentEquals(mesh.vertexX) && actual.vertexY.contentEquals(translated.vertexY) && actual.vertexZ.contentEquals(mesh.vertexZ))
                    check(ModelEncoder.encode(actual).contentEquals(bytes))
                    result += InfernoAssetWriter.Asset(Index.MODELS, native, 0, bytes)
                }
                val effectIds = DeterministicIds.plan(selection.effects, occupied(target, Index.SPOTANIMS, 8))
                require(effectIds.values.all { it in 0..65534 })
                for ((origin, spot) in spots) {
                    val id = effectIds.getValue(origin)
                    val bytes = nativeSpot(id, spot, spotModels, animation.sequenceMap)
                    result += InfernoAssetWriter.Asset(Index.SPOTANIMS, id ushr 8, id and 255, bytes)
                }
                ZulrahActorPreview.validateFreshAssets(target, result)
                check(beforeSource == InfernoDependencyPlan.snapshot(source) && beforeTarget == InfernoDependencyPlan.snapshot(target))
                val bindings = buildJsonObject {
                    put("schemaVersion", 1)
                    put("npcs", mappings(selection.npcs.associateWith { it }))
                    put("animations", mappings(animation.sequenceMap + nativeAnimation.sequences))
                    put("baseAnimations", mappings(nativeAnimation.bases))
                    put("effects", mappings(effectIds + selection.nativeEffects.associateWith { it }))
                    put("objects", mappings(objects))
                }
                Files.createDirectory(destination)
                for (asset in result) Files.write(destination.resolve("${asset.index}-${asset.archive}-${asset.file}.bin"), asset.bytes)
                val json = Json { prettyPrint = true }
                Files.writeString(destination.resolve("${selection.name}-bindings.json"), json.encodeToString(JsonObject.serializer(), bindings))
                Files.writeString(destination.resolve("manifest.json"), json.encodeToString(JsonObject.serializer(), buildJsonObject {
                    put("scope", "${selection.name}-combat-visual-closure")
                    put("sourceCache", sourceReal.toString()); put("targetCache", targetReal.toString())
                    put("bindings", bindings); put("animations", animation.report)
                    put("sourceCodeHashes", buildJsonObject { selection.sourceHashes.forEach { (name, sha) -> put(name, sha) } })
                    put("npcAndSceneOnlySequences", JsonArray(nonPlayerSequences.sorted().map(::JsonPrimitive)))
                    put("playerSequences", JsonArray(selection.playerAnimations.sorted().map(::JsonPrimitive)))
                    put("sourceFiles", addresses(sourceHashes)); put("reusedInstalledClosure", addresses(reused))
                    if (reusedWaterSource != null) put("reusedWaterSource", reusedWaterSource)
                    if (resources) {
                        put("visualOnlyEquipmentItems", mappings(toolItems))
                        put("visualOnlyPrunedSourceLinks", JsonArray(prunedToolLinks))
                        put("equipmentOverrides", buildJsonObject { equipment.forEach { (sequence, replacements) ->
                            put(sequence.toString(), mappings(replacements))
                        } })
                    }
                    put("assets", JsonArray(result.map { asset -> address(Triple(asset.index, asset.archive, asset.file), hash(asset.bytes)) }))
                    put("nativeReadbackVerified", true); put("renderingValidated", false)
                }))
                result
            }
        }
        if (install) {
            InfernoAssetWriter.write(targetReal, assets)
            FileCache(targetReal.toString(), writable = false).use { target ->
                for (asset in assets) check(asset.bytes.contentEquals(target.data(asset.index, asset.archive, asset.file)))
            }
        }
        println("Verified ${assets.size} ${selection.name} combat visual assets (installed=$install)")
    }

    internal fun nativeSpot(id: Int, source: SpotAnimDefinition, models: Map<Int, Int>, sequences: Map<Int, Int>): ByteArray {
        require(id in 0..65534)
        val converted = OsrsSpotConverter.convert(id, source, models, sequences)
        val bytes = encode { with(SpotAnimEncoder()) { it.encode(converted) } }
        val actual = SpotAnimDefinition(id)
        SpotAnimDecoder().readLoop(actual, BufferReader(bytes))
        check(actual == converted)
        check(encode { with(SpotAnimEncoder()) { it.encode(actual) } }.contentEquals(bytes))
        return bytes
    }

    private fun requirePlainModel(mesh: ModelDefinition, origin: Int) {
        require(mesh.faceTextures?.all { it == (-1).toShort() } != false) { "Unaudited ${origin} material" }
        require(mesh.billboards.isNullOrEmpty() && mesh.particleEmitters.isNullOrEmpty() && mesh.particleEffectors.isNullOrEmpty())
    }
    private fun occupied(cache: Cache, index: Int, bits: Int) = cache.archiveIds(index).flatMap { archive ->
        cache.files(index, archive).map { (archive shl bits) or it }
    }.toSet()
    private fun mappings(values: Map<Int, Int>) = JsonArray(values.toSortedMap().map { (source, target) ->
        buildJsonObject { put("source", source); put("target", target) }
    })
    private fun addresses(values: Map<Triple<Int, Int, Int>, String>) = JsonArray(values.map { (position, sha) -> address(position, sha) })
    private fun address(position: Triple<Int, Int, Int>, sha: String) = buildJsonObject {
        put("index", position.first); put("archive", position.second); put("file", position.third); put("sha256", sha)
    }
    private fun encode(block: (Writer) -> Unit) = BufferWriter(1 shl 20).also(block).toArray()
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
