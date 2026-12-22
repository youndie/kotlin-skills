import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import org.koin.ktor.ext.inject
import org.koin.ktor.plugin.Koin

interface InviteRepository { fun save(expiresAt: Long) }
class InMemoryInvites : InviteRepository { override fun save(expiresAt: Long) = Unit }

class CreateInvite(
    private val invites: InviteRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    operator fun invoke() = invites.save(now() + 86_400_000)
}

/** Compiles, starts, passes verify(), and fails on the first POST. */
val inviteModule = module {
    single<InviteRepository> { InMemoryInvites() }
    singleOf(::CreateInvite)
}
val fixedInviteModule = module {
    single<InviteRepository> { InMemoryInvites() }
    single { CreateInvite(get()) }
}

fun Application.app(invites: Module) {
    install(Koin) { modules(invites) }
    routing {
        val createInvite by inject<CreateInvite>()
        get("/health") { call.respond(HttpStatusCode.OK) }
        post("/invites") { createInvite(); call.respond(HttpStatusCode.Created) }
    }
}
