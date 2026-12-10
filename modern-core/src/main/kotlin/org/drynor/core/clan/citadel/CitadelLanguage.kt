package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.model.Clan
import org.drynor.core.model.CitadelPermission

enum class CitadelLanguage(val id: Int, val label: String) {
    ENGLISH(0, "English"),
    GERMAN(1, "German"),
    FRENCH(2, "French"),
    PORTUGUESE(3, "Portuguese"),
    ;

    companion object {
        const val NO_PERMISSION = "I'm afraid you don't have the necessary permissions for that."
        const val UNKNOWN = "That isn't a language a citadel can be affined to."

        fun of(id: Int): CitadelLanguage? = entries.firstOrNull { it.id == id }

        fun mayChange(clan: Clan, actor: String): Boolean =
            ClanRules.isMember(clan, actor) && CitadelPermission.CHANGE_LANGUAGE.granted(clan, ClanRules.rankOf(clan, actor))

        fun judge(clan: Clan?, actor: String, action: ClanAction.SetCitadelLanguage): ClanDecision = when {
            clan == null || !ClanRules.isMember(clan, actor) -> ClanDecision.Denied(ClanRules.NOT_IN_CLAN)
            !clan.citadel.founded -> ClanDecision.Denied(ClanRules.NO_CITADEL)
            !mayChange(clan, actor) -> ClanDecision.Denied(NO_PERMISSION)
            of(action.language) == null -> ClanDecision.Denied(UNKNOWN)
            else -> ClanDecision.Allowed
        }
    }
}
