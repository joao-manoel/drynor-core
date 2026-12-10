package org.drynor.tools.cache

import org.drynor.tools.osrs.InfernoAssetWriter
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.definition.data.AnimationBaseDefinition
import world.gregs.voidps.cache.definition.data.AnimationDefinition
import world.gregs.voidps.cache.definition.data.AnimationFrameDefinition
import world.gregs.voidps.cache.definition.data.BASDefinition
import world.gregs.voidps.cache.definition.data.NPCDefinition
import world.gregs.voidps.cache.definition.data.ObjectDefinition
import world.gregs.voidps.cache.definition.decoder.ObjectDecoder
import world.gregs.voidps.cache.definition.decoder.AnimationBaseDecoder
import world.gregs.voidps.cache.definition.decoder.AnimationDecoder
import world.gregs.voidps.cache.definition.decoder.AnimationFrameDecoder
import world.gregs.voidps.cache.definition.decoder.BASDecoder
import world.gregs.voidps.cache.definition.decoder.NPCDecoder

/** Resolves selected NPC -> BAS -> sequence -> frame -> skeleton chains against the overlay. */
internal fun validateCitadelAssets(assets: List<InfernoAssetWriter.Asset>, cache: Cache) {
    val overlay = assets.associateBy { Triple(it.index, it.archive, it.file) }
    fun bytes(index: Int, archive: Int, file: Int = 0): ByteArray =
        overlay[Triple(index, archive, file)]?.bytes ?: requireNotNull(cache.data(index, archive, file)) {
            "Missing content dependency $index/$archive/$file"
        }
    val checked = hashSetOf<Int>()
    fun sequence(id: Int) {
        if (id < 0 || !checked.add(id)) return
        val decoder = AnimationDecoder()
        val seq = AnimationDefinition(id)
        decoder.readLoop(seq, BufferReader(bytes(20, decoder.getArchive(id), decoder.getFile(id))))
        for (frameId in ((seq.frames ?: intArrayOf()) + (seq.expressionFrames ?: intArrayOf())).filter { it >= 0 }) {
            val frame = AnimationFrameDefinition(frameId)
            AnimationFrameDecoder().readLoop(frame, BufferReader(bytes(0, frameId ushr 16, frameId and 65535)))
            val base = AnimationBaseDefinition(frame.baseId)
            AnimationBaseDecoder().readLoop(base, BufferReader(bytes(1, frame.baseId)))
            require(frame.flags.size <= base.types.size) { "Frame $frameId exceeds skeleton ${base.id}" }
        }
    }
    for (asset in assets.filter { it.index == 21 }) {
        val spot = world.gregs.voidps.cache.definition.data.SpotAnimDefinition((asset.archive shl 8) or asset.file)
        world.gregs.voidps.cache.definition.decoder.SpotAnimDecoder().readLoop(spot, BufferReader(asset.bytes))
        bytes(7, spot.modelId)
        sequence(spot.animationId)
    }
    val checkedObjects = hashSetOf<Int>()
    fun location(id: Int) {
        if (id < 0 || !checkedObjects.add(id)) return
        val decoder = ObjectDecoder()
        val obj = ObjectDefinition(id)
        decoder.readLoop(obj, BufferReader(bytes(16, decoder.getArchive(id), decoder.getFile(id))))
        obj.modelIds?.forEach { group -> group.forEach { if (it >= 0) bytes(7, it) } }
        obj.animations?.forEach(::sequence)
        obj.transforms?.forEach(::location)
    }
    for (asset in assets.filter { it.index == 16 }) location((asset.archive shl 8) or asset.file)
    for (asset in assets.filter { it.index == 20 }) sequence((asset.archive shl 7) or asset.file)
    for (asset in assets.filter { it.index == 18 }) {
        val npc = NPCDefinition((asset.archive shl 7) or asset.file)
        NPCDecoder().readLoop(npc, BufferReader(asset.bytes))
        npc.modelIds?.forEach { if (it >= 0) bytes(7, it) }
        if (npc.renderEmote < 0) continue
        val bas = BASDefinition(npc.renderEmote)
        BASDecoder().readLoop(bas, BufferReader(bytes(2, 32, npc.renderEmote)))
        listOf(bas.standAnimation, bas.standTurn1, bas.standTurn2, bas.walkAnimation, bas.walkDir1, bas.walkDir2,
            bas.walkDir3, bas.walkTurn1, bas.walkTurn2, bas.runAnimation, bas.runDir1, bas.runDir2, bas.runDir3,
            bas.runTurn1, bas.runTurn2, bas.teleportAnimation, bas.teleDir1, bas.teleDir2, bas.teleDir3,
            bas.teleTurn1, bas.teleTurn2).forEach(::sequence)
    }
}
