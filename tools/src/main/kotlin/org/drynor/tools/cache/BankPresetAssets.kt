package org.drynor.tools.cache

import kotlinx.serialization.json.*
import org.drynor.cs2.*
import org.drynor.tools.osrs.InfernoAssetWriter
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.cache.definition.data.InterfaceComponentDefinition
import world.gregs.voidps.cache.definition.decoder.InterfaceDecoder
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.source.*
import world.gregs.voidps.cache.source.codec.*
import world.gregs.voidps.cache.store.ArchiveGroup
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/** Explicit, offline bank-only overlay. Never rebuilds the unrelated source corpus. */
internal object BankPresetAssets {
    private val json = Json { prettyPrint = true }
    private const val BASE = "d545df8f52148d570f918e8aad02ef6fc5ea4d77"

    fun run(args: List<String>, content: Boolean = false) {
        require(args.size == 5 && args[0] in setOf("audit", "apply")) {
            "cache bank-presets <audit|apply> <tree> <packed> <selection.json> <report-dir>"
        }
        val apply = args[0] == "apply"
        val tree = SourceTree.open(File(args[1]))
        val packed = Path.of(args[2]).toRealPath()
        val report = Path.of(args[4]).toAbsolutePath()
        Files.createDirectories(report)
        val paths = json.parseToJsonElement(File(args[3]).readText()).jsonArray.map { it.jsonPrimitive.content }
        require(paths.isNotEmpty() && paths.distinct().size == paths.size)
        val groups = paths.groupBy { path ->
            require(!path.contains("..") && !path.startsWith('/'))
            val index = IndexNames.index(path.substringBefore('/'))
            val allowed = if (content) setOf(0, 1, 2, 3, 7, 8, 12, 16, 17, 18, 20, 21, 22) else setOf(2, 3, 8, 12, 22)
            require(index in allowed) { "Out-of-scope asset path $path" }
            val relative = path.substringAfter('/')
            val owner = SourceCodecs.codec(index).owner(tree.indexDirectory(index), relative)
            require(owner is Owner.Archive) { "Not an archive asset: $path" }
            index to owner.id
        }
        val assets = mutableListOf<InfernoAssetWriter.Asset>()
        val collisions = mutableListOf<String>()
        val before = FileCache(packed.toString(), writable = false).use { cache -> snapshot(cache) }
        val context by lazy { Cs2SourceContext.read(tree.indexDirectory(12).toFile()) }
        val project by lazy { Cs2SourceProject(context, tree.indexDirectory(12).toFile()) }
        FileCache(packed.toString(), writable = false).use { cache ->
            for ((address, selected) in groups.toSortedMap(compareBy<Pair<Int,Int>> { it.first }.thenBy { it.second })) {
                val (index, archive) = address
                val codec = SourceCodecs.codec(index)
                val dir = tree.indexDirectory(index)
                val relative = selected.map { it.substringAfter('/') }.toSet()
                val metadata = tree.metadata(index).archive(archive) ?: error("Missing metadata $address")
                val runtimeIds = cache.files(index, archive)
                val runtimeFiles = runtimeIds.map { requireNotNull(cache.data(index, archive, it)) }
                if (index !in setOf(0, 1, 7, 12) && runtimeIds.isNotEmpty()) {
                    val runtime = codec.unpack(dir, SourceArchive(index, archive, null, runtimeIds,
                        ArchiveGroup.join(runtimeFiles), runtimeFiles, emptyList(), ArchiveMetadata()))
                    for (file in runtime.files.filter { it.path in relative && it.path.endsWith(".json") }) {
                        val full = "${IndexNames.name(index)}/${file.path}"
                        val sourcePath = dir.resolve(file.path)
                        val base = baseline(tree.directory.toFile(), full)
                        if (base != null) {
                            val merged = requireNotNull(mergeBankSource(json.parseToJsonElement(base),
                                json.parseToJsonElement(Files.readString(sourcePath)),
                                json.parseToJsonElement(file.bytes.toString(Charsets.UTF_8)), full))
                            val source = json.parseToJsonElement(Files.readString(sourcePath))
                            if (merged != source) Files.writeString(sourcePath, json.encodeToString(JsonElement.serializer(), merged) + "\n")
                        }
                    }
                }
                codec.packIndex(dir, index, intArrayOf(archive), emptyList())
                val candidate = codec.pack(dir, archive, metadata)
                val files = ArchiveGroup.split(candidate.group, candidate.fileIds).files
                for ((position, fileId) in candidate.fileIds.withIndex()) {
                    val bytes = files[position]
                    val owns = if (index in setOf(0, 1, 7, 12)) true else {
                        codec.unpack(dir, SourceArchive(index, archive, null, intArrayOf(fileId), bytes,
                            listOf(bytes), emptyList(), ArchiveMetadata())).files.any { it.path in relative }
                    }
                    if (!owns) continue
                    val current = cache.data(index, archive, fileId)
                    if (current != null && current.contentEquals(bytes)) continue
                    if (current != null) {
                        val hasBase = selected.any { baseline(tree.directory.toFile(), it) != null }
                        if (content && (index in setOf(0, 1, 7, 8) || !hasBase)) {
                            collisions += "$index/$archive/$fileId"
                            continue
                        }
                        require(hasBase) { "New bank asset collides with runtime $index/$archive/$fileId" }
                        if (index == 12) {
                            val source = selected.single()
                            val base = requireNotNull(baseline(tree.directory.toFile(), source))
                            val baseFile = report.resolve("baseline-$archive.ts").toFile()
                            baseFile.writeText(base)
                            val compiled = project.compileFile(baseFile)
                            val original = compiled.compiled ?: error(compiled.diagnostic.toString())
                            fun canonical(raw: ByteArray) = Cs2Emitter(Cs2Structurer(Cs2Codec.decode(raw), archive, context).structure()).emit()
                            val left = canonical(original.bytes)
                            val right = canonical(current)
                            report.resolve("baseline-$archive.canonical.ts").toFile().writeText(left)
                            report.resolve("runtime-$archive.canonical.ts").toFile().writeText(right)
                            require(left == right) { "Runtime script $archive differs from the source baseline; manual merge required" }
                        }
                    }
                    if (index == 12) check(Cs2Codec.encode(Cs2Codec.decode(bytes)).contentEquals(bytes))
                    assets += InfernoAssetWriter.Asset(index, archive, fileId, bytes, current != null)
                }
            }
        }
        Files.writeString(report.resolve("collisions.json"), json.encodeToString(JsonArray.serializer(),
            JsonArray(collisions.map(::JsonPrimitive))))
        require(collisions.isEmpty()) { "Runtime collisions require explicit remapping: ${collisions.size}; see ${report.resolve("collisions.json")}" }
        val affected = assets.map { "${it.index}/${it.archive}" }.toSet()
        FileCache(packed.toString(), writable = false).use { cache ->
            if (content) validateCitadelAssets(assets, cache)
            val replacements = assets.associateBy { Triple(it.index, it.archive, it.file) }
            fun effective(index: Int, archive: Int, file: Int = 0) =
                replacements[Triple(index, archive, file)]?.bytes ?: cache.data(index, archive, file)
            for (asset in assets) {
                if (asset.index == 12) {
                    val script = Cs2Codec.decode(asset.bytes)
                    script.instructions.filter { it.op == Cs2Op.GOSUB_WITH_PARAMS }.forEach {
                        require(effective(12, it.intOperand) != null) { "Missing script dependency ${it.intOperand}" }
                    }
                }
                if (asset.index == 3) {
                    val component = InterfaceComponentDefinition(id = (asset.archive shl 16) or asset.file)
                    with(InterfaceDecoder()) { component.read(BufferReader(asset.bytes)) }
                    if (component.type == 5 && component.defaultImage >= 0)
                        require(effective(8, component.defaultImage) != null) { "Missing bank sprite ${component.defaultImage}" }
                    if (component.type == 4 && component.fontId >= 0)
                        require(effective(13, component.fontId) != null) { "Missing bank font ${component.fontId}" }
                    for (hook in component.hooks().values) {
                        val script = Cs2Codec.decode(requireNotNull(effective(12, hook.script)) { "Missing bank hook ${hook.script}" })
                        require(hook.args.count { it is Int } == script.intArgsCount &&
                            hook.args.count { it is String } == script.stringArgsCount) {
                            "Bank hook signature ${asset.archive}/${asset.file} -> ${hook.script}"
                        }
                    }
                }
            }
        }
        Files.writeString(report.resolve("plan.json"), json.encodeToString(JsonObject.serializer(), buildJsonObject {
            put("sourceBaseline", BASE)
            put("installed", false)
            put("preservedArchives", before.size - before.keys.count { it in affected })
            put("assets", JsonArray(assets.map { buildJsonObject {
                put("index", it.index); put("archive", it.archive); put("file", it.file)
                put("sha256", hash(it.bytes)); put("replace", it.replaceExisting)
            }}))
            put("beforeArchives", JsonObject(before.mapValues { JsonPrimitive(it.value) }))
        }))
        // A bounded payload bundle, not a second packed cache or full-cache backup.
        for (asset in assets) Files.write(report.resolve("${asset.index}-${asset.archive}-${asset.file}.bin"), asset.bytes)
        println("Bank overlay: ${assets.size} files in ${affected.size} archives; ${before.size} runtime archive hashes recorded")
        if (!apply) return
        check(before == FileCache(packed.toString(), writable = false).use { snapshot(it) }) { "Runtime changed during preparation" }
        InfernoAssetWriter.write(packed, assets)
        FileCache(packed.toString(), writable = false).use { cache ->
            assets.forEach { check(it.bytes.contentEquals(cache.data(it.index, it.archive, it.file))) }
            val after = snapshot(cache)
            check(before.all { (key, value) -> key in affected || after[key] == value }) { "Unrelated archive changed" }
            check(after.keys - before.keys == affected - before.keys) { "Unexpected archive additions" }
            Files.writeString(report.resolve("verified-install.txt"),
                "Read back ${assets.size} selected files; all ${before.size - before.keys.count { it in affected }} unrelated archive hashes preserved.\n")
        }
        println("Installed and verified bank-only overlay")
    }

    private fun baseline(tree: File, path: String): String? {
        val process = ProcessBuilder("git", "show", "$BASE:$path").directory(tree).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        val value = process.inputStream.bufferedReader().readText()
        return if (process.waitFor() == 0) value else null
    }

    private fun snapshot(cache: world.gregs.voidps.cache.Cache): Map<String, String> = buildMap {
        for (index in cache.indices()) for (archive in cache.archiveIds(index))
            put("$index/$archive", hash(requireNotNull(cache.container(index, archive))))
    }
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

/** Keep runtime-only edits; reject changes to a field edited differently on both sides. */
internal fun mergeBankSource(base: JsonElement?, source: JsonElement?, runtime: JsonElement?, path: String): JsonElement? {
    if (source == base) return runtime
    if (runtime == base || runtime == source) return source
    if (base is JsonObject && source is JsonObject && runtime is JsonObject) {
        return JsonObject((base.keys + source.keys + runtime.keys).mapNotNull { key ->
            mergeBankSource(base[key], source[key], runtime[key], "$path/$key")?.let { key to it }
        }.toMap())
    }
    error("Conflicting bank source/runtime field $path")
}
