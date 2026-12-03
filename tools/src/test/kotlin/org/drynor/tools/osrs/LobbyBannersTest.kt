package org.drynor.tools.osrs

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import world.gregs.voidps.cache.FileCache
import world.gregs.voidps.cache.Index
import world.gregs.voidps.cache.secure.CRC
import world.gregs.voidps.cache.store.*
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.*

class LobbyBannersTest {
    @Test fun `Chambers replacement leaves Cerberus Kraken and unrelated archives byte identical`() {
        val temporary = Files.createTempDirectory("drynor-chambers-banner-test-")
        try {
            val packed = temporary.resolve("cache")
            val original = LobbyBanners.encode(png(temporary.resolve("original.png"), 0xff663311.toInt()))
            val chambers = png(temporary.resolve("chambers.png"), 0xff336633.toInt())
            FileStore.create(packed.toFile(), 9).use { store ->
                for (index in 0 until 9) {
                    val table = ReferenceTable(named = true, whirlpool = true)
                    for (id in if (index == Index.GRAPHICS) LobbyBanners.ids + 42 else listOf(1)) {
                        val container = Container.compress(original, Compression.GZIP, 20)
                        val bytes = container.encode()
                        store.write(index, id, bytes)
                        table.archiveOrCreate(id).also {
                            it.nameHash = 100 + id
                            it.version = 20
                            it.crc = CRC.calculate(bytes, 0, bytes.size - 2)
                            it.whirlpool = container.whirlpool()
                            it.files.add(FileEntry(0, 200 + id))
                        }
                    }
                    store.write(255, index, Container.compress(table.encode(), Compression.GZIP, null).encode())
                }
            }
            val retained = FileCache(packed.toString(), writable = false).use { cache ->
                (LobbyBanners.ids - LobbyBanners.chambersIds + 42).associateWith {
                    requireNotNull(cache.container(Index.GRAPHICS, it))
                }
            }
            val report = temporary.resolve("apply.json")
            LobbyBanners.runChambers(listOf("apply", packed.toString(), chambers.toString(), report.toString()))
            FileCache(packed.toString(), writable = false).use { cache ->
                for ((id, container) in retained) assertContentEquals(container, cache.container(Index.GRAPHICS, id))
                for (id in LobbyBanners.chambersIds) {
                    assertContentEquals(LobbyBanners.encode(chambers), cache.data(Index.GRAPHICS, id, 0))
                    assertEquals(21, cache.referenceTable(Index.GRAPHICS)!!.archive(id)!!.version)
                }
            }
            val result = Json.parseToJsonElement(Files.readString(report)).jsonObject
            assertEquals(result["unaffectedSignatureBefore"], result["unaffectedSignatureAfter"])
            assertEquals("applied-readback-verified", result["status"]!!.jsonPrimitive.content)
        } finally { remove(temporary) }
    }

    @Test fun `opaque black receives nonzero palette index and remains opaque after native decoding`() {
        val temporary = Files.createTempDirectory("lobby-banners-test-")
        try {
            val bytes = LobbyBanners.encode(png(temporary.resolve("black.png"), 0xff000000.toInt()))
            val graphic = world.gregs.voidps.cache.definition.data.GraphicDefinition(0)
            world.gregs.voidps.cache.definition.decoder.GraphicDecoder().readLoop(graphic, world.gregs.voidps.buffer.read.BufferReader(bytes))
            val frame = graphic.graphics!!.single()
            assertTrue(frame.raster.all { (it.toInt() and 255) != 0 })
            assertTrue(frame.raster.all { frame.palette[it.toInt() and 255] == 1 })
            assertTrue(frame.alpha == null || frame.alpha!!.all { (it.toInt() and 255) == 255 })
        } finally { remove(temporary) }
    }
    @Test fun `audit and bounded replacement preserve every unrelated container and banner name`() {
        val temporary = Files.createTempDirectory("lobby-banners-test-")
        try {
            val packed = temporary.resolve("cache")
            val cerberus = png(temporary.resolve("cerberus.png"), 0xffaa3300.toInt())
            val kraken = png(temporary.resolve("kraken.png"), 0xff0044aa.toInt())
            val old = LobbyBanners.encode(png(temporary.resolve("old.png"), 0xff555555.toInt()))
            val unrelated = byteArrayOf(1, 2, 3, 4)
            FileStore.create(packed.toFile(), 13).use { store ->
                for (index in 0 until 13) {
                    val table = ReferenceTable(named = index == Index.GRAPHICS, whirlpool = index == Index.GRAPHICS)
                    val archives = when (index) {
                        Index.GRAPHICS -> LobbyBanners.ids + 42
                        12 -> listOf(3014)
                        else -> emptyList()
                    }
                    for (id in archives) {
                        val payload = if (id in LobbyBanners.ids && index == Index.GRAPHICS) old else unrelated
                        val container = Container.compress(payload, Compression.GZIP, 7)
                        val bytes = container.encode()
                        store.write(index, id, bytes)
                        table.archiveOrCreate(id).also {
                            it.nameHash = id + 100
                            it.version = 7
                            it.crc = CRC.calculate(bytes, 0, bytes.size - 2)
                            if (table.whirlpool) it.whirlpool = container.whirlpool()
                            it.files.add(FileEntry(0, id + 200))
                        }
                    }
                    store.write(255, index, Container.compress(table.encode(), Compression.GZIP, null).encode())
                }
            }
            val audit = temporary.resolve("audit.json")
            LobbyBanners.run(listOf("audit", packed.toString(), cerberus.toString(), kraken.toString(), audit.toString()))
            FileCache(packed.toString(), writable = false).use { cache ->
                assertContentEquals(old, cache.data(Index.GRAPHICS, 11910, 0))
                assertEquals(7, cache.referenceTable(Index.GRAPHICS)!!.archive(11955)!!.version)
            }
            val report = temporary.resolve("apply.json")
            LobbyBanners.run(listOf("apply", packed.toString(), cerberus.toString(), kraken.toString(), report.toString()))
            FileCache(packed.toString(), writable = false).use { cache ->
                assertContentEquals(LobbyBanners.encode(cerberus), cache.data(Index.GRAPHICS, 11955, 0))
                assertContentEquals(LobbyBanners.encode(kraken), cache.data(Index.GRAPHICS, 11910, 0))
                assertContentEquals(unrelated, cache.data(Index.GRAPHICS, 42, 0))
                assertContentEquals(unrelated, cache.data(12, 3014, 0))
                for (id in LobbyBanners.ids) {
                    val entry = cache.referenceTable(Index.GRAPHICS)!!.archive(id)!!
                    assertEquals(id + 100, entry.nameHash)
                    assertEquals(id + 200, entry.file(0)!!.nameHash)
                    assertEquals(8, entry.version)
                }
            }
            val json = Json.parseToJsonElement(Files.readString(report)).jsonObject
            assertEquals(json["unaffectedSignatureBefore"], json["unaffectedSignatureAfter"])
            assertEquals("applied-readback-verified", json["status"]!!.jsonPrimitive.content)
            assertFailsWith<IllegalArgumentException> {
                LobbyBanners.run(listOf("apply", packed.toString(), cerberus.toString(), kraken.toString(), report.toString()))
            }
        } finally { remove(temporary) }
    }

    @Test fun `rejects wrong dimensions transparent pixels and uncontrolled truecolour quantization`() {
        val temporary = Files.createTempDirectory("lobby-banners-test-")
        try {
            assertFailsWith<IllegalArgumentException> { LobbyBanners.encode(png(temporary.resolve("small.png"), 0xff000000.toInt(), 100, 20)) }
            assertFailsWith<IllegalArgumentException> { LobbyBanners.encode(png(temporary.resolve("alpha.png"), 0x00555555)) }
            val image = BufferedImage(LobbyBanners.WIDTH, LobbyBanners.HEIGHT, BufferedImage.TYPE_INT_RGB)
            for (x in 0 until image.width) image.setRGB(x, 0, x)
            val path = temporary.resolve("too-many.png")
            ImageIO.write(image, "png", path.toFile())
            assertFailsWith<IllegalArgumentException> { LobbyBanners.encode(path) }
        } finally { remove(temporary) }
    }

    private fun png(path: Path, colour: Int, width: Int = LobbyBanners.WIDTH, height: Int = LobbyBanners.HEIGHT): Path {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, width, height, IntArray(width * height) { colour }, 0, width)
        check(ImageIO.write(image, "png", path.toFile()))
        return path
    }

    private fun remove(path: Path) {
        val root = path.toRealPath()
        val temporary = Path.of(System.getProperty("java.io.tmpdir")).toRealPath()
        check(root.startsWith(temporary) && root != temporary)
        Files.walk(root).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach(Files::delete) }
    }
}
