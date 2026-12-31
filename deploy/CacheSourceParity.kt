package org.drynor.deploy

import org.drynor.cs2.*
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.source.*
import world.gregs.voidps.cache.source.codec.*
import java.io.File
import java.util.Properties
import java.security.MessageDigest

/** Small read-only investigation of source/runtime drift before a release. */
object CacheSourceParity {
    private val addresses = listOf(12 to 73, 12 to 711, 12 to 6689, 12 to 6692, 12 to 6693, 19 to 185)
    @JvmStatic fun main(args: Array<String>) {
        val output = File(args.last()).canonicalFile.also { it.mkdirs() }
        if (args[0] == "dump") {
            require(args.size == 3)
            FileCache(args[1], writable = false).use { cache ->
                for ((index, id) in addresses) for (file in cache.files(index, id))
                    File(output, "remote-$index-$id-$file.bin").writeBytes(requireNotNull(cache.data(index, id, file)))
            }
            println("Read-only dump of six cache assets")
            return
        }
        require(args[0] == "compare" && args.size == 5)
        val observed = Properties().also { File(args[3], "archives.properties").inputStream().use(it::load) }
        val retained = Properties()
        fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val tree = SourceTree.open(File(args[2]))
        val folder = tree.indexDirectory(12).toFile()
        val context = Cs2SourceContext.read(folder)
        val project = Cs2SourceProject(context, folder)
        fun canonical(id: Int, bytes: ByteArray) = Cs2Emitter(Cs2Structurer(Cs2Codec.decode(bytes), id, context).structure()).emit()
        FileCache(args[1], writable = false).use { cache ->
            for ((index, id) in addresses) {
                if (index == 12) {
                    val local = requireNotNull(cache.data(index, id, 0))
                    val remote = File(output, "remote-$index-$id-0.bin").readBytes()
                    val path = project.fileFor(id)
                    val compiled = project.compileFile(path)
                    val source = compiled.compiled ?: error(compiled.diagnostic.toString())
                    val a = canonical(id, local); val b = canonical(id, remote); val c = canonical(id, source.bytes)
                    check(c == b) { "Versioned source does not match production for $index/$id" }
                    retained["$index/$id.reason"] = if (a == b) "Equivalent script; retain production container" else "Versioned source matches production; local runtime regressed"
                    retained["$index/$id.source"] = hash(path.readBytes())
                    File(output, "local-$index-$id.ts").writeText(a)
                    File(output, "remote-$index-$id.ts").writeText(b)
                    File(output, "source-$index-$id.ts").writeText(c)
                    println("$index/$id path=${path.relativeTo(tree.directory.toFile()).invariantSeparatorsPath} local=remote:${a == b} source=local:${c == a} source=remote:${c == b}")
                } else {
                    val files = cache.files(index, id)
                    val remoteIds = output.listFiles()!!.mapNotNull { Regex("remote-$index-$id-(\\d+)\\.bin").matchEntire(it.name)?.groupValues?.get(1)?.toInt() }.toSet()
                    check(remoteIds == files.toSet())
                    for (file in files) {
                        val local = requireNotNull(cache.data(index, id, file))
                        val remote = File(output, "remote-$index-$id-$file.bin").readBytes()
                        check(local.contentEquals(remote)) { "Item payload differs; investigate before retaining $index/$id/$file" }

                    }
                    retained["$index/$id.reason"] = "All item files identical; retain production container"
                    println("$index/$id all payload files identical")
                }
                retained["$index/$id.local"] = hash(requireNotNull(cache.container(index, id)))
                retained["$index/$id.remote"] = observed.getProperty("$index/$id")
            }
        }
        File(output, "retained-drift.properties").outputStream().use { retained.store(it, "Source/runtime parity checked before retaining production") }
    }
}
