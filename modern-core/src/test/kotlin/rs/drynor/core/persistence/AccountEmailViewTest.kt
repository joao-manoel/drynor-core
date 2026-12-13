package rs.drynor.core.persistence

import com.google.gson.GsonBuilder
import kotlinx.serialization.json.Json
import org.drynor.core.model.Account
import org.drynor.core.model.AccountView
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccountEmailViewTest {
    @Test fun `verification survives account projection and both world JSON transports`() {
        val account = Account("fixture", "fixture@example.test", "not transmitted")
        assertFalse(account.view().emailVerified)
        account.emailVerified = true
        val view = account.view()
        val gson = GsonBuilder().registerTypeAdapter(AccountView::class.java, AccountViewJson()).create()
        val wire = gson.toJson(view)
        assertFalse(wire.contains("fixture@example.test"))
        assertFalse(wire.contains("not transmitted"))
        assertTrue(gson.fromJson(wire, AccountView::class.java).emailVerified)
        assertTrue(Json.decodeFromString<AccountView>(Json.encodeToString(view)).emailVerified)
        assertFalse(gson.fromJson("""{"username":"legacy","displayName":"Legacy"}""", AccountView::class.java).emailVerified)
        assertFalse(Json.decodeFromString<AccountView>("""{"username":"legacy","displayName":"Legacy"}""").emailVerified)
    }
}
