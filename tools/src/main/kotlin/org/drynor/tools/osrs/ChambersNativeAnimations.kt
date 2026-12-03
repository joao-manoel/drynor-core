package org.drynor.tools.osrs

import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.buffer.write.Writer
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.Config
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.*
import world.gregs.voidps.cache.definition.decoder.*
import world.gregs.voidps.cache.definition.encoder.*

/** Donor native sequences may share a number while using a different skeleton. Copy their full closure. */
internal object ChambersNativeAnimations {
    data class Result(val sequences: Map<Int, Int>, val bases: Map<Int, Int>, val assets: List<InfernoAssetWriter.Asset>)
    fun plan(source: Cache, target: Cache, sequences: Set<Int>, bases: Set<Int>, reserved: List<InfernoAssetWriter.Asset>,
             read: (Int, Int, Int) -> ByteArray, verified: MutableMap<Triple<Int, Int, Int>, String>): Result {
        if (sequences.isEmpty() && bases.isEmpty()) return Result(emptyMap(), emptyMap(), emptyList())
        val render = bases.associateWith { id -> BASDefinition(id).also {
            BASDecoder().readLoop(it, BufferReader(read(Index.CONFIGS, Config.RENDER_ANIMATIONS, id)))
        } }
        val ids = sequences + render.values.flatMap(::sequences)
        val definitions = ids.sorted().associateWith { id -> AnimationDefinition(id).also {
            require(id < 20000)
            AnimationDecoder().readLoop(it, BufferReader(read(Index.ANIMATIONS, id ushr 7, id and 127)))
            require(it.leftHandItem in setOf(-1, 65535) && it.rightHandItem in setOf(-1, 65535)) { "Unaudited native equipment override $id" }
            // Verifying sounds independently preserves them without borrowing divergent transforms.
            for (sound in it.sounds.orEmpty().filterNotNull().flatMap { row -> row.toList() }.filter { sound -> sound != 0 }) {
                val raw = read(Index.SYNTH_SOUNDS, sound ushr 8, 0)
                require(raw.contentEquals(target.data(Index.SYNTH_SOUNDS, sound ushr 8))) { "Divergent sequence sound $sound" }
                verified[Triple(Index.SYNTH_SOUNDS, sound ushr 8, 0)] = java.security.MessageDigest.getInstance("SHA-256").digest(raw).joinToString("") { byte -> "%02x".format(byte) }
            }
        } }
        val frameIds = definitions.values.flatMap { ((it.frames ?: intArrayOf()) + (it.expressionFrames ?: intArrayOf())).toList() }.toSet()
        val frames = frameIds.associateWith { packed -> AnimationFrameDefinition(packed).also {
            AnimationFrameDecoder().readLoop(it, BufferReader(read(Index.ANIMATION_FRAMES, packed ushr 16, packed and 65535)))
        } }
        fun allocate(index: Int, shift: Int?, origins: Set<Int>, ceiling: Int = 65534): Map<Int, Int> {
            val occupied = if (shift == null) target.archiveIds(index).toSet() else target.archiveIds(index).flatMap { archive ->
                target.files(index, archive).map { file -> (archive shl shift) or file }
            }.toSet()
            val booked = reserved.filter { it.index == index }.map { if (shift == null) it.archive else (it.archive shl shift) or it.file }.toSet()
            // Do not occupy the ushort ceiling: later OSRS imports allocate above their high-water mark.
            val free = (1..ceiling).filter { it !in occupied && it !in booked }.iterator()
            return origins.sorted().associateWith { check(free.hasNext()); free.next() }
        }
        val sequenceMap = allocate(Index.ANIMATIONS, 7, ids)
        val frameMap = allocate(Index.ANIMATION_FRAMES, null, frameIds.map { it ushr 16 }.toSet())
        val skeletonMap = allocate(Index.ANIMATION_SKELETONS, null, frames.values.map { it.baseId }.toSet(), 65535)
        val occupiedBas = target.files(Index.CONFIGS, Config.RENDER_ANIMATIONS).toSet()
        val reservedBas = reserved.filter { it.index == Index.CONFIGS && it.archive == Config.RENDER_ANIMATIONS }.map { it.file }.toSet()
        val freeBas = (1..65534).filter { it !in occupiedBas && it !in reservedBas }.iterator()
        val basMap = bases.sorted().associateWith { check(freeBas.hasNext()); freeBas.next() }
        val result = mutableListOf<InfernoAssetWriter.Asset>()
        for ((origin, id) in skeletonMap) {
            val base = AnimationBaseDefinition(id)
            AnimationBaseDecoder().readLoop(base, BufferReader(read(Index.ANIMATION_SKELETONS, origin, 0)))
            val bytes = encode { with(AnimationBaseEncoder()) { it.encode(base) } }
            val decoded = AnimationBaseDefinition(id)
            AnimationBaseDecoder().readLoop(decoded, BufferReader(bytes)); check(decoded == base)
            result += InfernoAssetWriter.Asset(Index.ANIMATION_SKELETONS, id, 0, bytes)
        }
        for ((packed, frame) in frames) {
            val archive = frameMap.getValue(packed ushr 16)
            val converted = frame.copy(id = (archive shl 16) or (packed and 65535), baseId = skeletonMap.getValue(frame.baseId))
            val bytes = encode { with(AnimationFrameEncoder()) { it.encode(converted) } }
            val decoded = AnimationFrameDefinition(converted.id)
            AnimationFrameDecoder().readLoop(decoded, BufferReader(bytes)); check(decoded == converted)
            result += InfernoAssetWriter.Asset(Index.ANIMATION_FRAMES, archive, packed and 65535, bytes)
        }
        for ((origin, id) in sequenceMap) {
            fun remap(frames: IntArray?) = frames?.map { (frameMap.getValue(it ushr 16) shl 16) or (it and 65535) }?.toIntArray()
            val original = definitions.getValue(origin)
            val converted = original.copy(id = id, frames = remap(original.frames), expressionFrames = remap(original.expressionFrames))
            val bytes = encode { with(AnimationEncoder()) { it.encode(converted) } }
            val decoded = AnimationDefinition(id)
            AnimationDecoder().readLoop(decoded, BufferReader(bytes)); check(decoded == converted)
            result += InfernoAssetWriter.Asset(Index.ANIMATIONS, id ushr 7, id and 127, bytes)
        }
        for ((origin, id) in basMap) {
            val converted = remap(render.getValue(origin), id, sequenceMap)
            val bytes = encode { with(BASEncoder()) { it.encode(converted) } }
            val decoded = BASDefinition(id)
            BASDecoder().readLoop(decoded, BufferReader(bytes)); check(decoded == converted)
            result += InfernoAssetWriter.Asset(Index.CONFIGS, Config.RENDER_ANIMATIONS, id, bytes)
        }
        return Result(sequenceMap, basMap, result)
    }
    private fun sequences(b: BASDefinition) = listOf(b.standAnimation, b.standTurn1, b.standTurn2, b.walkAnimation,
        b.walkDir1, b.walkDir2, b.walkDir3, b.walkTurn1, b.walkTurn2, b.runAnimation, b.runDir1, b.runDir2, b.runDir3,
        b.runTurn1, b.runTurn2, b.teleportAnimation, b.teleDir1, b.teleDir2, b.teleDir3, b.teleTurn1, b.teleTurn2)
        .plus(b.randomStandSequences?.toList() ?: emptyList()).filter { it >= 0 }
    private fun remap(b: BASDefinition, id: Int, map: Map<Int, Int>): BASDefinition {
        fun a(id: Int) = if (id < 0) id else map.getValue(id)
        return b.copy(id = id, standAnimation = a(b.standAnimation), standTurn1 = a(b.standTurn1), standTurn2 = a(b.standTurn2),
            walkAnimation = a(b.walkAnimation), walkDir1 = a(b.walkDir1), walkDir2 = a(b.walkDir2), walkDir3 = a(b.walkDir3),
            walkTurn1 = a(b.walkTurn1), walkTurn2 = a(b.walkTurn2), runAnimation = a(b.runAnimation), runDir1 = a(b.runDir1),
            runDir2 = a(b.runDir2), runDir3 = a(b.runDir3), runTurn1 = a(b.runTurn1), runTurn2 = a(b.runTurn2),
            teleportAnimation = a(b.teleportAnimation), teleDir1 = a(b.teleDir1), teleDir2 = a(b.teleDir2), teleDir3 = a(b.teleDir3),
            teleTurn1 = a(b.teleTurn1), teleTurn2 = a(b.teleTurn2), randomStandSequences = b.randomStandSequences?.map(::a)?.toIntArray())
    }
    private fun encode(block: (Writer) -> Unit) = BufferWriter(1 shl 20).also(block).toArray()
}
