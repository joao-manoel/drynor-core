package org.drynor.core.clan

import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.definition.data.ClanVarDefinition

enum class ClanVarLayoutKind { INT, LONG, STRING, BIT }

data class ClanVar(val id: Int, val kind: ClanVarLayoutKind, val baseVar: Int = id, val startBit: Int = 0, val endBit: Int = 31) {

    val width: Int get() = endBit - startBit + 1

    private val readMask: Int get() = if (endBit == 31) -1 else (1 shl (endBit + 1)) - 1

    private val fieldMask: Int get() = (readMask ushr startBit) shl startBit

    val packable: Boolean get() = kind == ClanVarLayoutKind.INT || kind == ClanVarLayoutKind.BIT

    fun fits(value: Int): Boolean = width >= Int.SIZE_BITS || value.toLong() in 0L until (1L shl width)

    fun read(base: Int): Int = (base and readMask) ushr startBit

    fun write(base: Int, value: Int): Int = (base and fieldMask.inv()) or ((value shl startBit) and fieldMask)
}

class ClanVarLayout(vars: Collection<ClanVar>) {

    private val byId: Map<Int, ClanVar> = vars.associateBy { it.id }

    private val viewsByBase: Map<Int, List<ClanVar>> = vars
        .filter { it.kind == ClanVarLayoutKind.BIT }
        .groupBy { it.baseVar }
        .mapValues { (_, views) -> views.sortedBy { it.startBit } }

    val size: Int = (byId.keys.maxOrNull() ?: -1) + 1

    operator fun get(id: Int): ClanVar? = byId[id]

    fun of(id: Int): ClanVar = byId[id] ?: throw IllegalArgumentException("varclan $id is not defined")

    fun views(baseVar: Int): List<ClanVar> = viewsByBase[baseVar].orEmpty()

    companion object {
        private const val INT_DESCRIPTOR = 'i'
        private const val BIT_DESCRIPTOR = '\u0001'
        private const val LONG_DESCRIPTOR = 'Œ'
        private const val STRING_DESCRIPTOR = 's'

        val cache: ClanVarLayout by lazy { from(Cache.clanVars).also { check(it.size > 0) { "clan var definitions are not loaded" } } }

        fun from(definitions: Array<ClanVarDefinition>): ClanVarLayout = ClanVarLayout(definitions.mapNotNull(::clanVar))

        fun kindOf(descriptor: Char): ClanVarLayoutKind? = when (descriptor) {
            INT_DESCRIPTOR -> ClanVarLayoutKind.INT
            BIT_DESCRIPTOR -> ClanVarLayoutKind.BIT
            LONG_DESCRIPTOR -> ClanVarLayoutKind.LONG
            STRING_DESCRIPTOR -> ClanVarLayoutKind.STRING
            else -> null
        }

        private fun clanVar(definition: ClanVarDefinition): ClanVar? = when (val kind = kindOf(definition.typeChar)) {
            null -> null
            ClanVarLayoutKind.BIT -> ClanVar(definition.id, kind, definition.baseVar, definition.startBit, definition.endBit)
            else -> ClanVar(definition.id, kind)
        }
    }
}
