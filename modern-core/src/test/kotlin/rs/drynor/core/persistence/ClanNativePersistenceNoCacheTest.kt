package rs.drynor.core.persistence

import org.drynor.core.model.ClanSetting
import kotlin.test.Test
import kotlin.test.assertEquals

class ClanNativePersistenceNoCacheTest {
    @Test fun `native settings decode without loading client cache definitions`() {
        val codec = ClanJson(definition = { error("Native persistence must not consult the cache") })
        val clan = codec.native("""{"name":"Offline","settings":{"NATIONAL_FLAG":31,"EVENT2_FORUM_QFC":9007199254740993},"vars":{},"events":[]}""")
        assertEquals(31, clan.getSetting(ClanSetting.NATIONAL_FLAG))
        assertEquals(9007199254740993L, clan.getSetting(ClanSetting.EVENT2_FORUM_QFC))
    }
}
