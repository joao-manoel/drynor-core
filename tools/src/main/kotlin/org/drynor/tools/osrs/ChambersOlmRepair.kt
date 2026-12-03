package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.ObjectDefinition
import world.gregs.voidps.cache.definition.decoder.ModelDecoder
import world.gregs.voidps.cache.definition.decoder.ObjectDecoder
import world.gregs.voidps.cache.definition.encoder.ModelEncoder
import world.gregs.voidps.cache.definition.encoder.ObjectEncoder
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Repairs only the first CoX Olm package, with exact installed-payload ownership checks. */
internal object ChambersOlmRepair {
    fun run(sourcePath: Path, targetPath: Path, installed: Path, bindings: Path, output: Path, install: Boolean) {
        require(!Files.exists(output))
        val json = Json.parseToJsonElement(Files.readString(bindings)).jsonObject
        fun mapping(key: String) = json.getValue(key).jsonArray.associate {
            it.jsonObject.getValue("source").jsonPrimitive.int to it.jsonObject.getValue("target").jsonPrimitive.int
        }
        val oldObjects = mapping("objects")
        val dynamic = setOf(129880, 129881, 129883, 129884, 129886, 129887)
        val before = mutableMapOf<Pair<Int, Int>, String>()
        val assets = mutableListOf<InfernoAssetWriter.Asset>()
        val repairedModels = mutableMapOf<Int, ByteArray>()
        val modelAliases = mutableMapOf<Int, Int>()
        lateinit var objects: Map<Int, Int>
        FileCache(sourcePath.toString(), writable = false).use { source ->
            FileCache(targetPath.toString(), writable = false).use { target ->
                val occupied = target.archiveIds(Index.OBJECTS).flatMap { archive ->
                    target.files(Index.OBJECTS, archive).map { (archive shl 8) or it }
                }.toSet()
                val reserved = ChambersOlmAssets.reservedObjectIds()
                var nextModel = target.lastArchiveId(Index.MODELS) + 1
                objects = ChambersOlmAssets.objectIds(dynamic, occupied + reserved) + oldObjects.filterKeys { it !in dynamic }
                check(dynamic.all { objects.getValue(it) < 100000 && objects.getValue(it) !in reserved })
                for (origin in dynamic.sorted()) {
                    val old = oldObjects.getValue(origin)
                    val current = requireNotNull(target.data(Index.OBJECTS, old ushr 8, old and 255))
                    check(current.contentEquals(Files.readAllBytes(installed.resolve("16-${old ushr 8}-${old and 255}.bin"))))
                    val definition = ObjectDefinition(old).also { ObjectDecoder().readLoop(it, BufferReader(current)) }
                    val deps = OsrsObjectDependencies.parse(requireNotNull(source.data(Index.OBJECTS, origin ushr 8, origin and 255)))
                    val rawModels = deps.models.map { it + 200000 }.toSet()
                    val variants = requireNotNull(definition.modelIds)
                    for ((row, models) in variants.withIndex()) for ((slot, native) in models.withIndex()) {
                        val oldBytes = requireNotNull(target.data(Index.MODELS, native, 0))
                        check(oldBytes.contentEquals(Files.readAllBytes(installed.resolve("7-$native-0.bin"))))
                        val oldMesh = ModelDecoder.read(native, oldBytes)
                        val raw = rawModels.map { ModelDecoder.read(it, requireNotNull(source.data(Index.MODELS, it, 0))) }
                            .single { it.vertexCount == oldMesh.vertexCount && it.faceCount == oldMesh.faceCount &&
                                it.vertexX.contentEquals(oldMesh.vertexX) && it.vertexZ.contentEquals(oldMesh.vertexZ) }
                        check(raw.faceA.contentEquals(oldMesh.faceA) && raw.faceB.contentEquals(oldMesh.faceB) && raw.faceC.contentEquals(oldMesh.faceC))
                        val shape = requireNotNull(definition.modelTypes)[row].toInt()
                        val previousOffset = (if (shape == 22) -4 else 1) - slot
                        check(raw.vertexY.indices.all { oldMesh.vertexY[it] == raw.vertexY[it] + previousOffset })
                        val offset = ChambersOlmAssets.modelYOffset(origin, shape, slot)
                        val newModel = modelAliases.getOrPut(native) { nextModel++ }
                        check(target.data(Index.MODELS, newModel, 0) == null)
                        val fixed = oldMesh.copy(id = newModel, vertexY = IntArray(raw.vertexCount) { raw.vertexY[it] + offset }, vertexFlags = null)
                        val bytes = ModelEncoder.encode(fixed)
                        val readback = ModelDecoder.read(newModel, bytes)
                        check(readback.vertexY.contentEquals(fixed.vertexY) && readback.faceA.contentEquals(raw.faceA) &&
                            readback.faceB.contentEquals(raw.faceB) && readback.faceC.contentEquals(raw.faceC) &&
                            readback.vertexSkins.contentEquals(raw.vertexSkins) && readback.faceSkins.contentEquals(raw.faceSkins))
                        val previous = repairedModels.putIfAbsent(newModel, bytes)
                        check(previous == null || previous.contentEquals(bytes))
                        models[slot] = newModel
                    }
                    val targetId = objects.getValue(origin)
                    val renamed = definition.copy(id = targetId)
                    val buffer = BufferWriter(1 shl 20)
                    with(ObjectEncoder()) { buffer.encode(renamed) }
                    val bytes = buffer.toArray()
                    val decoded = ObjectDefinition(targetId).also { ObjectDecoder().readLoop(it, BufferReader(bytes)) }
                    check(decoded.modelIds.contentDeepEquals(definition.modelIds))
                    assets += InfernoAssetWriter.Asset(Index.OBJECTS, targetId ushr 8, targetId and 255, bytes)
                }
                repairedModels.forEach { (id, bytes) -> assets += InfernoAssetWriter.Asset(Index.MODELS, id, 0, bytes) }
                for (index in target.indices()) for (archive in target.archiveIds(index))
                    before[index to archive] = hash(requireNotNull(target.container(index, archive)))
            }
        }
        Files.createDirectory(output)
        for (asset in assets) Files.write(output.resolve("${asset.index}-${asset.archive}-${asset.file}.bin"), asset.bytes)
        val updated = JsonObject(json + ("objects" to JsonArray(objects.toSortedMap().map { (source, target) ->
            buildJsonObject { put("source", source); put("target", target) }
        })))
        Files.writeString(output.resolve("olm-visuals.json"), Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), updated))
        if (install) {
            InfernoAssetWriter.write(targetPath, assets)
            FileCache(targetPath.toString(), writable = false).use { target ->
                for (asset in assets) check(asset.bytes.contentEquals(target.data(asset.index, asset.archive, asset.file)))
                val changed = assets.map { it.index to it.archive }.toSet()
                for ((address, checksum) in before) if (address !in changed)
                    check(checksum == hash(requireNotNull(target.container(address.first, address.second)))) { "Unrelated archive changed: $address" }
            }
        }
        Files.writeString(output.resolve("repair-report.json"), Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), buildJsonObject {
            put("assets", assets.size); put("models", repairedModels.size); put("installed", install)
            put("previousGroups", before.size); put("reservedClientMappingsExcluded", true)
            put("oldObjectAliasesPreserved", true); put("originalModelsPreserved", true); put("donorOlmYOffset", -2)
        }))
        println("Olm repair: ${assets.size} assets, ${repairedModels.size} owned models, ${before.size} prior groups checked; installed=$install")
    }
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
