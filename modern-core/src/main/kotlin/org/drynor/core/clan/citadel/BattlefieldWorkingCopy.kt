package org.drynor.core.clan.citadel

import org.drynor.core.model.BattlefieldLayout
import kotlin.math.abs

object BattlefieldElementWord {
    const val GRID = 112
    const val PROPS_BITS = 18
    const val TYPE_BITS = 8
    const val TYPES_PER_WORD = 4
    private val X = BattlefieldField(0, 7)
    private val Z = BattlefieldField(7, 7)
    private val PROPS = BattlefieldField(14, PROPS_BITS)
    private val TYPE = BattlefieldField(0, TYPE_BITS)

    fun x(word: Int): Int = X.read(word)

    fun z(word: Int): Int = Z.read(word)

    fun props(word: Int): Int = PROPS.read(word)

    fun word(x: Int, z: Int, props: Int): Int = PROPS.write(Z.write(X.write(0, x), z), props)

    fun type(types: List<Int>, slot: Int): Int = TYPE.read(types[slot / TYPES_PER_WORD] ushr (TYPE_BITS * (slot % TYPES_PER_WORD)))

    fun typeWord(types: IntArray, word: Int): Int {
        var packed = 0
        for (offset in 0 until TYPES_PER_WORD) packed = packed or (TYPE.read(types[word * TYPES_PER_WORD + offset]) shl (TYPE_BITS * offset))
        return packed
    }

    fun props(element: BattlefieldElementType, width: Int, height: Int, options: List<Int>): Int? {
        var props = 0
        if (element.category == BattlefieldCategory.AREA) {
            if (width !in 1..GRID || height !in 1..GRID) return null
            props = BattlefieldCategory.HEIGHT.write(BattlefieldCategory.WIDTH.write(props, width), height)
        }
        element.category.options.forEachIndexed { index, field ->
            val value = options.getOrElse(index) { 0 }
            val count = element.optionCount(index) ?: 0
            if (value != 0 && (value !in 0 until count || value > field.max)) return null
            props = field.write(props, value)
        }
        return props
    }

    fun rect(element: BattlefieldElementType, word: Int): BattlefieldRect {
        val props = props(word)
        if (element.category != BattlefieldCategory.AREA) return BattlefieldRect(x(word), z(word), 1, 1)
        return BattlefieldRect(x(word), z(word), BattlefieldCategory.WIDTH.read(props).coerceAtLeast(1), BattlefieldCategory.HEIGHT.read(props).coerceAtLeast(1))
    }

    fun valid(element: BattlefieldElementType, word: Int): Boolean {
        if (element.wipes) return false
        val props = props(word)
        val area = element.category == BattlefieldCategory.AREA
        val width = if (area) BattlefieldCategory.WIDTH.read(props) else 1
        val height = if (area) BattlefieldCategory.HEIGHT.read(props) else 1
        val options = element.category.options.map { it.read(props) }
        if (props(element, width, height, options) != props) return false
        val rect = rect(element, word)
        return rect.x + rect.width <= GRID && rect.z + rect.height <= GRID
    }
}

data class BattlefieldRect(val x: Int, val z: Int, val width: Int, val height: Int) {
    fun intersects(other: BattlefieldRect): Boolean =
        x < other.x + other.width && other.x < x + width && z < other.z + other.height && other.z < z + height

    fun tiles(): List<Pair<Int, Int>> = (0 until width).flatMap { dx -> (0 until height).map { dz -> (x + dx) to (z + dz) } }

    companion object {
        fun spanning(fromX: Int, fromZ: Int, toX: Int, toZ: Int): BattlefieldRect =
            BattlefieldRect(minOf(fromX, toX), minOf(fromZ, toZ), abs(toX - fromX) + 1, abs(toZ - fromZ) + 1)
    }
}

sealed interface BattlefieldEdit {
    data class Changed(val slots: Set<Int>) : BattlefieldEdit
    data class Refused(val message: String) : BattlefieldEdit
}

class BattlefieldWorkingCopy(private val tables: BattlefieldTables) {
    val elements = IntArray(BattlefieldLayout.ELEMENTS)
    val types = IntArray(BattlefieldLayout.ELEMENTS)

    val placed: Int get() = types.count { it != BattlefieldRules.EMPTY }

    fun typeWord(word: Int): Int = BattlefieldElementWord.typeWord(types, word)

    fun typeWordOf(slot: Int): Int = slot / BattlefieldElementWord.TYPES_PER_WORD

    fun toLayout(): Pair<List<Int>, List<Int>> = elements.toList() to List(BattlefieldLayout.TYPE_WORDS, ::typeWord)

    fun rect(slot: Int): BattlefieldRect? {
        val element = tables.element(types[slot]).takeIf { types[slot] != BattlefieldRules.EMPTY } ?: return null
        return BattlefieldElementWord.rect(element, elements[slot])
    }

    fun load(layoutElements: List<Int>, layoutTypes: List<Int>): Set<Int> {
        val changed = HashSet<Int>()
        for (slot in elements.indices) {
            val type = BattlefieldElementWord.type(layoutTypes, slot)
            val element = tables.element(type)
            val keep = type != BattlefieldRules.EMPTY && element != null && BattlefieldElementWord.valid(element, layoutElements[slot])
            val word = if (keep) layoutElements[slot] else 0
            val kept = if (keep) type else BattlefieldRules.EMPTY
            if (elements[slot] == word && types[slot] == kept) continue
            elements[slot] = word
            types[slot] = kept
            changed += slot
        }
        return changed
    }

    fun place(key: Int, x: Int, z: Int, width: Int, height: Int, options: List<Int>): BattlefieldEdit {
        val element = tables.element(key) ?: return BattlefieldEdit.Refused(BattlefieldRules.INVALID)
        if (x !in 0 until BattlefieldElementWord.GRID || z !in 0 until BattlefieldElementWord.GRID) return BattlefieldEdit.Refused(BattlefieldRules.INVALID)
        val area = element.category == BattlefieldCategory.AREA
        val rect = BattlefieldRect(
            x, z,
            if (area) width.coerceIn(1, BattlefieldElementWord.GRID - x) else 1,
            if (area) height.coerceIn(1, BattlefieldElementWord.GRID - z) else 1,
        )
        if (element.wipes) return BattlefieldEdit.Changed(wipe(rect))
        val props = BattlefieldElementWord.props(element, rect.width, rect.height, options) ?: return BattlefieldEdit.Refused(BattlefieldRules.INVALID_OPTION)
        val overlapped = elements.indices.filter { slot -> rect(slot)?.intersects(rect) == true }
        val slot = elements.indices.firstOrNull { types[it] == BattlefieldRules.EMPTY || it in overlapped } ?: return BattlefieldEdit.Refused(BattlefieldRules.FULL)
        for (removed in overlapped) clear(removed)
        elements[slot] = BattlefieldElementWord.word(rect.x, rect.z, props)
        types[slot] = key
        return BattlefieldEdit.Changed(overlapped.toSet() + slot)
    }

    fun delete(slot: Int): Set<Int> {
        if (slot !in elements.indices || types[slot] == BattlefieldRules.EMPTY) return emptySet()
        clear(slot)
        return setOf(slot)
    }

    fun wipe(rect: BattlefieldRect): Set<Int> {
        val hit = elements.indices.filter { rect(it)?.intersects(rect) == true }
        for (slot in hit) clear(slot)
        return hit.toSet()
    }

    private fun clear(slot: Int) {
        elements[slot] = 0
        types[slot] = BattlefieldRules.EMPTY
    }
}
