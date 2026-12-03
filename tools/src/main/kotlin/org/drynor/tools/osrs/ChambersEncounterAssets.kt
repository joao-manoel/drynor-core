package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.buffer.write.Writer
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.Config
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.*
import world.gregs.voidps.cache.definition.decoder.*
import world.gregs.voidps.cache.definition.encoder.BASEncoder
import world.gregs.voidps.cache.definition.encoder.ModelEncoder
import world.gregs.voidps.cache.definition.encoder.NPCEncoder
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Bounded donor encounter closures, separate from gameplay activation and rewards. */
internal object ChambersEncounterAssets {
    internal data class Room(val npcs: Set<Int>, val sequences: Set<Int>, val effects: Set<Int>,
                             val objects: Set<Int>, val sources: List<String>, val player: Set<Int> = emptySet())
    private const val CHAMBER = "src/com/rs/game/player/content/raids/cox/chamber/impl/"
    private const val NPC = "src/com/rs/game/npc/cox/impl/"
    private const val COMBAT = "src/com/rs/game/npc/combat/impl/"
    internal val rooms = mapOf(
        "guardians" to Room((27569..27572).toSet(), setOf(24278), setOf(5856, 5305), emptySet(),
            listOf(CHAMBER + "GuardianChamber.java", NPC + "ChambersGuardian.java")),
        "shamans" to Room(setOf(26766, 26768), setOf(27192, 27193), setOf(6290, 6291, 6293, 6294, 6295), setOf(129768),
            listOf(CHAMBER + "ShamanChamber.java", COMBAT + "LizardmanShamanCombat.java", COMBAT + "LizardmanSpawnCombat.java",
                "src/com/rs/game/npc/others/LizardmanSpawn.java")),
        "thieving" to Room(setOf(27602, 27603), setOf(20256, 27497, 20832), setOf(5184), (129742..129746).toSet() + 129874,
            listOf(CHAMBER + "ThievingChamber.java"), setOf(20832)),
        "tightrope" to Room(setOf(27559, 27560), setOf(20832), setOf(5129, 5130, 5131), setOf(129749, 129750, 129751),
            listOf(CHAMBER + "TightropeChamber.java", "src/com/rs/game/player/content/agility/Agility.java"), setOf(20832)),
        "ice_demon" to Room(setOf(27584, 27585, 27586), setOf(21580, 27820, 20832), setOf(6324, 6325, 5366, 5363),
            setOf(129747, 129748, 129876, 129763, 129764), listOf(CHAMBER + "IceDemonChamber.java", NPC + "IceDemon.java"), setOf(20832)),
        "crabs" to Room((27576..27583).toSet(), setOf(21312, 21313, 21314), setOf(5080, 5160, 5163, 5166, 5157, 2322),
            (129756..129762).toSet(), listOf(CHAMBER + "CrabsChamber.java")),
        "vanguards" to Room((27525..27529).toSet(), (27433..27447).toSet() + 27506, setOf(6331, 6332, 5659, 1314), setOf(130017),
            listOf(CHAMBER + "VanguardChamber.java", NPC + "Vanguard.java", COMBAT + "cox/VanguardCombat.java")),
        "vasa" to Room((27565..27568).toSet(), setOf(27408, 27409, 27414, 27415, 1816), setOf(6327, 6328, 6329, 6296, 5305, 80),
            setOf(129774, 129775, 130016, 130019), listOf(CHAMBER + "VasaChamber.java", NPC + "VasaCrystal.java", NPC + "VasaNistirio.java"), setOf(1816)),
        "vespula" to Room(setOf(27530, 27532, 27533, 27535, 27537, 27538, 27539), (27450..27467).toSet() + setOf(27500, 27506, 20827),
            setOf(6365, 6486, 2330), setOf(130018, 130068, 130069, 130072, 130073),
            listOf(CHAMBER + "VespulaChamber.java", NPC + "Vespula.java", NPC + "VespulaGrub.java", NPC + "VespulaPortal.java",
                COMBAT + "cox/VespulaCombat.java", COMBAT + "cox/VespineSoliderCombat.java"), setOf(20827)),
        "muttadiles" to Room((27561..27564).toSet(), setOf(27420, 27421, 27423, 27424, 27506), setOf(6291, 5393),
            setOf(129768, 130012, 130013, 130018), listOf(CHAMBER + "MuttadileChamber.java", NPC + "MuttadileChild.java",
                NPC + "MuttadileMother.java", COMBAT + "cox/MuttadilesCombat.java")),
        "olm_hazards" to Room(emptySet(), emptySet(), setOf(6358, 6353, 5040, 6356), setOf(130034),
            listOf(NPC + "GreatOlm.java")),
        "olm" to Room((27550..27555).toSet() + 27519, (27334..27383).toSet() + setOf(27506, 21163, 21167, 21165, 4947, 424),
            setOf(6357, 6352, 6354, 6350, 6347, 6348, 6355, 6339, 6340, 6341, 6343, 6345, 6342, 6344, 6346,
                6363, 5246, 6359, 6360, 6361, 6362, 6039, 5093, 5094, 5095, 5121, 5122, 5123, 5135, 5136, 5137,
                5161, 5162, 5163, 6458, 6459, 6460, 1061, 1062, 1063, 6358, 6353, 5040, 6356),
            setOf(129766, 132297, 130032, 130033, 130034, 130028),
            listOf(CHAMBER + "GreatOlmChamber.java", NPC + "GreatOlm.java", NPC + "GreatOlmLeftClaw.java", NPC + "GreatOlmRightClaw.java"),
            setOf(21163, 21167, 21165)),
    )

    fun run(room: String, sourcePath: Path, targetPath: Path, output: Path, install: Boolean) {
        val selection = requireNotNull(rooms[room]) { "Unknown Chambers room '$room': ${rooms.keys.joinToString()}" }
        val root = sourcePath.toRealPath().parent.parent
        val provenance = (selection.sources + "src/com/rs/game/npc/cox/COXBoss.java" +
            "data/npc/combatDefinitions.txt").associateWith { relative -> hash(Files.readAllBytes(root.resolve(relative))) }
        val profiles = combatProfiles(Files.readAllLines(root.resolve("data/npc/combatDefinitions.txt")), selection.npcs)
        val animations = selection.sequences + profiles.values.flatMap { row -> (1..3).map { row[it].toInt() }.filter { it >= 0 } }
        val effects = selection.effects + profiles.values.flatMap { row -> (8..9).map { row[it].toInt() }.filter { it >= 0 } }
        val specification = ChambersMysticsAssets.Selection(room, selection.npcs, "", animations.filter { it >= 20000 }.toSet(),
            effects.filter { it >= 5000 }.toSet(), selection.objects, requireAttack = false, verifySourceNpcs = true,
            nativeSequences = animations.filter { it < 20000 }.toSet(), nativeEffects = effects.filter { it < 5000 }.toSet(),
            playerAnimations = selection.player, sourceHashes = provenance,
            nativeBases = if (room == "tightrope") setOf(155) else emptySet())
        ChambersMysticsAssets.runSelection(sourcePath, targetPath, output, install, specification)
        Files.writeString(output.resolve("encounter-source.json"), Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), buildJsonObject {
            put("room", room); put("combatProfileFieldOrder", "hitpoints,attack,defence,death,attackDelay,respawnDelay,maxHit,style,attackGfx,projectile,aggression,agroRatio")
            put("combatProfiles", buildJsonObject { profiles.forEach { (id, row) -> put(id.toString(), JsonArray(row.map(::JsonPrimitive))) } })
            put("sourceCodeHashes", buildJsonObject { provenance.forEach { (path, sha) -> put(path, sha) } })
            put("mechanicsValidated", false); put("clientValidated", false)
        }))
    }

    internal fun combatProfiles(lines: List<String>, npcs: Set<Int>): Map<Int, List<String>> {
        val result = linkedMapOf<Int, List<String>>()
        for (line in lines) {
            val match = Regex("^\\s*(\\d+)\\s+-\\s+(.+)$").find(line) ?: continue
            val id = match.groupValues[1].toInt()
            if (id !in npcs) continue
            val row = match.groupValues[2].trim().split(Regex("\\s+"))
            require(row.size == 12) { "Unknown donor combat row for $id" }
            require(result.put(id, row) == null) { "Duplicate donor combat row $id" }
            for (field in listOf(0, 1, 2, 3, 4, 5, 6, 8, 9, 11)) row[field].toInt()
        }
        return result
    }

    internal fun objectIds(sources: Set<Int>, occupied: Set<Int>): Map<Int, Int> {
        require(sources.all { it >= 0 })
        val free = (99999 downTo 0).filter { it !in occupied && it !in sources }.iterator()
        return sources.sorted().associateWith { id ->
            if (id <= 131071 && id !in occupied) id else {
                check(free.hasNext()) { "No free native scenery ID" }
                free.next()
            }
        }
    }

    internal fun modelYOffset(source: Int, shape: Int, slot: Int): Int {
        require(rooms.values.any { source in it.objects } && slot >= 0)
        return (if (shape == 22) -4 else 1) - slot - when (source) { 130032 -> 12; 130034 -> 15; else -> 0 }
    }

    /** Derive reference maps from ordered model/BAS slots, then prove the entire definition. */
    internal fun verifyReusedNpc(source: Cache, target: Cache, id: Int, verified: MutableMap<Triple<Int, Int, Int>, String>) {
        val raw = requireNotNull(source.data(Index.NPCS, id ushr 7, id and 127))
        val actualBytes = requireNotNull(target.data(Index.NPCS, id ushr 7, id and 127))
        val actual = NPCDefinition(id)
        NPCDecoder().readLoop(actual, BufferReader(actualBytes))
        val dependencies = OsrsNpcDependencies.parse(raw)
        require(dependencies.morphs.isEmpty() && dependencies.headIcons.isEmpty())
        val probe = OsrsNpcConverter.convert(id, raw, dependencies.models.associate { it + 200000 to it + 200000 },
            dependencies.animations.associate { it + 20000 to it + 20000 }, actual.renderEmote, preview = false)
        val models = linkedMapOf<Int, Int>()
        fun mapModels(a: IntArray?, b: IntArray?) {
            require((a?.size ?: 0) == (b?.size ?: 0)) { "NPC $id model slots differ" }
            for ((from, to) in (a ?: intArrayOf()).zip(b ?: intArrayOf())) {
                val old = models.putIfAbsent(from, to)
                require(old == null || old == to) { "NPC $id ambiguous model mapping" }
                val mesh = convertOsrsModel(source, target, from, to, verified)
                require(ModelEncoder.encode(mesh).contentEquals(target.data(Index.MODELS, to))) { "NPC $id model $from/$to is not an audited native conversion" }
                verified[Triple(Index.MODELS, to, 0)] = hash(requireNotNull(target.data(Index.MODELS, to)))
            }
        }
        mapModels(probe.npc.modelIds, actual.modelIds); mapModels(probe.npc.dialogueModels, actual.dialogueModels)
        val actualBasBytes = requireNotNull(target.data(Index.CONFIGS, Config.RENDER_ANIMATIONS, actual.renderEmote))
        val actualBas = BASDefinition(actual.renderEmote)
        BASDecoder().readLoop(actualBas, BufferReader(actualBasBytes))
        fun basSlots(bas: BASDefinition) = listOf(bas.standAnimation, bas.walkAnimation, bas.standTurn1, bas.standTurn2, bas.walkDir1, bas.walkDir2, bas.walkDir3)
        val animations = linkedMapOf<Int, Int>()
        for ((from, to) in basSlots(probe.bas).zip(basSlots(actualBas))) {
            require((from == -1) == (to == -1)) { "NPC $id BAS slots differ" }
            if (from < 0) continue
            val old = animations.putIfAbsent(from, to)
            require(old == null || old == to)
        }
        val expected = OsrsNpcConverter.convert(id, raw, models, animations, actual.renderEmote, preview = false)
        require(encode { with(NPCEncoder()) { it.encode(expected.npc) } }.contentEquals(actualBytes)) { "NPC $id native fields differ from donor conversion" }
        require(encode { with(BASEncoder()) { it.encode(expected.bas) } }.contentEquals(actualBasBytes)) { "NPC $id BAS differs from donor conversion" }
        verified[Triple(Index.NPCS, id ushr 7, id and 127)] = hash(actualBytes)
        verified[Triple(Index.CONFIGS, Config.RENDER_ANIMATIONS, actual.renderEmote)] = hash(actualBasBytes)
    }

    internal fun verifyNativeEffect(source: Cache, target: Cache, id: Int, verified: MutableMap<Triple<Int, Int, Int>, String>) {
        require(id in 0 until 5000)
        val closure = NativeClosure(source, target, verified)
        val spot = SpotAnimDefinition(id)
        SpotAnimDecoder().readLoop(spot, BufferReader(closure.identical(Index.SPOTANIMS, id ushr 8, id and 255)))
        closure.nativeModel(spot.modelId)
        if (spot.animationId >= 0) verifyNativeSequence(source, target, spot.animationId, verified)
    }

    internal fun verifyMaterial(source: Cache, target: Cache, id: Int, verified: MutableMap<Triple<Int, Int, Int>, String>) =
        NativeClosure(source, target, verified).material(id)

    internal fun verifyNativeBase(source: Cache, target: Cache, id: Int, verified: MutableMap<Triple<Int, Int, Int>, String>) {
        val closure = NativeClosure(source, target, verified)
        val bas = BASDefinition(id)
        BASDecoder().readLoop(bas, BufferReader(closure.identical(Index.CONFIGS, Config.RENDER_ANIMATIONS, id)))
        val sequences = listOf(bas.standAnimation, bas.standTurn1, bas.standTurn2, bas.walkAnimation,
            bas.walkDir1, bas.walkDir2, bas.walkDir3, bas.walkTurn1, bas.walkTurn2, bas.runAnimation,
            bas.runDir1, bas.runDir2, bas.runDir3, bas.runTurn1, bas.runTurn2, bas.teleportAnimation,
            bas.teleDir1, bas.teleDir2, bas.teleDir3, bas.teleTurn1, bas.teleTurn2) + (bas.randomStandSequences?.toList() ?: emptyList())
        sequences.filter { it >= 0 }.toSet().forEach { verifyNativeSequence(source, target, it, verified) }
    }

    internal fun verifyNativeSequence(source: Cache, target: Cache, id: Int, verified: MutableMap<Triple<Int, Int, Int>, String>) {
        val closure = NativeClosure(source, target, verified)
        val sequence = AnimationDefinition(id)
        AnimationDecoder().readLoop(sequence, BufferReader(closure.identical(Index.ANIMATIONS, id ushr 7, id and 127)))
        for (packed in ((sequence.frames ?: intArrayOf()) + (sequence.expressionFrames ?: intArrayOf())).toSet()) {
            val frame = AnimationFrameDefinition(packed)
            AnimationFrameDecoder().readLoop(frame, BufferReader(closure.identical(Index.ANIMATION_FRAMES, packed ushr 16, packed and 65535)))
            val base = AnimationBaseDefinition(frame.baseId)
            AnimationBaseDecoder().readLoop(base, BufferReader(closure.identical(Index.ANIMATION_SKELETONS, frame.baseId, 0)))
        }
        for (sound in sequence.sounds.orEmpty().filterNotNull().flatMap { it.toList() }.filter { it != 0 })
            closure.identical(Index.SYNTH_SOUNDS, sound ushr 8, 0)
        require(sequence.leftHandItem in setOf(-1, 65535) && sequence.rightHandItem in setOf(-1, 65535)) {
            "Native player equipment dependency on sequence $id requires a separate item audit"
        }
    }

    internal fun convertOsrsModel(source: Cache, target: Cache, origin: Int, native: Int,
                                  verified: MutableMap<Triple<Int, Int, Int>, String>): ModelDefinition {
        val raw = requireNotNull(source.data(Index.MODELS, origin))
        val mesh = if (raw.size == 18 && raw.all { it == 0.toByte() }) {
            ModelDecoder.read(1077, requireNotNull(target.data(Index.MODELS, 1077))).also { require(it.vertexCount == 0 && it.faceCount == 0) }.copy(id = native)
        } else ModelDecoder.read(native, raw)
        require(mesh.billboards.isNullOrEmpty() && mesh.particleEmitters.isNullOrEmpty() && mesh.particleEffectors.isNullOrEmpty()) {
            "OSRS model $origin has unaudited billboard/particle attachments"
        }
        val closure = NativeClosure(source, target, verified)
        return mesh.copy(faceTextures = mesh.faceTextures?.map { rawMaterial ->
            if (rawMaterial == (-1).toShort()) rawMaterial else {
                val material = GielenorVisualProfile.runtimeMaterial(rawMaterial.toInt() and 65535)
                closure.material(material)
                material.toShort()
            }
        }?.toShortArray())
    }

    private class NativeClosure(val source: Cache, val target: Cache, val verified: MutableMap<Triple<Int, Int, Int>, String>) {
        private val sourceMaterials by lazy { MaterialDecoder().load(source) }
        private val targetMaterials by lazy { MaterialDecoder().load(target) }
        private val seen = mutableSetOf<Int>()
        fun identical(index: Int, archive: Int, file: Int): ByteArray {
            val raw = requireNotNull(source.data(index, archive, file)) { "Missing donor native $index/$archive/$file" }
            require(raw.contentEquals(target.data(index, archive, file))) { "Divergent native dependency $index/$archive/$file" }
            verified[Triple(index, archive, file)] = hash(raw)
            return raw
        }
        fun material(id: Int) {
            if (!seen.add(id)) return
            require(sourceMaterials[id].defined && sourceMaterials[id] == targetMaterials[id]) { "Different material $id" }
            val graph = TextureDefinition(id)
            TextureDecoder().readLoop(graph, BufferReader(identical(Index.TEXTURES, id, 0)))
            for (operation in graph.operations) for (record in operation.opcodes) if (record.opcode == 0) {
                if (operation.type == 36) material(requireNotNull(record.value))
                if (operation.type in setOf(18, 39)) identical(Index.GRAPHICS, requireNotNull(record.value), 0)
            }
        }
        fun nativeModel(id: Int) {
            val mesh = ModelDecoder.read(id, identical(Index.MODELS, id, 0))
            require(mesh.particleEmitters.isNullOrEmpty() && mesh.particleEffectors.isNullOrEmpty()) { "Native effect model $id particle closure requires a separate audit" }
            mesh.faceTextures?.filter { it != (-1).toShort() }?.distinct()?.forEach { material(it.toInt() and 65535) }
            mesh.billboards?.forEach { attachment ->
                val billboard = BillboardType(attachment.billboardId)
                BillboardDecoder().readLoop(billboard, BufferReader(identical(Index.BILLBOARDS, 0, attachment.billboardId)))
                if (billboard.materialId >= 0) material(billboard.materialId)
            }
        }
    }
    private fun encode(block: (Writer) -> Unit) = BufferWriter(1 shl 20).also(block).toArray()
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
