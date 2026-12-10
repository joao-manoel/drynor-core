package org.drynor.core.clan

class ClanVarPacker(private val layout: ClanVarLayout = ClanVarLayout.cache) {

    private val bases = IntArray(layout.size)
    private val written = BooleanArray(layout.size)

    init {
        check(layout.size > 0) { "clan var definitions are not loaded" }
    }

    operator fun set(id: Int, value: Int) {
        val clanVar = layout.of(id)
        require(clanVar.packable) { "varclan $id is a ${clanVar.kind} and is never packed" }
        require(clanVar.fits(value)) { "$value does not fit varclan $id, bits ${clanVar.startBit}..${clanVar.endBit} of ${clanVar.baseVar}" }
        bases[clanVar.baseVar] = clanVar.write(bases[clanVar.baseVar], value)
        written[clanVar.baseVar] = true
    }

    operator fun set(id: Int, value: Boolean) = set(id, if (value) 1 else 0)

    operator fun get(id: Int): Int {
        val clanVar = layout.of(id)
        return clanVar.read(bases[clanVar.baseVar])
    }

    fun packed(): Map<Int, Int> {
        val packed = LinkedHashMap<Int, Int>()
        for (base in bases.indices) if (written[base]) packed[base] = bases[base]
        return packed
    }
}
