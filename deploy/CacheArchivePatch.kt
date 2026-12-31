package org.drynor.deploy

import world.gregs.voidps.cache.store.*
import world.gregs.voidps.cache.source.*
import world.gregs.voidps.cache.source.codec.*
import java.io.File
import java.security.MessageDigest
import java.util.Properties

/** Offline container delta. The allowlist comes from committed source owners, never from a full repack. */
object CacheArchivePatch {
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun props(file: File) = Properties().also { file.inputStream().use(it::load) }
    private fun save(properties: Properties, file: File) = file.outputStream().use { properties.store(it, "Bounded cache release") }
    private fun table(store: FileStore, index: Int) = store.read(255, index)?.let { ReferenceTable.decode(Container.decode(it).data()) }
    private fun snapshot(store: FileStore): Map<String, String> = buildMap {
        for (index in 0 until IndexNames.COUNT) {
            val reference = table(store, index) ?: continue
            for (entry in reference.archives) put("$index/${entry.id}", hash(requireNotNull(store.read(index, entry.id))))
        }
    }
    @JvmStatic fun main(args: Array<String>) {
        when (args.firstOrNull()) {
            "audit" -> {
                require(args.size == 3)
                val output = File(args[2]).canonicalFile.also { it.mkdirs() }
                FileStore.open(File(args[1]), writable = false).use { store ->
                    for (index in 0 until IndexNames.COUNT) store.read(255, index)?.let { File(output, "table-$index.bin").writeBytes(it) }
                    val hashes = Properties().also { it.putAll(snapshot(store)) }
                    save(hashes, File(output, "archives.properties"))
                    println("Read-only audit: ${hashes.size} archive hashes")
                }
            }
            "prepare" -> {
                require(args.size in 6..7)
                val source = SourceTree.open(File(args[2]))
                val paths = File(args[3]).readLines().filter { it.isNotBlank() }
                val observed = File(args[4]).canonicalFile
                val output = File(args[5]).canonicalFile.also { it.mkdirs() }
                val allowed = paths.mapNotNull { path ->
                    val index = IndexNames.index(path.substringBefore('/'))
                    if (index < 0 || path.endsWith("/index.json") || path.endsWith(".d.ts")) null
                    else when (val owner = SourceCodecs.codec(index).owner(source.indexDirectory(index), path.substringAfter('/'))) {
                        is Owner.Archive -> "$index/${owner.id}"
                        else -> null
                    }
                }.toSet()
                val baseline = props(File(observed, "archives.properties"))
                val plan = Properties()
                FileStore.open(File(args[1]), writable = false).use { local ->
                    val hashes = snapshot(local)
                    val allDelta = hashes.filter { (address, value) -> baseline.getProperty(address) != value }
                    val retained = args.getOrNull(6)?.let { props(File(it)) } ?: Properties()
                    val retainAddresses = retained.stringPropertyNames().filter { it.endsWith(".reason") }.map { it.removeSuffix(".reason") }.toSet()
                    for (address in retainAddresses) {
                        check(address !in allowed) { "Cannot retain an explicitly changed source archive: $address" }
                        check(hashes[address] == retained.getProperty("$address.local"))
                        check(baseline.getProperty(address) == retained.getProperty("$address.remote"))
                    }
                    val delta = allDelta.filterKeys { it !in retainAddresses }
                    File(output, "retained-production.txt").writeText(retainAddresses.sorted().joinToString("\n"))
                    val unknown = delta.keys - allowed
                    File(output, "unowned-delta.txt").writeText(unknown.sorted().joinToString("\n"))
                    check(unknown.isEmpty()) { "${unknown.size} runtime changes lack committed source owners; see unowned-delta.txt" }
                    check(delta.isNotEmpty())
                    val byIndex = delta.keys.groupBy { it.substringBefore('/').toInt() }
                    for ((index, addresses) in byIndex) {
                        val oldBytes = File(observed, "table-$index.bin").readBytes()
                        val remote = ReferenceTable.decode(Container.decode(oldBytes).data())
                        val current = requireNotNull(table(local, index))
                        check(remote.named == current.named && remote.whirlpool == current.whirlpool)
                        for (address in addresses) {
                            val id = address.substringAfter('/').toInt()
                            val entry = requireNotNull(current.archive(id))
                            val target = remote.archiveOrCreate(id)
                            target.nameHash = entry.nameHash; target.crc = entry.crc
                            target.version = entry.version; target.whirlpool = entry.whirlpool?.clone()
                            target.files.clear(); entry.files.forEach { target.files.add(FileEntry(it.id, it.nameHash)) }
                            val bytes = requireNotNull(local.read(index, id))
                            File(output, "after-$index-$id.bin").writeBytes(bytes)
                            plan["$address.before"] = baseline.getProperty(address, "absent")
                            plan["$address.after"] = hash(bytes)
                        }
                        if (remote.format >= 6) remote.revision++
                        val next = Container.compress(remote.encode(), Compression.GZIP, null).encode()
                        File(output, "after-table-$index.bin").writeBytes(next)
                        plan["table.$index.before"] = hash(oldBytes)
                        plan["table.$index.after"] = hash(next)
                    }
                    plan["archives"] = delta.keys.sorted().joinToString(",")
                    plan["indices"] = byIndex.keys.sorted().joinToString(",")
                    save(plan, File(output, "patch.properties"))
                    println("Prepared ${delta.size} source-owned archives across ${byIndex.size} indices; ${hashes.size - delta.size} unrelated archives retained")
                }
            }
            "apply" -> {
                require(args.size == 4 && args[3] == "--consumers-stopped")
                val directory = File(args[2]).canonicalFile
                val plan = props(File(directory, "patch.properties"))
                val addresses = plan.getProperty("archives").split(',')
                val indices = plan.getProperty("indices").split(',').map(String::toInt)
                val before = FileStore.open(File(args[1]), writable = false).use { store ->
                    for (index in indices) {
                        check(hash(requireNotNull(store.read(255, index))) == plan.getProperty("table.$index.before")) { "Reference table $index changed" }
                        check(hash(File(directory, "after-table-$index.bin").readBytes()) == plan.getProperty("table.$index.after"))
                    }
                    for (address in addresses) {
                        val (index, id) = address.split('/').map(String::toInt)
                        check(store.read(index, id)?.let(::hash) ?: "absent" == plan.getProperty("$address.before")) { "Runtime archive changed: $address" }
                        check(hash(File(directory, "after-$index-$id.bin").readBytes()) == plan.getProperty("$address.after"))
                    }
                    snapshot(store)
                }
                // Keep only overwritten containers and reference tables as the bounded rollback delta.
                FileStore.open(File(args[1]), writable = true).use { store ->
                    for (index in indices) File(directory, "before-table-$index.bin").writeBytes(requireNotNull(store.read(255, index)))
                    for (address in addresses) {
                        val (index, id) = address.split('/').map(String::toInt)
                        store.read(index, id)?.let { File(directory, "before-$index-$id.bin").writeBytes(it) }
                    }
                    for (address in addresses) {
                        val (index, id) = address.split('/').map(String::toInt)
                        store.write(index, id, File(directory, "after-$index-$id.bin").readBytes())
                    }
                    for (index in indices) {
                        val bytes = File(directory, "after-table-$index.bin").readBytes()
                        check(hash(bytes) == plan.getProperty("table.$index.after"))
                        store.write(255, index, bytes)
                    }
                }
                FileStore.open(File(args[1]), writable = false).use { store ->
                    val after = snapshot(store)
                    check(before.all { (key, value) -> key in addresses || after[key] == value }) { "Unrelated archive changed" }
                    check((after.keys - before.keys).all { it in addresses })
                    addresses.forEach { check(after[it] == plan.getProperty("$it.after")) }
                    File(directory, "verified-install.txt").writeText("${addresses.size} archive containers verified; unrelated archives retained.\n")
                    println("Applied ${addresses.size} archives; unrelated archive hashes verified")
                }
            }
            "rollback" -> {
                require(args.size == 4 && args[3] == "--consumers-stopped")
                val directory = File(args[2]).canonicalFile
                val plan = props(File(directory, "patch.properties"))
                val addresses = plan.getProperty("archives").split(',')
                val indices = plan.getProperty("indices").split(',').map(String::toInt)
                val before = FileStore.open(File(args[1]), writable = false).use { store ->
                    for (index in indices) {
                        check(hash(requireNotNull(store.read(255, index))) == plan.getProperty("table.$index.after"))
                        check(hash(File(directory, "before-table-$index.bin").readBytes()) == plan.getProperty("table.$index.before"))
                    }
                    for (address in addresses) {
                        val (index, id) = address.split('/').map(String::toInt)
                        check(hash(requireNotNull(store.read(index, id))) == plan.getProperty("$address.after"))
                        if (plan.getProperty("$address.before") != "absent")
                            check(hash(File(directory, "before-$index-$id.bin").readBytes()) == plan.getProperty("$address.before"))
                    }
                    snapshot(store)
                }
                FileStore.open(File(args[1]), writable = true).use { store ->
                    for (address in addresses) {
                        val (index, id) = address.split('/').map(String::toInt)
                        if (plan.getProperty("$address.before") == "absent") store.remove(index, id)
                        else store.write(index, id, File(directory, "before-$index-$id.bin").readBytes())
                    }
                    for (index in indices) store.write(255, index, File(directory, "before-table-$index.bin").readBytes())
                }
                FileStore.open(File(args[1]), writable = false).use { store ->
                    val after = snapshot(store)
                    check(before.all { (key, value) -> key in addresses || after[key] == value })
                    for (address in addresses) check((after[address] ?: "absent") == plan.getProperty("$address.before"))
                    File(directory, "verified-rollback.txt").writeText("Bounded rollback verified; unrelated archives retained.\n")
                    println("Rolled back ${addresses.size} archives; unrelated archive hashes verified")
                }
            }
            else -> error("audit <cache> <out> | prepare <cache> <source> <changed-paths> <audit> <out> | apply/rollback <cache> <patch> --consumers-stopped")
        }
    }
}
