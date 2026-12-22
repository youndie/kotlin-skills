import io.ktor.client.request.*
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.*
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.error.InstanceCreationException
import org.koin.dsl.koinApplication
import org.koin.test.verify.verify

@OptIn(KoinExperimentalAPI::class)
class InvitesTest {
    @Test fun `verify passes on the broken module`() { inviteModule.verify() }
    @Test fun `broken - health is 200 and the first invite is 500`() = testApplication {
        application { app(inviteModule) }
        assertEquals(HttpStatusCode.OK, client.get("/health").status)
        assertEquals(HttpStatusCode.InternalServerError, client.post("/invites").status)
    }
    @Test fun `fixed - the invite is created`() = testApplication {
        application { app(fixedInviteModule) }
        assertEquals(HttpStatusCode.Created, client.post("/invites").status)
    }
    @Test fun `resolving by type catches it`() {
        assertFailsWith<InstanceCreationException> { koinApplication { modules(inviteModule) }.koin.get<CreateInvite>() }
        assertNotNull(koinApplication { modules(fixedInviteModule) }.koin.get<CreateInvite>())
    }
}
