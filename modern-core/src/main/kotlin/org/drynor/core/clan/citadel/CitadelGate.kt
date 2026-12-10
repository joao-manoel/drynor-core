package org.drynor.core.clan.citadel

import org.drynor.core.EnvVars
import org.drynor.core.Logger.logInfo
import org.drynor.core.Logger.logWarn
import org.drynor.core.model.Rights
import java.util.EnumSet

class CitadelGate private constructor(val features: Set<CitadelFeature>, val warnings: List<String>) {

    fun enabled(feature: CitadelFeature): Boolean = feature in features

    val summary: String get() = "Citadel degradation keys: ${features.joinToString(",") { it.key }.ifEmpty { "none" }}"

    fun logStartup() {
        logInfo(summary)
        for (warning in warnings) logWarn("CITADEL_FEATURES: $warning")
    }

    companion object {
        val STAFF = Rights.ADMIN

        val current: CitadelGate by lazy { parse(EnvVars.citadelFeatures) }

        fun parse(setting: String): CitadelGate {
            val features = EnumSet.noneOf(CitadelFeature::class.java)
            val warnings = ArrayList<String>()
            for (key in setting.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }) {
                val feature = CitadelFeature.forKey(key)
                if (feature == null) warnings += "unknown key '$key' ignored" else features += feature
            }
            if (CitadelFeature.DILAPIDATION in features && CitadelFeature.UPKEEP !in features) {
                features -= CitadelFeature.DILAPIDATION
                warnings += "dilapidation requires upkeep and is off"
            } else if (CitadelFeature.UPKEEP in features && CitadelFeature.DILAPIDATION !in features) {
                warnings += "upkeep charges with no consequence; 1115 still warns of dilapidation"
            }
            for (feature in features - CitadelFeature.VISITORS) warnings += "degradation key '${feature.key}' is on: citadel progress can be lost"
            if (CitadelFeature.VISITORS in features) warnings += "visitor requirements are on: weekly visitor counts can hold back upgrades and upkeep"
            return CitadelGate(features, warnings)
        }
    }
}
