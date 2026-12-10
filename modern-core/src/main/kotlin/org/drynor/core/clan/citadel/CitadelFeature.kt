package org.drynor.core.clan.citadel

enum class CitadelFeature {
    UPKEEP,
    DILAPIDATION,
    SPOILAGE,
    ORTS,
    VISITORS;

    val key: String get() = name.lowercase()

    companion object {
        fun forKey(key: String): CitadelFeature? = entries.firstOrNull { it.key == key }
    }
}
