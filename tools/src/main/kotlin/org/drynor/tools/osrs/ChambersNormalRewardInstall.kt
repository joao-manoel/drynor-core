package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Explicit offline promotion of a previously reviewed ten-file Normal reward stage. */
internal object ChambersNormalRewardInstall {
    fun run(targetPath: Path, stage: Path, report: Path) {
        require(!Files.exists(report))
        val manifest = Json.parseToJsonElement(Files.readString(stage.resolve("manifest.json"))).jsonObject
        require(manifest.getValue("scope").jsonPrimitive.content == "chambers-normal-reward-additions")
        require(manifest.getValue("sourceGitBaseline").jsonPrimitive.content == "6a12222faabd02fd23a8453b5ce62b6eeb9e8ebb")
        val assets = manifest.getValue("assets").jsonArray.map { value ->
            val row = value.jsonObject
            val index = row.getValue("index").jsonPrimitive.int
            val archive = row.getValue("archive").jsonPrimitive.int
            val file = row.getValue("file").jsonPrimitive.int
            require(index == Index.MODELS || index == Index.ITEMS)
            val bytes = Files.readAllBytes(stage.resolve("$index-$archive-$file.bin"))
            require(hash(bytes) == row.getValue("sha256").jsonPrimitive.content)
            InfernoAssetWriter.Asset(index, archive, file, bytes)
        }
        require(assets.size == 10 && assets.map { Triple(it.index,it.archive,it.file) }.toSet().size == 10)
        val affected = assets.map { "${it.index}-${it.archive}" }.toSet()
        lateinit var before: Map<String,String>
        lateinit var oldFiles: Map<Triple<Int,Int,Int>,String>
        FileCache(targetPath.toString(), writable = false).use { cache ->
            ZulrahActorPreview.validateFreshAssets(cache, assets)
            before = snapshot(cache)
            oldFiles = buildMap {
                for (asset in assets.distinctBy { it.index to it.archive })
                    for (file in cache.files(asset.index,asset.archive))
                        put(Triple(asset.index,asset.archive,file),hash(requireNotNull(cache.data(asset.index,asset.archive,file))))
            }
        }
        InfernoAssetWriter.write(targetPath, assets)
        FileCache(targetPath.toString(), writable = false).use { cache ->
            for (asset in assets) check(asset.bytes.contentEquals(cache.data(asset.index,asset.archive,asset.file)))
            for ((key,digest) in oldFiles) check(hash(requireNotNull(cache.data(key.first,key.second,key.third))) == digest) {
                "Preexisting file changed: $key"
            }
            val after = snapshot(cache)
            check(before.filterKeys { it !in affected }.all { (key,digest) -> after[key] == digest }) { "Unrelated archive changed" }
            check(after.keys - before.keys == affected - before.keys) { "Unexpected archive additions" }
            val json = Json { prettyPrint = true }
            Files.createDirectories(report.toAbsolutePath().parent)
            Files.writeString(report, json.encodeToString(JsonObject.serializer(), buildJsonObject {
                put("scope","chambers-normal-reward-offline-install")
                put("sourceGitBaseline",manifest.getValue("sourceGitBaseline"))
                put("stageManifestSha256",hash(Files.readAllBytes(stage.resolve("manifest.json"))))
                put("preexistingArchives",before.size)
                put("unaffectedArchivesVerified",before.keys.count { it !in affected })
                put("preexistingFilesInSharedArchivesVerified",oldFiles.size)
                put("newFilesReadBack",assets.size)
                put("baselineArchives",buildJsonObject { before.forEach { (key,digest) -> put(key,digest) } })
                put("finalChangedArchives",buildJsonObject { after.filterKeys { it in affected }.forEach { (key,digest) -> put(key,digest) } })
                put("clientValidated",false)
            }))
        }
        println("Installed ${assets.size} Normal reward files; all unrelated archives and existing shared-archive files preserved. No full repack.")
    }
    private fun snapshot(cache: Cache) = buildMap {
        for(index in cache.indices()) for(archive in cache.archiveIds(index))
            put("$index-$archive",hash(requireNotNull(cache.container(index,archive))))
    }
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
