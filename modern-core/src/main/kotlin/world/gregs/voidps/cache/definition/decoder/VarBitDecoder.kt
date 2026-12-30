package world.gregs.voidps.cache.definition.decoder

import world.gregs.voidps.buffer.read.Reader
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.DefinitionDecoder
import world.gregs.voidps.cache.Index.VAR_BIT
import world.gregs.voidps.cache.definition.data.VarBitDefinition
import world.gregs.voidps.cache.definition.encoder.VarBitEncoder

class VarBitDecoder : DefinitionDecoder<VarBitDefinition>(VAR_BIT) {

    override fun size(cache: Cache): Int {
        val archive = cache.lastArchiveId(index)
        return if (archive < 0) -1 else archive * 0x400 + cache.lastFileId(index, archive)
    }

    private val encoder = VarBitEncoder()

    override fun create(size: Int) = Array(size) { VarBitDefinition(it) }

    override fun canonicalOpcodes(definition: VarBitDefinition): IntArray = encoder.opcodes(definition)

    override fun getFile(id: Int) = id and 0x3ff

    override fun getArchive(id: Int) = id ushr 10

    override fun VarBitDefinition.read(opcode: Int, buffer: Reader) {
        if (opcode != 1) {
            error("Unhandled varbit definition opcode: $opcode for def $id")
        }
        index = buffer.readShort()
        startBit = buffer.readUnsignedByte()
        endBit = buffer.readUnsignedByte()
    }
}