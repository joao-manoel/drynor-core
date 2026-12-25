package org.drynor.tools.cache

import kotlinx.serialization.json.*
import org.drynor.tools.osrs.InfernoAssetWriter
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.NPCDefinition
import world.gregs.voidps.cache.definition.decoder.NPCDecoder
import world.gregs.voidps.cache.definition.encoder.NPCEncoder
import world.gregs.voidps.cache.source.ArchiveMetadata
import world.gregs.voidps.cache.source.SourceTree
import world.gregs.voidps.cache.source.codec.SourceArchive
import world.gregs.voidps.cache.source.codec.SourceCodecs
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Explicit single-NPC overlay over the installed runtime; never packs the surrounding stale tree. */
internal object TriviaGuideAssets {
    const val BASE_ID = 6139
    const val NPC_ID = 16020
    const val NAME = "Drynor Guide"
    const val GAMEVAL = "drynor_trivia_guide"
    private val json = Json { prettyPrint = true }

    fun run(args: List<String>) {
        require(args.size == 4 && args[0] in setOf("audit", "apply")) {
            "cache trivia-guide <audit|apply> <packed> <tree> <report-dir>"
        }
        val apply = args[0] == "apply"
        val packed = Path.of(args[1]).toRealPath()
        val tree = SourceTree.open(File(args[2]))
        val report = Path.of(args[3]).toAbsolutePath()
        Files.createDirectories(report)
        val sourceFile = tree.indexDirectory(Index.NPCS).resolve("$NPC_ID.json")
        require(!Files.exists(sourceFile)) { "Source NPC $NPC_ID already exists; refusing to overwrite it" }
        val catalogFile = tree.gamevals.resolve("npc.json")
        val catalogBefore = Files.readString(catalogFile)
        val catalogAfter = addCatalogEntry(catalogBefore)

        val before: Map<String, String>
        val original: ByteArray
        val targetGroup: Map<Int, ByteArray>
        val bytes: ByteArray
        val sourceJson: ByteArray
        FileCache(packed.toString(), writable = false).use { cache ->
            require(cache.data(Index.NPCS, NPC_ID ushr 7, NPC_ID and 127) == null) {
                "Runtime NPC $NPC_ID already exists; refusing to overwrite it"
            }
            original = requireNotNull(cache.data(Index.NPCS, BASE_ID ushr 7, BASE_ID and 127))
            val definition = decode(BASE_ID, original)
            require(definition.name == "Town crier" && definition.options.any { it == "Talk-to" } &&
                definition.options.none { it == "Attack" }) { "Unexpected source NPC $BASE_ID" }
            // Source correspondence is checked for the actual template, not assumed for the whole tree.
            val exportedBase = sourceJson(BASE_ID, original, report)
            require(json.parseToJsonElement(Files.readString(tree.indexDirectory(Index.NPCS).resolve("$BASE_ID.json"))) ==
                json.parseToJsonElement(exportedBase.toString(Charsets.UTF_8))) {
                "Source NPC $BASE_ID differs from runtime; reconcile it before cloning"
            }
            bytes = cloneBytes(original)
            sourceJson = sourceJson(NPC_ID, bytes, report)
            before = snapshot(cache)
            targetGroup = cache.files(Index.NPCS, NPC_ID ushr 7).associateWith { file ->
                requireNotNull(cache.data(Index.NPCS, NPC_ID ushr 7, file))
            }
            if (!apply) {
                for ((index, archive) in listOf(Index.NPCS to (NPC_ID ushr 7), 255 to Index.NPCS)) {
                    Files.write(report.resolve("before-$index-$archive.container"), requireNotNull(cache.container(index, archive)))
                }
            }
        }
        val plan = buildJsonObject {
            put("sourceNpc", BASE_ID); put("npcId", NPC_ID); put("gameval", GAMEVAL)
            put("sourceNpcSha256", hash(original)); put("newNpcSha256", hash(bytes))
            put("catalogBeforeSha256", hash(catalogBefore.toByteArray()))
            put("sourceJsonSha256", hash(sourceJson))
            put("beforeArchives", JsonObject(before.mapValues { JsonPrimitive(it.value) }))
        }
        val planFile = report.resolve("plan.json")
        if (!apply) {
            Files.writeString(planFile, json.encodeToString(JsonObject.serializer(), plan) + "\n")
            Files.write(report.resolve("$NPC_ID.json"), sourceJson)
            Files.write(report.resolve("18-${NPC_ID ushr 7}-${NPC_ID and 127}.bin"), bytes)
            println("Audited NPC $BASE_ID -> $NPC_ID ($NAME); template and surrounding runtime preserved. No runtime/source writes.")
            return
        }
        require(Files.exists(planFile) && json.parseToJsonElement(Files.readString(planFile)) == plan) {
            "A matching audit plan is required; runtime or source changed since audit"
        }
        check(before == FileCache(packed.toString(), writable = false).use(::snapshot))
        // Caller must stop cache consumers and version the bounded rollback containers before apply.
        InfernoAssetWriter.write(packed, listOf(InfernoAssetWriter.Asset(Index.NPCS, NPC_ID ushr 7, NPC_ID and 127, bytes)))
        FileCache(packed.toString(), writable = false).use { cache ->
            check(original.contentEquals(cache.data(Index.NPCS, BASE_ID ushr 7, BASE_ID and 127))) { "Original NPC changed" }
            check(bytes.contentEquals(cache.data(Index.NPCS, NPC_ID ushr 7, NPC_ID and 127))) { "Clone readback failed" }
            targetGroup.forEach { (file, old) ->
                check(old.contentEquals(cache.data(Index.NPCS, NPC_ID ushr 7, file))) { "Unrelated NPC changed in target archive: $file" }
            }
            val after = snapshot(cache)
            val allowed = setOf("18/${NPC_ID ushr 7}", "255/18")
            check(after.keys == before.keys && before.all { (key, value) -> key in allowed || after[key] == value }) {
                "Unexpected runtime archive changes; keep consumers stopped and restore the bounded rollback"
            }
            Files.writeString(report.resolve("verified-install.json"), json.encodeToString(JsonObject.serializer(),
                JsonObject(after.mapValues { JsonPrimitive(it.value) })) + "\n")
        }
        Files.write(sourceFile, sourceJson)
        Files.writeString(catalogFile, catalogAfter)
        println("Installed NPC $NPC_ID ($NAME), preserved NPC $BASE_ID and every unrelated archive; source JSON/catalog updated.")
    }

    internal fun cloneBytes(original: ByteArray): ByteArray {
        val base = decode(BASE_ID, original)
        check(encode(base).contentEquals(original)) { "Template is not losslessly encodable" }
        val clone = decode(NPC_ID, original)
        clone.name = NAME
        val bytes = encode(clone)
        val readback = decode(NPC_ID, bytes)
        check(readback.name == NAME && readback.modelIds.contentEquals(base.modelIds) &&
            readback.dialogueModels.contentEquals(base.dialogueModels) && readback.renderEmote == base.renderEmote &&
            readback.options.contentEquals(base.options)) { "Clone round trip changed appearance or options" }
        // Retain opcodeOrder/shadowedPayloads. Reverting only the name must reproduce the original exactly.
        readback.name = base.name
        check(encode(readback).contentEquals(original)) { "Clone changed fields beyond its name" }
        return bytes
    }

    internal fun addCatalogEntry(text: String): String {
        val root = json.parseToJsonElement(text).jsonObject
        val entries = root.getValue("entries").jsonObject
        require(NPC_ID.toString() !in entries && entries.values.none { it.jsonPrimitive.content == GAMEVAL }) {
            "NPC catalog already reserves $NPC_ID or $GAMEVAL"
        }
        val newline = if ("\r\n" in text) "\r\n" else "\n"
        val ending = Regex("\\r?\\n  }\\r?\\n}\\s*$")
        require(ending.containsMatchIn(text)) { "Unexpected NPC catalog layout" }
        var result = ending.replace(text) { ",${newline}    \"$NPC_ID\": \"$GAMEVAL\"${it.value}" }
        val expected = root.toMutableMap()
        expected["entries"] = JsonObject(entries + (NPC_ID.toString() to JsonPrimitive(GAMEVAL)))
        val coverage = root["coverage"] as? JsonObject
        if (coverage != null) {
            val updated = coverage.toMutableMap()
            fun increment(field: String, values: MutableMap<String, JsonElement>, indent: Int) {
                val old = values[field]?.jsonPrimitive?.int ?: return
                val next = Math.addExact(old, 1)
                val pattern = Regex("(?m)^( {${indent}}\"$field\"\\s*:\\s*)$old(?=\\s*[,}])")
                require(pattern.findAll(result).count() == 1) { "Unexpected coverage.$field layout" }
                result = pattern.replace(result) { it.groupValues[1] + next }
                values[field] = JsonPrimitive(next)
            }
            increment("cache_ids", updated, 4)
            increment("named", updated, 4)
            (coverage["by_channel"] as? JsonObject)?.let { channels ->
                val changed = channels.toMutableMap()
                increment("manual", changed, 6)
                updated["by_channel"] = JsonObject(changed)
            }
            expected["coverage"] = JsonObject(updated)
        }
        check(json.parseToJsonElement(result) == JsonObject(expected))
        return result
    }

    private fun sourceJson(id: Int, bytes: ByteArray, directory: Path): ByteArray {
        val unpacked = SourceCodecs.codec(Index.NPCS).unpack(directory,
            SourceArchive(Index.NPCS, id ushr 7, null, intArrayOf(id and 127), bytes, listOf(bytes), emptyList(), ArchiveMetadata()))
        check(unpacked.pristine.isEmpty()) { "Clone source needs a pristine fallback; aborting" }
        return unpacked.files.single { it.path == "$id.json" }.bytes
    }

    internal fun decode(id: Int, bytes: ByteArray) = NPCDefinition(id).also { NPCDecoder().readLoop(it, BufferReader(bytes)) }
    private fun encode(npc: NPCDefinition): ByteArray = BufferWriter(65536).also { writer -> with(NPCEncoder()) { writer.encode(npc) } }.toArray()
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun snapshot(cache: Cache): Map<String, String> = buildMap {
        for (index in cache.indices()) {
            for (archive in cache.archiveIds(index)) put("$index/$archive", hash(requireNotNull(cache.container(index, archive))))
            put("255/$index", hash(requireNotNull(cache.container(255, index))))
        }
    }
}
