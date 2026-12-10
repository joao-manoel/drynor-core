package org.drynor.tools.cache

import org.drynor.core.cache.NPCDefinitions
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.cache.definition.data.ObjectDefinition
import world.gregs.voidps.cache.definition.decoder.ObjectDecoder
import org.drynor.core.clan.ClanVarLayout
import org.drynor.core.clan.citadel.CacheCitadelTables
import org.drynor.core.clan.citadel.CitadelLandmark
import org.drynor.core.clan.citadel.CitadelPacking
import org.drynor.core.clan.citadel.CitadelRules
import org.drynor.core.gameval.gen.Npc
import org.drynor.core.gameval.gen.Interface
import org.drynor.core.gameval.gen.Varc
import org.drynor.core.gameval.gen.Varp
import org.drynor.core.gameval.gen.Varbitclan
import org.drynor.core.map.RegionLoader
import org.drynor.core.map.MapXteas
import org.drynor.core.model.Clan
import world.gregs.voidps.cache.Cache

/** Read-only native definition/map probe; creates neither an instance nor player/database state. */
fun runCitadelCacheCheck(cache: Cache) {
    check(MapXteas.load("../drynor-world-server/data/map/xteaKeys.json"))
    val clan = Clan(name = "Cache probe", leaderUsername = "probe")
    CitadelRules.found(clan, emptyList(), language = 0)
    val packed = CitadelPacking.pack(clan.citadel)
    val tier = ClanVarLayout.cache.of(Varbitclan.clan_stronghold_tier)
    check(tier.read(packed[tier.baseVar] ?: 0) == 1)
    var totalObjects = 0
    for (layout in 0..3) {
        val arrival = requireNotNull(CacheCitadelTables.landmarkArrival(layout, 1, CitadelLandmark.PORTAL))
        check(arrival.x in 0..127 && arrival.y in 0..127 && arrival.level in 0..3)
        val squareX = 61 + 8 * layout
        val squareY = 64 + 2 * (7 - 1)
        var objects = 0
        for (x in squareX..squareX + 1) for (y in squareY..squareY + 1) {
            val region = requireNotNull(RegionLoader.loadRegion(cache, x, y)) { "Missing citadel terrain $x,$y" }
            objects += region.objects.size
        }
        check(objects > 0) { "Missing citadel objects for layout $layout" }
        totalObjects += objects
        println("Citadel layout $layout tier 1: $objects objects; portal ${arrival.x},${arrival.y},${arrival.level}")
    }
    val checkedLocations = hashSetOf<Int>()
    fun checkLocation(id: Int) {
        if (id < 0 || !checkedLocations.add(id)) return
        val decoder = ObjectDecoder()
        val data = requireNotNull(cache.data(16, decoder.getArchive(id), decoder.getFile(id))) {
            "Missing habitat object definition $id"
        }
        val location = ObjectDefinition(id)
        decoder.readLoop(location, BufferReader(data))
        location.modelIds?.forEach { models -> models.forEach { model ->
            if (model >= 0) check(cache.data(7, model) != null) { "Missing habitat model $model for object $id" }
        } }
        location.transforms?.forEach(::checkLocation)
    }
    for (x in 93..109) {
        val atlas = requireNotNull(RegionLoader.loadRegion(cache, x, 63)) { "Missing avatar habitat atlas $x,63" }
        atlas.objects.forEach { checkLocation(it.id) }
        check(atlas.objects.isNotEmpty()) { "Missing avatar habitat objects $x,63" }
        check((0 until 64).any { tx -> (0 until 64).any { ty ->
            val tile = RegionLoader.getTileInfo(atlas.tiles, tx, ty, 0)
            tile.overlayId != 0 || tile.underlayId != 0
        } }) { "Empty avatar habitat terrain $x,63" }
    }
    println("All 17 avatar habitat atlas regions contain terrain and objects; ${checkedLocations.size} object definitions and their models verified")
    for (id in listOf(Interface.clan_avatar_customise, Interface.clan_avatar_info,
        Interface.clan_avatar_buff_select, Interface.clan_avatar_buff_slots)) {
        check(cache.files(3, id).isNotEmpty()) { "Missing native avatar interface $id" }
    }
    for (id in listOf(Varc.clan_avatar_lifepoints, Varc.clan_avatar_lifepoints_max, Varc.clan_avatar_resource,
        Varc.clan_avatar_resource_gathered, Varc.clan_avatar_resource_target, Varc.clan_avatar_active_buff)) {
        check(cache.data(2, 19, id) != null) { "Missing native avatar varc $id" }
    }
    for (id in listOf(Varp.clan_avatar_buffs, Varp.clan_avatar_buffs_2, Varp.clan_avatar_parts,
        Varp.clan_avatar_parts_2, Varp.clan_avatar_settings)) {
        check(cache.data(2, 16, id) != null) { "Missing native avatar varp $id" }
    }
    println("Native avatar appearance, buff slots, buff selection and information interfaces present")
    val npc = NPCDefinitions.getDefs(Npc.clan_avatar)
    check(npc.name == "Clan avatar" && npc.renderEmote >= 0)
    check(cache.data(2, 32, npc.renderEmote) != null)
    println("Native avatar ${npc.id}: BAS ${npc.renderEmote}; ${npc.modelIds?.size} body model slots")
    runCitadelCompletionAssets(cache)
    println("Citadel cache checks passed: $totalObjects island objects, native tier packing and avatar definition")
}


private fun runCitadelCompletionAssets(cache: Cache) {
    val manifest = java.nio.file.Path.of("../DOCS/upstream/CITADEL-COMPLETION-ASSET-INVENTORY-2026-12-10.json")
    val catalog = kotlinx.serialization.json.Json.parseToJsonElement(java.nio.file.Files.readString(manifest)) as kotlinx.serialization.json.JsonObject
    val indices = mapOf("Loc" to 16, "Npc" to 18, "Seq" to 20, "Spotanim" to 21, "Model" to 7, "Obj" to 19,
        "Bas" to 2, "Enum" to 17, "Param" to 2, "Varp" to 2, "Varbit" to 22, "Varc" to 2)
    val configGroups = mapOf("Bas" to 32, "Param" to 11, "Varp" to 16, "Varc" to 19)
    val missing = mutableListOf<String>()
    val assets = mutableListOf<org.drynor.tools.osrs.InfernoAssetWriter.Asset>()
    for ((kind, entries) in catalog) for ((name, value) in entries as kotlinx.serialization.json.JsonObject) {
        val id = value.toString().toInt()
        if (kind == "Interface") {
            if (cache.archiveIds(3).none { it == id }) missing += "$kind.$name=$id"
            continue
        }
        val index = indices.getValue(kind)
        val shift = when (kind) { "Loc", "Obj", "Spotanim", "Enum" -> 8; "Npc", "Seq" -> 7; "Varbit" -> 10; else -> 0 }
        val archive = configGroups[kind] ?: (id ushr shift)
        val file = if (kind in configGroups) id else if (shift == 0) 0 else id and ((1 shl shift) - 1)
        val bytes = cache.data(index, archive, file)
        if (bytes == null) missing += "$kind.$name=$id ($index/$archive/$file)"
        else if (kind in setOf("Loc", "Npc", "Seq", "Spotanim")) assets += org.drynor.tools.osrs.InfernoAssetWriter.Asset(index, archive, file, bytes)
    }
    check(missing.isEmpty()) { "Missing Citadel completion assets:\n" + missing.joinToString("\n") }
    validateCitadelAssets(assets, cache)
    for ((x, y) in listOf(63 to 60, 64 to 60, 63 to 61, 64 to 61) + (73..77).map { it to 62 }) {
        val region = requireNotNull(RegionLoader.loadRegion(cache, x, y)) { "Missing activity map $x,$y" }
        region.objects.forEach { obj ->
            val decoder = ObjectDecoder()
            check(cache.data(16, decoder.getArchive(obj.id), decoder.getFile(obj.id)) != null) { "Missing activity object ${obj.id} in $x,$y" }
        }
    }
    println("Citadel completion asset inventory verified: battlefield, theatre, keep, decor, noticeboard and habitat")
}
