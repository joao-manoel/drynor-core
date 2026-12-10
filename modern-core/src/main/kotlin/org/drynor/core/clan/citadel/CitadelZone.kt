package org.drynor.core.clan.citadel

enum class CitadelZone {
    ISLAND,
    CITADEL,
    KEEP,
    ;

    fun covers(zone: CitadelZone): Boolean = ordinal >= zone.ordinal

    companion object {
        private val GUEST_ACCESS = listOf(null, ISLAND, CITADEL, KEEP)

        fun forGuestAccess(access: Int): CitadelZone? = GUEST_ACCESS.getOrNull(access)

        fun narrowed(before: CitadelZone?, after: CitadelZone?): Boolean =
            before != null && (after == null || !after.covers(before))
    }
}
