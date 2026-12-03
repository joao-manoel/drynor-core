package org.drynor.tools.osrs

import world.gregs.voidps.cache.definition.data.ModelDefinition
import world.gregs.voidps.cache.definition.decoder.ModelDecoder
import world.gregs.voidps.cache.definition.encoder.ModelEncoder
import kotlin.test.*

class ChambersPetAssetsTest {
    private fun mesh() = ModelDefinition(id = 1, version = 13, vertexCount = 3, faceCount = 1,
        vertexX = intArrayOf(-4, 8, 0), vertexY = intArrayOf(-8, 12, 0), vertexZ = intArrayOf(-12, 4, 0),
        faceA = intArrayOf(0), faceB = intArrayOf(1), faceC = intArrayOf(2), faceColors = shortArrayOf(-32661),
        faceAlphas = null, faceRenderTypes = null, facePriorities = null, faceTextures = null,
        faceTexturePointers = null, textureTriangleCount = 0, texturesMapping = null, textureFaceX = null,
        textureFaceY = null, textureFaceZ = null, textureCoordU = null, textureCoordV = null,
        vertexNormalsX = null, vertexNormalsY = null, vertexNormalsZ = null, texturesScaleX = null,
        texturesScaleY = null, texturesScaleZ = null, texturesRotation = null, texturesDirection = null,
        texturesSpeed = null, texturesUtrans = null, texturesVtrans = null, vertexSkins = intArrayOf(1, 2, 3),
        vertexSkinFlag = 1)

    @Test fun donorProjectionAddsUnskinnedUvTriangleWithoutChangingAnimatedGeometry() {
        val before = mesh()
        val after = ChambersPetAssets.textureColour(before, -32661, 2247)
        assertContentEquals(shortArrayOf(-32661), before.faceColors)
        assertContentEquals(intArrayOf(-4, 8, 0, 2, 2, 2), after.vertexX)
        assertContentEquals(intArrayOf(-8, 12, 0, -8, 12, -8), after.vertexY)
        assertContentEquals(intArrayOf(-12, 4, 0, -12, -12, 4), after.vertexZ)
        assertContentEquals(intArrayOf(1, 2, 3, 0, 0, 0), after.vertexSkins)
        assertContentEquals(shortArrayOf(2247), after.faceTextures)
        assertContentEquals(shortArrayOf(127), after.faceColors)
        assertContentEquals(byteArrayOf(0), after.faceTexturePointers)
        val bytes = ModelEncoder.encode(after)
        val read = ModelDecoder.read(1, bytes)
        assertContentEquals(after.vertexX, read.vertexX)
        assertContentEquals(after.faceTextures, read.faceTextures)
        assertContentEquals(bytes, ModelEncoder.encode(read))
    }

    @Test fun eachDonorColorAddsProjectionEvenWhenNoFaceMatchesAndAlreadyTexturedFacesCanMatch() {
        val first = ChambersPetAssets.textureColour(mesh(), -32661, 2247)
        val second = ChambersPetAssets.textureColour(first, 24, 2247)
        assertEquals(9, second.vertexCount)
        assertEquals(2, second.textureTriangleCount)
        assertContentEquals(byteArrayOf(0), second.faceTexturePointers)
        val third = ChambersPetAssets.textureColour(second, 2247, 2238)
        assertContentEquals(shortArrayOf(2238), third.faceTextures)
        assertContentEquals(byteArrayOf(2), third.faceTexturePointers)
    }

    @Test fun separateBodyPartsUseTheMergedDonorProjectionPlane() {
        val left = mesh()
        val right = mesh().copy(vertexX = intArrayOf(40, 80, 60), vertexY = intArrayOf(-20, 20, 0), vertexZ = intArrayOf(-40, 40, 0))
        val bounds = ChambersPetAssets.TextureBounds.of(listOf(left, right))
        val a = ChambersPetAssets.textureColour(left, -32661, 2247, bounds)
        val b = ChambersPetAssets.textureColour(right, -32661, 2247, bounds)
        assertContentEquals(intArrayOf(38, 38, 38), a.vertexX.takeLast(3).toIntArray())
        assertContentEquals(a.vertexX.takeLast(3), b.vertexX.takeLast(3))
        assertContentEquals(a.vertexY.takeLast(3), b.vertexY.takeLast(3))
        assertContentEquals(a.vertexZ.takeLast(3), b.vertexZ.takeLast(3))
    }
}
