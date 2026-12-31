package org.drynor.deploy

import org.drynor.cs2.*
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.FileCache
import java.io.File
import java.security.MessageDigest
import java.util.Properties

/** Offline two-script overlay. Does not launch game code, connect to Mongo or rebuild the cache. */
object CacheScriptPatch {
    private val scripts = mapOf(6800 to "drynor_onboarding_guide", 6801 to "drynor_onboarding_pulse")
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun snapshot(cache: Cache): Map<String, String> = buildMap {
        for (index in cache.indices()) for (archive in cache.archiveIds(index))
            put("$index/$archive", hash(requireNotNull(cache.container(index, archive))))
    }
    @JvmStatic fun main(args: Array<String>) {
        when (args.firstOrNull()) {
            "audit" -> {
                require(args.size == 3)
                val output = File(args[2]).canonicalFile.also { it.mkdirs() }
                FileCache(args[1], writable = false).use { cache ->
                    val metadata = Properties()
                    for (id in scripts.keys) {
                        val bytes = requireNotNull(cache.data(12, id, 0))
                        Cs2Codec.decode(bytes)
                        File(output, "before-$id.bin").writeBytes(bytes)
                        metadata["$id.before"] = hash(bytes)
                    }
                    File(output, "audit.properties").outputStream().use { metadata.store(it, "Read-only runtime script audit") }
                }
                println("Audited only scripts ${scripts.keys}; no cache writes")
            }
            "prepare" -> {
                require(args.size == 5)
                val source = File(args[1]).canonicalFile
                val baseline = File(args[2]).canonicalFile
                val observed = File(args[3]).canonicalFile
                val output = File(args[4]).canonicalFile.also { it.mkdirs() }
                val context = Cs2SourceContext.read(source)
                val project = Cs2SourceProject(context, source)
                fun compile(file: File): Cs2SourceProject.Compiled {
                    val result = project.compileFile(file)
                    return result.compiled ?: error(result.diagnostic.toString())
                }
                fun canonical(id: Int, bytes: ByteArray) = Cs2Emitter(Cs2Structurer(Cs2Codec.decode(bytes), id, context).structure()).emit()
                val plan = Properties()
                for ((id, name) in scripts) {
                    val old = compile(File(baseline, "baseline-$id.ts"))
                    val next = compile(File(source, "clientscript/$name.ts"))
                    check(old.scriptId == id && next.scriptId == id)
                    val runtime = File(observed, "before-$id.bin").readBytes()
                    check(canonical(id, runtime) == canonical(id, old.bytes)) { "Runtime $id differs from the recorded Git baseline" }
                    check(Cs2Codec.encode(Cs2Codec.decode(next.bytes)).contentEquals(next.bytes))
                    File(output, "after-$id.bin").writeBytes(next.bytes)
                    File(output, "before-$id.bin").writeBytes(runtime)
                    plan["$id.before"] = hash(runtime)
                    plan["$id.after"] = hash(next.bytes)
                }
                File(output, "patch.properties").outputStream().use { plan.store(it, "Verified script-only patch") }
                println("Prepared ${scripts.size} scripts; Git baseline matches observed runtime")
            }
            "apply", "rollback" -> {
                require(args.size == 4 && args[3] == "--consumers-stopped")
                val rollback = args[0] == "rollback"
                val directory = File(args[2]).canonicalFile
                val plan = Properties().also { File(directory, "patch.properties").inputStream().use(it::load) }
                val from = if (rollback) "after" else "before"
                val to = if (rollback) "before" else "after"
                val payload = scripts.keys.associateWith { id ->
                    File(directory, "$to-$id.bin").readBytes().also { bytes ->
                        check(hash(bytes) == plan.getProperty("$id.$to"))
                        check(Cs2Codec.encode(Cs2Codec.decode(bytes)).contentEquals(bytes))
                    }
                }
                val before = FileCache(args[1], writable = false).use { cache ->
                    for (id in scripts.keys) check(hash(requireNotNull(cache.data(12, id, 0))) == plan.getProperty("$id.$from")) { "Runtime changed at $id; refusing patch" }
                    snapshot(cache)
                }
                FileCache(args[1], writable = true).use { cache -> payload.forEach { (id, bytes) -> cache.write(12, id, 0, bytes) } }
                FileCache(args[1], writable = false).use { cache ->
                    payload.forEach { (id, bytes) -> check(bytes.contentEquals(cache.data(12, id, 0))) }
                    val after = snapshot(cache)
                    check(after.keys == before.keys)
                    val expected = scripts.keys.map { "12/$it" }.toSet()
                    check(before.keys.filter { before[it] != after[it] }.all { it in expected }) { "Unrelated cache archive changed" }
                    File(directory, "verified-$to.txt").writeText("Readback passed; ${before.size - scripts.size} unrelated archive hashes preserved.\n")
                    println("$to scripts verified; ${before.size - scripts.size} unrelated archives preserved")
                }
            }
            else -> error("audit <cache> <output> | prepare <source> <baseline> <observed> <output> | apply/rollback <cache> <patch> --consumers-stopped")
        }
    }
}
