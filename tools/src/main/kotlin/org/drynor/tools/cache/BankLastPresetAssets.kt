package org.drynor.tools.cache

import kotlinx.serialization.json.*
import org.drynor.tools.osrs.InfernoAssetWriter
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.definition.data.NPCDefinition
import world.gregs.voidps.cache.definition.data.ObjectDefinition
import world.gregs.voidps.cache.definition.decoder.NPCDecoder
import world.gregs.voidps.cache.definition.decoder.ObjectDecoder
import world.gregs.voidps.cache.definition.encoder.NPCEncoder
import world.gregs.voidps.cache.definition.encoder.ObjectEncoder
import world.gregs.voidps.cache.source.ArchiveMetadata
import world.gregs.voidps.cache.source.codec.SourceArchive
import world.gregs.voidps.cache.source.codec.SourceCodecs
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Bounded native menu overlay, derived from installed definitions rather than a stale source corpus. */
internal object BankLastPresetAssets {
    const val OPTION = "Load last preset"
    private val json = Json { prettyPrint = true }
    private val optionFields = setOf("options", "rawOptions", "opcodeOrder", "shadowedPayloads")

    private data class Target(val index: Int, val id: Int, val slot: Int, val name: String) {
        val archive get() = id ushr if (index == 18) 7 else 8
        val file get() = id and if (index == 18) 127 else 255
        val source get() = "${if (index == 18) "config_npc" else "config_loc"}/$id.json"
        val key get() = "$index/$archive/$file"
    }

    private data class Prepared(
        val target: Target,
        val before: ByteArray,
        val after: ByteArray,
        val sourceBefore: ByteArray?,
        val sourceAfter: ByteArray,
        val sourceRuntimeDifferences: List<String>,
    )

    fun run(args: List<String>) {
        require(args.size == 5 && args[0] in setOf("audit", "apply")) {
            "cache bank-last-preset <audit|apply> <source> <packed> <targets.json> <report>"
        }
        val apply = args[0] == "apply"
        val source = Path.of(args[1]).toRealPath()
        val packed = Path.of(args[2]).toRealPath()
        val targetFile = Path.of(args[3]).toRealPath()
        val report = Path.of(args[4]).toAbsolutePath().normalize()
        require(!report.startsWith(source) && !report.startsWith(packed)) { "Report must be outside source and runtime" }
        val targets = json.parseToJsonElement(Files.readString(targetFile)).jsonArray.map { element ->
            val row = element.jsonObject
            Target(row.getValue("index").jsonPrimitive.int, row.getValue("id").jsonPrimitive.int,
                row.getValue("slot").jsonPrimitive.int, row.getValue("name").jsonPrimitive.content).also {
                require(it.index in setOf(16, 18) && it.id >= 0 && it.slot in 1..5)
                require(it.name.isNotBlank())
            }
        }.sortedWith(compareBy(Target::index, Target::id))
        require(targets.isNotEmpty() && targets.map { it.index to it.id }.distinct().size == targets.size)
        Files.createDirectories(report)

        val beforeArchives: Map<String, String>
        val surrounding: Map<Pair<Int, Int>, Map<Int, ByteArray>>
        val prepared: List<Prepared>
        FileCache(packed.toString(), writable = false).use { cache ->
            beforeArchives = snapshot(cache)
            surrounding = targets.map { it.index to it.archive }.distinct().associateWith { (index, archive) ->
                cache.files(index, archive).associateWith { requireNotNull(cache.data(index, archive, it)) }
            }
            prepared = targets.map { target ->
                val before = requireNotNull(cache.data(target.index, target.archive, target.file)) { "Missing native target ${target.key}" }
                val runtime = sourceJson(target.index, target.id, before, report)
                validateTargetName(target.index, target.name, runtime) { child ->
                    cache.data(18, child ushr 7, child and 127)?.let { sourceJson(18, child, it, report) }
                }
                val after = appendOption(target.index, target.id, before, target.slot)
                val runtimeAfter = sourceJson(target.index, target.id, after, report)
                check(withoutOptions(runtime) == withoutOptions(runtimeAfter)) { "Non-option fields changed ${target.key}" }
                val path = source.resolve(target.source)
                val oldSource = if (Files.isRegularFile(path)) Files.readAllBytes(path) else null
                val existing = oldSource?.let { json.parseToJsonElement(it.toString(Charsets.UTF_8)).jsonObject }
                require(existing == null || existing["id"]?.jsonPrimitive?.int == target.id) { "Source ID mismatch: $path" }
                val merged = mergeSource(existing ?: runtime, target.slot)
                check(withoutOptions(existing ?: runtime) == withoutOptions(merged)) { "Source fields changed beyond options" }
                val differences = if (existing == null) emptyList() else (existing.keys + runtime.keys)
                    .filter { existing[it] != runtime[it] }.sorted()
                Prepared(target, before, after, oldSource,
                    if (oldSource != null && merged == existing) oldSource else
                        (json.encodeToString(JsonObject.serializer(), merged) + "\n").toByteArray(), differences)
            }
        }

        val plan = buildJsonObject {
            put("version", 1)
            put("option", OPTION)
            put("targetsSha256", hash(Files.readAllBytes(targetFile)))
            put("beforeArchives", JsonObject(beforeArchives.mapValues { JsonPrimitive(it.value) }))
            put("targets", JsonArray(prepared.map { item -> buildJsonObject {
                put("index", item.target.index); put("id", item.target.id); put("slot", item.target.slot)
                put("name", item.target.name); put("archive", item.target.archive); put("file", item.target.file)
                put("source", item.target.source); put("beforeSha256", hash(item.before)); put("afterSha256", hash(item.after))
                put("sourceBeforeSha256", item.sourceBefore?.let { JsonPrimitive(hash(it)) } ?: JsonNull)
                put("sourceAfterSha256", hash(item.sourceAfter))
                put("sourceRuntimeDifferences", JsonArray(item.sourceRuntimeDifferences.map(::JsonPrimitive)))
            }}))
        }
        val planFile = report.resolve("plan.json")
        if (!apply) {
            Files.writeString(planFile, json.encodeToString(JsonObject.serializer(), plan) + "\n")
            for (item in prepared) {
                val output = report.resolve("source").resolve(item.target.source)
                Files.createDirectories(output.parent)
                Files.write(output, item.sourceAfter)
                Files.write(report.resolve("${item.target.index}-${item.target.archive}-${item.target.file}.before.bin"), item.before)
                Files.write(report.resolve("${item.target.index}-${item.target.archive}-${item.target.file}.after.bin"), item.after)
            }
            println("Audited ${prepared.size} bank menu targets; ${prepared.count { !it.before.contentEquals(it.after) }} native changes. No source/runtime writes.")
            return
        }
        require(Files.isRegularFile(planFile) && json.parseToJsonElement(Files.readString(planFile)) == plan) {
            "Matching audit plan required; runtime, target manifest or source changed"
        }
        check(beforeArchives == FileCache(packed.toString(), writable = false).use(::snapshot)) { "Runtime changed during preparation" }
        for (item in prepared) {
            val path = source.resolve(item.target.source)
            check(if (item.sourceBefore == null) !Files.exists(path) else Files.isRegularFile(path) &&
                Files.readAllBytes(path).contentEquals(item.sourceBefore)) { "Source changed during preparation: $path" }
        }
        val assets = prepared.filterNot { it.before.contentEquals(it.after) }.map {
            InfernoAssetWriter.Asset(it.target.index, it.target.archive, it.target.file, it.after, true)
        }
        // Offline explicit apply only. Caller owns stopping consumers and versioning affected source assets.
        if (assets.isNotEmpty()) InfernoAssetWriter.write(packed, assets)
        FileCache(packed.toString(), writable = false).use { cache ->
            val changed = assets.associateBy { Triple(it.index, it.archive, it.file) }
            for (item in prepared) check(item.after.contentEquals(cache.data(item.target.index, item.target.archive, item.target.file))) {
                "Native menu readback failed: ${item.target.key}"
            }
            for ((address, files) in surrounding) for ((file, old) in files) {
                val (index, archive) = address
                if (Triple(index, archive, file) !in changed) check(old.contentEquals(cache.data(index, archive, file))) {
                    "Unrelated definition changed: $index/$archive/$file"
                }
            }
            val allowed = assets.flatMap { listOf("${it.index}/${it.archive}", "255/${it.index}") }.toSet()
            val after = snapshot(cache)
            check(after.keys == beforeArchives.keys && beforeArchives.all { (key, value) -> key in allowed || after[key] == value }) {
                "Unrelated runtime archive changed; keep consumers stopped and investigate"
            }
            Files.writeString(report.resolve("verified-install.json"), json.encodeToString(JsonObject.serializer(), buildJsonObject {
                put("targets", prepared.size); put("changedFiles", assets.size)
                put("preservedArchives", beforeArchives.keys.count { it !in allowed })
                put("afterArchives", JsonObject(after.mapValues { JsonPrimitive(it.value) }))
            }) + "\n")
        }
        for (item in prepared) {
            val path = source.resolve(item.target.source)
            Files.createDirectories(path.parent)
            if (item.sourceBefore == null || !item.sourceBefore.contentEquals(item.sourceAfter)) Files.write(path, item.sourceAfter)
        }
        println("Installed ${assets.size} native bank menu changes; all unrelated definitions/archives and dirty source fields preserved.")
    }

    /** Append one ordinary option opcode, preserving the entire original record stream byte-for-byte. */
    internal fun appendOption(index: Int, id: Int, original: ByteArray, slot: Int): ByteArray {
        require(index in setOf(16, 18) && slot in 1..5)
        val zero = slot - 1
        val raw: Array<String?>?
        val options: Array<String?>?
        val encoded: ByteArray
        val reader = BufferReader(original)
        var terminator = -1
        if (index == 16) {
            val definition = ObjectDefinition(id).also { ObjectDecoder().readLoop(it, BufferReader(original)) }
            raw = definition.rawOptions; options = definition.options
            encoded = BufferWriter(65536).also { with(ObjectEncoder()) { it.encode(definition) } }.toArray()
            ObjectDecoder().readLoopTraced(ObjectDefinition(id), reader) { opcode, position -> if (opcode == 0) terminator = position }
        } else {
            val definition = NPCDefinition(id).also { NPCDecoder().readLoop(it, BufferReader(original)) }
            raw = definition.rawOptions; options = definition.options
            encoded = BufferWriter(65536).also { with(NPCEncoder()) { it.encode(definition) } }.toArray()
            NPCDecoder().readLoopTraced(NPCDefinition(id), reader) { opcode, position -> if (opcode == 0) terminator = position }
        }
        require(terminator == original.lastIndex && reader.position() == original.size) { "Unexpected trailing native data: $index/$id" }
        check(encoded.contentEquals(original)) { "Native definition is not losslessly encodable: $index/$id" }
        fun available(value: String?) = value == null || value == OPTION
        require(available(options?.getOrNull(zero)) && available(raw?.getOrNull(zero)) && available(raw?.getOrNull(zero + 5))) {
            "Requested menu slot is occupied: $index/$id/$slot"
        }
        if (raw?.getOrNull(zero) == OPTION) return original.copyOf()
        val changed = original.copyOfRange(0, terminator) + byteArrayOf((30 + zero).toByte()) + OPTION.toByteArray(Charsets.US_ASCII) + byteArrayOf(0, 0)
        if (index == 16) {
            val decoded = ObjectDefinition(id).also { ObjectDecoder().readLoop(it, BufferReader(changed)) }
            check(decoded.options?.getOrNull(zero) == OPTION && decoded.rawOptions?.getOrNull(zero) == OPTION)
            check(BufferWriter(65536).also { with(ObjectEncoder()) { it.encode(decoded) } }.toArray().contentEquals(changed))
        } else {
            val decoded = NPCDefinition(id).also { NPCDecoder().readLoop(it, BufferReader(changed)) }
            check(decoded.options.getOrNull(zero) == OPTION && decoded.rawOptions?.getOrNull(zero) == OPTION)
            check(BufferWriter(65536).also { with(NPCEncoder()) { it.encode(decoded) } }.toArray().contentEquals(changed))
        }
        return changed
    }

    /** Unnamed NPC prototypes are permitted only when their active morphs are verified non-combat bankers. */
    internal fun validateTargetName(index: Int, expected: String, runtime: JsonObject, child: (Int) -> JsonObject?) {
        require(runtime["name"]?.jsonPrimitive?.content == expected) { "Native target name mismatch" }
        if (expected != "null") return
        fun isBanker(value: JsonObject): Boolean {
            val options = (value["options"] as? JsonArray)?.take(5).orEmpty()
            return options.any { (it as? JsonPrimitive)?.contentOrNull == "Bank" } &&
                options.none { (it as? JsonPrimitive)?.contentOrNull.equals("Attack", true) } &&
                ((value["combat"] as? JsonPrimitive)?.intOrNull ?: -1) <= 0
        }
        val variants = (runtime["transforms"] as? JsonArray)?.map { it.jsonPrimitive.int }?.filter { it >= 0 }.orEmpty()
        require(index == 18 && isBanker(runtime) && variants.isNotEmpty() &&
            ((runtime["varbit"] as? JsonPrimitive)?.intOrNull?.let { it >= 0 } == true ||
                (runtime["varp"] as? JsonPrimitive)?.intOrNull?.let { it >= 0 } == true)) {
            "Unnamed target is not a bank NPC transform prototype"
        }
        for (id in variants) {
            val definition = requireNotNull(child(id)) { "Missing bank NPC transform $id" }
            require(definition["name"]?.jsonPrimitive?.content?.let { it.isNotBlank() && it != "null" } == true && isBanker(definition)) {
                "NPC transform $id is not a named non-combat banker"
            }
        }
    }

    /** Retain every existing source value; only fill the explicitly approved option and its wire metadata. */
    internal fun mergeSource(source: JsonObject, slot: Int): JsonObject {
        require(slot in 1..5)
        val zero = slot - 1
        fun array(key: String, minimum: Int): MutableList<JsonElement> {
            val values = (source[key] as? JsonArray)?.toMutableList() ?: mutableListOf()
            while (values.size < minimum) values += JsonNull
            return values
        }
        fun available(value: JsonElement) = value == JsonNull || value.jsonPrimitive.content == OPTION
        val options = array("options", 6)
        val raw = if (source["rawOptions"] is JsonArray) array("rawOptions", 10) else
            MutableList<JsonElement>(10) { if (it < 5) options[it] else JsonNull }
        require(available(options[zero]) && available(raw[zero]) && available(raw[zero + 5])) { "Conflicting source menu slot $slot" }
        options[zero] = JsonPrimitive(OPTION); raw[zero] = JsonPrimitive(OPTION)
        val result = source.toMutableMap()
        result["options"] = JsonArray(options); result["rawOptions"] = JsonArray(raw)
        val order = source["opcodeOrder"] as? JsonArray
        if (order != null && order.none { it.jsonPrimitive.int == 30 + zero }) {
            result["opcodeOrder"] = JsonArray(order + JsonPrimitive(30 + zero))
            (source["shadowedPayloads"] as? JsonArray)?.let { shadows ->
                require(shadows.size == order.size) { "Source opcode/shadow metadata mismatch" }
                result["shadowedPayloads"] = JsonArray(shadows + JsonNull)
            }
        }
        return JsonObject(result)
    }

    private fun withoutOptions(value: JsonObject) = JsonObject(value.filterKeys { it !in optionFields })
    private fun sourceJson(index: Int, id: Int, bytes: ByteArray, directory: Path): JsonObject {
        val shift = if (index == 18) 7 else 8
        val file = id and if (index == 18) 127 else 255
        val unpacked = SourceCodecs.codec(index).unpack(directory, SourceArchive(index, id ushr shift, null,
            intArrayOf(file), bytes, listOf(bytes), emptyList(), ArchiveMetadata()))
        check(unpacked.pristine.isEmpty()) { "Definition requires pristine source fallback: $index/$id" }
        return json.parseToJsonElement(unpacked.files.single { it.path == "$id.json" }.bytes.toString(Charsets.UTF_8)).jsonObject
    }
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun snapshot(cache: Cache): Map<String, String> = buildMap {
        for (index in cache.indices()) {
            for (archive in cache.archiveIds(index)) put("$index/$archive", hash(requireNotNull(cache.container(index, archive))))
            put("255/$index", hash(requireNotNull(cache.container(255, index))))
        }
    }
}
