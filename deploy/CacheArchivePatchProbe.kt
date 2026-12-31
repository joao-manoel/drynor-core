package org.drynor.deploy

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Properties
import world.gregs.voidps.cache.store.*

/** Exercises the real patch writer against a tiny disposable store, including rejection before mutation. */
object CacheArchivePatchProbe {
    @JvmStatic fun main(args: Array<String>) {
        val root = Files.createTempDirectory("drynor-cache-delta-probe").toFile()
        try {
            val cache = File(root, "cache")
            val patch = File(root, "patch").also { it.mkdirs() }
            fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            fun container(text: String) = Container.compress(text.toByteArray(), Compression.GZIP, null).encode()
            fun table(revision: Int): ByteArray {
                val table = ReferenceTable(revision = revision)
                for (id in listOf(1, 2)) table.archiveOrCreate(id).files.add(FileEntry(0))
                return Container.compress(table.encode(), Compression.GZIP, null).encode()
            }
            val old = container("before")
            val next = container("after")
            val untouched = container("unrelated")
            val oldTable = table(1)
            val nextTable = table(2)
            FileStore.create(cache, 13).use {
                it.write(12, 1, old); it.write(12, 2, untouched); it.write(255, 12, oldTable)
            }
            val plan = Properties().also {
                it["archives"] = "12/1"; it["indices"] = "12"
                it["12/1.before"] = hash(old); it["12/1.after"] = hash(next)
                it["table.12.before"] = hash(oldTable); it["table.12.after"] = hash(nextTable)
            }
            File(patch, "patch.properties").outputStream().use { plan.store(it, "fixture") }
            File(patch, "after-12-1.bin").writeBytes(next)
            File(patch, "after-table-12.bin").writeBytes(byteArrayOf(0))
            check(runCatching { CacheArchivePatch.main(arrayOf("apply", cache.path, patch.path, "--consumers-stopped")) }.isFailure)
            FileStore.open(cache).use { check(it.read(12, 1)!!.contentEquals(old)); check(it.read(255, 12)!!.contentEquals(oldTable)) }
            File(patch, "after-table-12.bin").writeBytes(nextTable)
            CacheArchivePatch.main(arrayOf("apply", cache.path, patch.path, "--consumers-stopped"))
            FileStore.open(cache).use { check(it.read(12, 1)!!.contentEquals(next)); check(it.read(12, 2)!!.contentEquals(untouched)) }
            CacheArchivePatch.main(arrayOf("rollback", cache.path, patch.path, "--consumers-stopped"))
            FileStore.open(cache).use { check(it.read(12, 1)!!.contentEquals(old)); check(it.read(12, 2)!!.contentEquals(untouched)); check(it.read(255, 12)!!.contentEquals(oldTable)) }
            println("PASS: corrupt payload rejected without mutation; apply and bounded rollback preserve unrelated archives")
        } finally {
            check(root.canonicalFile.parentFile == File(System.getProperty("java.io.tmpdir")).canonicalFile)
            root.deleteRecursively()
        }
    }
}
