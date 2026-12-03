package org.drynor.tools.osrs

import java.lang.reflect.Proxy
import kotlin.test.*
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.buffer.write.Writer
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.*
import world.gregs.voidps.cache.definition.decoder.*
import world.gregs.voidps.cache.definition.encoder.*

class ChambersNativeAnimationsTest {
    @Test fun divergentNativeSkeletonGetsPrivateClosureWithoutBlockingTheNextImport() {
        val source = mapOf(
            Triple(Index.ANIMATIONS, 0, 1) to encode { with(AnimationEncoder()) { it.encode(AnimationDefinition(1, durations = intArrayOf(5), frames = intArrayOf(1 shl 16))) } },
            Triple(Index.ANIMATION_FRAMES, 1, 0) to encode { with(AnimationFrameEncoder()) { it.encode(AnimationFrameDefinition(1 shl 16, 0, flags = intArrayOf(1), values = intArrayOf(0))) } },
            Triple(Index.ANIMATION_SKELETONS, 0, 0) to encode { with(AnimationBaseEncoder()) { it.encode(AnimationBaseDefinition(0,
                intArrayOf(1), intArrayOf(0), intArrayOf(65535), arrayOf(intArrayOf(0)))) } },
        )
        val baseline = source.keys.associateWith { byteArrayOf(0) }
        val plan = ChambersNativeAnimations.plan(cache(source), cache(baseline), setOf(1), emptySet(), emptyList(),
            { index, archive, file -> source.getValue(Triple(index, archive, file)) }, mutableMapOf())
        val sequenceAsset = plan.assets.single { it.index == Index.ANIMATIONS }
        val sequence = AnimationDefinition(plan.sequences.getValue(1))
        AnimationDecoder().readLoop(sequence, BufferReader(sequenceAsset.bytes))
        val frameAsset = plan.assets.single { it.index == Index.ANIMATION_FRAMES }
        assertEquals((frameAsset.archive shl 16) or frameAsset.file, sequence.frames!!.single())
        val frame = AnimationFrameDefinition(sequence.frames!!.single())
        AnimationFrameDecoder().readLoop(frame, BufferReader(frameAsset.bytes))
        val skeleton = plan.assets.single { it.index == Index.ANIMATION_SKELETONS }
        assertEquals(skeleton.archive, frame.baseId)
        assertNotEquals(0, frame.baseId)
        assertTrue(skeleton.archive < 65535)
        val next = DeterministicIds.plan(setOf(frameAsset.archive), baseline.keys.filter { it.first == Index.ANIMATION_FRAMES }.map { it.second }.toSet() + frameAsset.archive)
        assertTrue(next.values.all { it < 65535 })
        assertContentEquals(byteArrayOf(0), baseline.getValue(Triple(Index.ANIMATION_SKELETONS, 0, 0)))
    }
    private fun encode(block: (Writer) -> Unit) = BufferWriter(4096).also(block).toArray()
    private fun cache(data: Map<Triple<Int, Int, Int>, ByteArray>): Cache = Proxy.newProxyInstance(Cache::class.java.classLoader,
        arrayOf(Cache::class.java)) { _, method, args -> when (method.name) {
            "data" -> data[Triple(args[0] as Int, args[1] as Int, args[2] as Int)]
            "archiveIds" -> data.keys.filter { it.first == args[0] }.map { it.second }.distinct().sorted().toIntArray()
            "files" -> data.keys.filter { it.first == args[0] && it.second == args[1] }.map { it.third }.sorted().toIntArray()
            "close" -> null
            else -> error("Unexpected cache method ${method.name}")
        } } as Cache
}
