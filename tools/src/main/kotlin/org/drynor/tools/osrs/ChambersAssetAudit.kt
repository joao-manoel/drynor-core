package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.NPCDefinition
import world.gregs.voidps.cache.definition.data.MapObject
import world.gregs.voidps.cache.definition.decoder.MapObjectDecoder
import world.gregs.voidps.cache.definition.decoder.NPCDecoder
import world.gregs.voidps.buffer.read.BufferReader
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Read-only donor fingerprint and bounded dependency discovery; never enables gameplay. */
internal object ChambersAssetAudit {
    private val regions = listOf(7951, 8207, 23955)
    // The donor constructs these actors at runtime, so static spawn inventories do not include them.
    private val actorCandidates = (27525..27606).toSet() + setOf(26766, 27519)

    fun run(sourcePath: Path, targetPath: Path, donorRoot: Path, output: Path, objectPlan: Path? = null) {
        require(!Files.exists(output)) { "Refusing to replace an existing audit: $output" }
        val sources = listOf("src/com/rs/game/player/content/raids/cox", "src/com/rs/game/npc/cox",
            "src/com/rs/game/npc/combat/impl/cox").flatMap { relative ->
            Files.walk(donorRoot.resolve(relative)).use { paths -> paths.filter { it.toString().endsWith(".java") }.toList() }
        } + listOf(donorRoot.resolve("src/com/rs/game/player/controllers/ChambersOfXericController.java"))
        val mapping = objectPlan?.let { path ->
            Json.parseToJsonElement(Files.readString(path)).jsonObject.getValue("sourceObjects").jsonArray.associate { entry ->
                entry.jsonObject.getValue("runtimeId").jsonPrimitive.int to entry.jsonObject.getValue("plannedTargetId").jsonPrimitive.int
            }
        }
        FileCache(sourcePath.toString(), writable = false).use { source ->
            FileCache(targetPath.toString(), writable = false).use { target ->
                val report = buildJsonObject {
                    put("schemaVersion", 1)
                    put("status", "read-only-discovery")
                    put("dependencyClosureComplete", false)
                    put("sourceCache", sourcePath.toString())
                    put("targetCache", targetPath.toString())
                    put("sourceLayout", "fixed-gielenor-layout")
                    if (objectPlan != null) put("objectPlanSha256", hash(Files.readAllBytes(objectPlan)))
                    put("sourceFiles", buildJsonArray { sources.sorted().forEach { path ->
                        add(buildJsonObject {
                            put("path", donorRoot.relativize(path).toString().replace('\\', '/'))
                            put("sha256", hash(Files.readAllBytes(path)))
                        })
                    } })
                    put("regions", buildJsonArray { regions.forEach { id ->
                        add(buildJsonObject {
                            put("region", id)
                            for (prefix in listOf("m", "l")) {
                                val name = "${prefix}${id ushr 8}_${id and 255}"
                                val sourceArchive = source.archiveId(Index.MAPS, name)
                                val targetArchive = target.archiveId(Index.MAPS, name)
                                put(name, buildJsonObject {
                                    put("sourceArchive", sourceArchive)
                                    put("targetArchive", targetArchive)
                                    source.data(Index.MAPS, sourceArchive, 0)?.let { put("sourceSha256", hash(it)) }
                                    if (targetArchive >= 0) target.data(Index.MAPS, targetArchive, 0)?.let { put("targetSha256", hash(it)) }
                                })
                            }
                        })
                    } })
                    put("actorCandidates", buildJsonArray { actorCandidates.sorted().forEach { id ->
                        val bytes = source.data(Index.NPCS, id ushr 7, id and 127) ?: return@forEach
                        val nativeBytes = target.data(Index.NPCS, id ushr 7, id and 127)
                        add(buildJsonObject {
                            put("sourceNpc", id)
                            put("sourceSha256", hash(bytes))
                            put("targetOccupied", nativeBytes != null)
                            if (nativeBytes != null) {
                                val npc = NPCDefinition(id)
                                NPCDecoder().readLoop(npc, BufferReader(nativeBytes))
                                put("targetName", npc.name)
                                put("targetSha256", hash(nativeBytes))
                            }
                            val deps = OsrsNpcDependencies.parse(bytes)
                            if (deps.morphs.isEmpty()) {
                                val metadata = OsrsNpcConverter.convert(id, bytes,
                                    deps.models.associate { (it + 200_000) to (it + 200_000) },
                                    deps.animations.associate { (it + 20_000) to (it + 20_000) }, 0, preview = true)
                                put("sourceName", metadata.npc.name)
                            }
                            put("models", JsonArray(deps.models.sorted().map(::JsonPrimitive)))
                            put("animations", JsonArray(deps.animations.sorted().map(::JsonPrimitive)))
                            put("textures", JsonArray(deps.textures.sorted().map(::JsonPrimitive)))
                            put("morphs", JsonArray(deps.morphs.sorted().map(::JsonPrimitive)))
                        })
                    } })
                    if (mapping != null) put("scenePlacements", buildJsonArray { regions.forEach { region ->
                        val name = "l${region ushr 8}_${region and 255}"
                        val original = placements(requireNotNull(source.data(Index.MAPS, name)), region)
                        val installed = placements(requireNotNull(target.data(Index.MAPS, name)), region)
                        val expected = original.map { obj -> MapObject(mapping.getValue(obj.id + 100_000), obj.x, obj.y, obj.level, obj.shape, obj.rotation).packed }.sorted()
                        val actual = installed.map { it.packed }.sorted()
                        val missingDefinitions = installed.map { it.id }.distinct().filter {
                            target.data(Index.OBJECTS, it ushr 8, it and 255) == null
                        }
                        add(buildJsonObject {
                            put("region", region)
                            put("sourcePlacements", original.size)
                            put("installedPlacements", installed.size)
                            put("matchesGlobalObjectPlan", expected == actual)
                            put("missingNativeDefinitions", JsonArray(missingDefinitions.map(::JsonPrimitive)))
                            put("notInstalledFromOriginalPlan", JsonArray((expected.toSet() - actual.toSet()).sorted().map(::JsonPrimitive)))
                            put("differentInstalledPlacements", JsonArray((actual.toSet() - expected.toSet()).sorted().map(::JsonPrimitive)))
                        })
                    } })
                    put("unresolved", JsonArray(listOf(
                        "Candidate interval includes non-actors; classify each ID against donor constructors and transforms.",
                        "Dynamic scenery, spots/projectiles, combat sequences/sounds, item closures and custom overrides remain to audit.",
                        "Landscape placement bytes require the installed Zeah object mapping, not donor IDs.",
                        "Donor custom interfaces must be remapped after destination interface inventory."
                    ).map(::JsonPrimitive)))
                }
                Files.createDirectories(output.toAbsolutePath().parent)
                Files.writeString(output, Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), report),
                    java.nio.file.StandardOpenOption.CREATE_NEW)
                println("Chambers discovery: ${sources.size} source files, ${regions.size} regions; report=$output")
            }
        }
    }

    private fun placements(bytes: ByteArray, region: Int): List<MapObject> {
        val result = mutableListOf<MapObject>()
        val decoder = object : MapObjectDecoder() {
            override fun add(objectId: Int, localX: Int, localY: Int, level: Int, shape: Int, rotation: Int, regionTileX: Int, regionTileY: Int) {
                result.add(MapObject(objectId, localX, localY, level, shape, rotation))
            }
        }
        val end = decoder.decode(bytes, ByteArray(16384), region ushr 8, region and 255)
        check(bytes.drop(end).all { it == 0.toByte() })
        return result
    }

    private fun hash(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }
}
