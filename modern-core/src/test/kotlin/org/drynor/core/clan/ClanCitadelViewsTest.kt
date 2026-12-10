package org.drynor.core.clan

import org.drynor.core.model.Clan
import org.drynor.core.model.ClanSetting
import org.drynor.core.model.CitadelPermission
import org.drynor.core.model.ClanRank
import rs.drynor.core.persistence.ClanJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ClanCitadelViewsTest {
    @Test fun `legacy settings control typed motif and permissions after reload`() {
        val clan = ClanJson().native("""{"name":"Existing","leaderUsername":"owner","settings":{"MOTTO":"Our motto","MOTIF_TOP_ICON":7,"MOTIF_PRIMARY_COLOR":8108,"RECRUIT_PERMISSION_ENTER_CITADEL":0}}""")
        assertEquals("Our motto", clan.motto)
        assertEquals(7, clan.motif.topSymbol)
        assertEquals(8108, clan.motif.primaryColour)
        assertFalse(CitadelPermission.ENTER_CITADEL.granted(clan, ClanRank.RECRUIT))
        clan.setSetting(ClanSetting.MOTIF_TOP_ICON, 43)
        assertEquals(43, clan.motif.topSymbol)
    }
}
