package org.drynor.tools.osrs

import kotlinx.serialization.json.*
import org.drynor.cs2.Cs2Codec
import org.drynor.cs2.Cs2Op
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.buffer.write.BufferWriter
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.definition.data.InterfaceComponentDefinition
import world.gregs.voidps.cache.definition.decoder.InterfaceDecoder
import world.gregs.voidps.cache.definition.encoder.InterfaceEncoder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.security.MessageDigest

/** Read-only: a decoded component is not evidence that its donor scripts are compatible. */
internal object ChambersInterfaceAudit {
    private val interfaces = setOf(3064, 3065, 3076, 3077, 3078)
    // Script150 is sent by sendInterSetItemsOptionsScript,695 is its negative-key variant.
    private val serverScripts = setOf(150, 695)
    private data class DonorOp(val field: String, val large: Boolean)
    private data class Instruction(val opcode: Int, val operand: Any)
    private data class DonorScript(val instructions: List<Instruction>, val header: ByteArray)

    fun run(sourcePath: Path, targetPath: Path, clientSources: Path, extracted: Path, reportPath: Path) {
        require(!Files.exists(reportPath)) { "Refusing to replace audit $reportPath" }
        val definitionsPath = clientSources.resolve("Class394.java")
        val tablePath = clientSources.resolve("Class298_Sub46.java")
        val readerPath = clientSources.resolve("ClientScript.java")
        val definitions = Files.readString(definitionsPath)
        val table = Files.readString(tablePath)
        val declared = Regex("(aClass394_\\d+) = new Class394\\(\\d+(?:, (true|false))?\\)")
            .findAll(definitions).associate { it.groupValues[1] to DonorOp(it.groupValues[1], it.groupValues[2] == "true") }
        val ordered = Regex("Class394\\.(aClass394_\\d+)").findAll(table).map { declared.getValue(it.groupValues[1]) }.toList()
        require(ordered.size > 900 && declared.size == ordered.size && ordered.map { it.field }.toSet().size == ordered.size) {
            "Unexpected donor opcode table; inspect the actual client before auditing scripts"
        }
        val report = FileCache(sourcePath.toString(), writable = false).use { source ->
            FileCache(targetPath.toString(), writable = false).use { target ->
                val sourceSnapshot = InfernoDependencyPlan.snapshot(source)
                val targetSnapshot = InfernoDependencyPlan.snapshot(target)
                val roots = serverScripts.toMutableSet()
                val sprites = sortedSetOf<Int>()
                val fonts = sortedSetOf<Int>()
                val blockers = mutableListOf<String>()
                val interfaceReports = interfaces.sorted().map { id ->
                    val files = source.files(Index.INTERFACES, id)
                    require(files.isNotEmpty())
                    val components = files.map { file ->
                        val raw = requireNotNull(source.data(Index.INTERFACES, id, file))
                        val component = InterfaceComponentDefinition(id = (id shl 16) or file)
                        val reader = BufferReader(raw)
                        with(InterfaceDecoder()) { component.read(reader) }
                        check(reader.readableBytes() == 0)
                        roots.addAll(component.hooks().values.map { it.script }.filter { it >= 0 })
                        if (component.type == 5 && component.defaultImage >= 0) sprites.add(component.defaultImage)
                        if (component.type == 4 && component.fontId >= 0) fonts.add(component.fontId)
                        if (component.type == 6) blockers.add("Interface $id/$file has a model dependency requiring a separate visual audit")
                        val encoded = BufferWriter(1 shl 20).also { writer -> with(InterfaceEncoder()) { writer.encode(component) } }.toArray()
                        val roundtrip = InterfaceComponentDefinition(id = component.id)
                        with(InterfaceDecoder()) { roundtrip.read(BufferReader(encoded)) }
                        if (roundtrip != component) blockers.add("Interface $id/$file changes fields during native re-encoding")
                        val staged = extracted.resolve("$id/$file.bin")
                        val stageExact = Files.isRegularFile(staged) && raw.contentEquals(Files.readAllBytes(staged))
                        if (!stageExact) blockers.add("Extracted interface $id/$file does not match donor")
                        buildJsonObject {
                            put("file", file); put("sha256", hash(raw)); put("extractedMatchesDonor", stageExact)
                            put("nativeRoundtrip", component == roundtrip)
                            put("nativeBytesIdentical", encoded.contentEquals(raw))
                            put("hooks", buildJsonObject { component.hooks().forEach { (name, hook) -> put(name, hook.script) } })
                        }
                    }
                    val occupied = target.files(Index.INTERFACES, id).isNotEmpty()
                    if (occupied) blockers.add("Interface archive $id is occupied")
                    buildJsonObject { put("id", id); put("occupied", occupied); put("components", JsonArray(components)) }
                }
                fun dependency(index: Int, id: Int, label: String): JsonObject {
                    val donor = source.data(index, id, 0)
                    val native = target.data(index, id, 0)
                    val same = donor != null && donor.contentEquals(native)
                    if (!same) blockers.add("$label $id is ${if (native == null) "missing" else "different"} in the destination")
                    return buildJsonObject {
                        put("index", index); put("id", id); put("identical", same)
                        put("sourceSha256", donor?.let(::hash)); put("targetSha256", native?.let(::hash))
                    }
                }
                val graphics = sprites.map { dependency(Index.GRAPHICS, it, "Sprite") }
                val fontReports = fonts.flatMap { listOf(dependency(Index.GRAPHICS, it, "Font sprite"), dependency(Index.FONT_METRICS, it, "Font metrics")) }
                val pending = ArrayDeque(roots.sorted())
                val visited = mutableSetOf<Int>()
                val scripts = mutableListOf<JsonObject>()
                while (pending.isNotEmpty()) {
                    val id = pending.removeFirst()
                    if (!visited.add(id)) continue
                    require(visited.size <= 4096) { "Unbounded donor GOSUB graph" }
                    val raw = requireNotNull(source.data(Index.CLIENT_SCRIPTS, id, 0)) { "Missing donor script $id" }
                    val donor = decodeDonor(raw, ordered)
                    // Source TextureLoader case465 -> Class467.method6024 -> getClientScript(operand).
                    val calls = donor.instructions.filter { it.opcode == 465 }.map { (it.operand as Int) }.toSet()
                    pending.addAll(calls.sorted())
                    val targetRaw = target.data(Index.CLIENT_SCRIPTS, id, 0)
                    val native = targetRaw?.let { Cs2Codec.decode(it) }
                    val countEqual = native?.instructions?.size == donor.instructions.size
                    val operandsEqual = countEqual && donor.instructions.zip(native!!.instructions).all { (a, b) ->
                        a.operand == when (b.op) { Cs2Op.PUSH_CONSTANT_STRING -> b.strOperand; Cs2Op.PUSH_LONG_CONSTANT -> b.longOperand; else -> b.intOperand }
                    }
                    val nativeRoundtrip = native != null && Cs2Codec.encode(native).contentEquals(targetRaw)
                    val signatureEqual = targetRaw != null && donor.header.contentEquals(header(targetRaw))
                    // Equal operands alone do not establish semantic opcode equivalence.
                    blockers.add("Script $id requires semantic review against native opcodes" +
                        if (operandsEqual) " (same instruction operands)" else " (different instruction count or operands)")
                    scripts += buildJsonObject {
                        put("id", id); put("sourceSha256", hash(raw)); put("targetSha256", targetRaw?.let(::hash))
                        put("sourceInstructions", donor.instructions.size); put("targetInstructions", native?.size)
                        put("operandsIdentical", operandsEqual); put("headerAndSwitchesIdentical", signatureEqual)
                        put("targetNativeRoundtrip", nativeRoundtrip); put("gosub", JsonArray(calls.sorted().map(::JsonPrimitive)))
                        put("sourceOpcodes", JsonArray(donor.instructions.map { it.opcode }.toSet().sorted().map(::JsonPrimitive)))
                    }
                }
                // Preserve the existing target's custom script44 ->6570/6572/6574 sprite theme.
                val targetPending = ArrayDeque(roots.sorted())
                val nativeVisited = mutableSetOf<Int>()
                while (targetPending.isNotEmpty()) {
                    val id = targetPending.removeFirst()
                    if (!nativeVisited.add(id)) continue
                    require(nativeVisited.size <= 4096)
                    val raw = requireNotNull(target.data(Index.CLIENT_SCRIPTS, id, 0)) { "Missing target script $id" }
                    val native = Cs2Codec.decode(raw)
                    check(raw.contentEquals(Cs2Codec.encode(native)))
                    targetPending.addAll(native.instructions.filter { it.op == Cs2Op.GOSUB_WITH_PARAMS }.map { it.intOperand })
                }
                check(sourceSnapshot == InfernoDependencyPlan.snapshot(source) && targetSnapshot == InfernoDependencyPlan.snapshot(target))
                buildJsonObject {
                    put("scope", "chambers-interface-readonly-dependencies")
                    put("sourceCache", sourcePath.toAbsolutePath().normalize().toString()); put("targetCache", targetPath.toAbsolutePath().normalize().toString())
                    put("donorOpcodeTableSha256", hash(Files.readAllBytes(tablePath)))
                    put("donorOpcodeDefinitionsSha256", hash(Files.readAllBytes(definitionsPath)))
                    put("donorScriptReaderSha256", hash(Files.readAllBytes(readerPath)))
                    put("interfaces", JsonArray(interfaceReports)); put("sprites", JsonArray(graphics)); put("fonts", JsonArray(fontReports))
                    put("scriptRoots", JsonArray(roots.sorted().map(::JsonPrimitive))); put("scripts", JsonArray(scripts))
                    put("nativeScriptClosure", JsonArray(nativeVisited.sorted().map(::JsonPrimitive)))
                    put("blockers", JsonArray(blockers.map(::JsonPrimitive)))
                    put("runtimePromotionAllowed", false); put("packedCachesUnchanged", true)
                }
            }
        }
        Files.writeString(reportPath, Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), report), CREATE_NEW)
        println("Read-only Chambers interface audit: $reportPath (runtime promotion blocked)")
    }

    private fun header(raw: ByteArray): ByteArray {
        require(raw.size >= 19)
        val switches = ((raw[raw.lastIndex - 1].toInt() and 255) shl 8) or (raw.last().toInt() and 255)
        val start = raw.size - 2 - switches - 16
        require(start in 1 until raw.size)
        return raw.copyOfRange(start, raw.size)
    }

    private fun decodeDonor(raw: ByteArray, table: List<DonorOp>): DonorScript {
        val trailer = header(raw)
        val end = raw.size - trailer.size
        val count = BufferReader(trailer).readInt()
        require(count in 0..100000)
        val reader = BufferReader(raw)
        reader.readString()
        val instructions = mutableListOf<Instruction>()
        while (reader.position() < end) {
            require(instructions.size < count)
            val opcode = reader.readUnsignedShort()
            val op = table.getOrNull(opcode) ?: error("Unknown donor opcode $opcode")
            val operand: Any = when (op.field) {
                "aClass394_4925" -> reader.readString()
                "aClass394_4227" -> reader.readLong()
                else -> if (op.large) reader.readInt() else reader.readUnsignedByte()
            }
            instructions.add(Instruction(opcode, operand))
        }
        require(reader.position() == end && instructions.size == count)
        return DonorScript(instructions, trailer)
    }
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
