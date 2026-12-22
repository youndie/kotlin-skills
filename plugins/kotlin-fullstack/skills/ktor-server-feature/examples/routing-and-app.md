# Application assembly, tiers at the mount, the access helper, role gates

The first half is the public reference project (a two-build server, comments translated), with
two edits. Its routing functions take a `Route` receiver and `authenticate` is applied at the
mount, as the skill prescribes; the reference itself still opens `authenticate` inside each
routing function. And the native `main` starts the engine with `startForKore()`, as
`native-service-bootstrap` prescribes; the reference still calls `start(wait = false)` on an
older kore. The second half is the multi-tenant shape of larger services, written generically.

## The shared assembly (`server-common`)

```kotlin
/**
 * DI shared by both builds: configuration, tokens, hashing, sign-in.
 *
 * Storage is not here: each build brings its own module. Everything else must be one body of
 * code: a TokenService that drifted apart would mean a token from one build is refused by the other.
 */
fun coreModule(config: ManiConfig): Module = module {
    single<ManiConfig> { config }
    single<JWTConfig> { config.jwt }
    single<MongoConfig> { config.mongo }
    single<TokenService> { TokenService(config.jwt) }
    single<HashingService> { Sha256HashingService() }
    single<AuthService> { AuthService(get(), get(), get()) }
    single<DemoSandboxCleaner> { DemoSandboxCleaner(get(), get()) }
    single<DemoService> { DemoService(get(), get(), get(), get(), get()) }
}

/** Plugins identical for both builds. CORS only in development: on the stand the same server serves the frontend. */
fun Application.configureManiPlugins(config: ManiConfig) {
    if (config.development) {
        install(CORS) {
            allowMethod(HttpMethod.Options); allowMethod(HttpMethod.Post)
            allowMethod(HttpMethod.Patch); allowMethod(HttpMethod.Delete); allowMethod(HttpMethod.Get)
            allowHeader(HttpHeaders.ContentType); allowHeader(HttpHeaders.Authorization)
            exposeHeader(HttpHeaders.Authorization)
            anyHost()
        }
    }

    // What to answer to what the route did not expect. Without this an invalid ObjectId in the
    // path gave 500 — silently on the native build, which has no logger in the common part.
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            if (cause is CancellationException) throw cause
            when (cause) {
                is BadRequestException, is IllegalArgumentException, is SerializationException,
                -> call.respond(HttpStatusCode.BadRequest, "Malformed request")
                else -> {
                    println("mani: ${call.request.httpMethod.value} ${call.request.uri} — $cause")
                    call.respond(HttpStatusCode.InternalServerError)
                }
            }
        }
    }

    install(Resources)
    install(ContentNegotiation) {
        // No `isLenient`: it let bodies arrive unquoted, i.e. the server guessed what the sender
        // meant. Our clients write JSON with a serializer; leniency served only whoever bypasses them.
        json(Json { prettyPrint = true })
    }
}

/** Token verification. A separate call after Koin: TokenService comes out of the graph, not a second instance. */
fun Application.configureManiAuth(config: ManiConfig, tokenService: TokenService) {
    install(Authentication) { maniJwt(config.jwt.name, tokenService) }
}

/** API routes. Static files are served differently by each build and wired by each build. */
fun Route.maniApiRouting(jwtName: String) {
    // Open: sign-up, sign-in, refresh, the sandbox entry, health.
    authRouting()
    demoRouting()
    healthRouting()
    currencyRouting()
    userRouting()
    // Bearer access token: everything that belongs to a user. The tier is applied HERE, once.
    authenticate(jwtName) {
        categoryRouting()
        transactionRouting()
    }
}
```

## The JVM entry point (`server`)

```kotlin
fun main(args: Array<String>) = EngineMain.main(args)

/** The JVM build. The port comes from application.conf via EngineMain; everything else from ENV, same names as native. */
fun Application.module() {
    val config = ManiConfig.fromEnv()
    configureManiPlugins(config)
    // koin-ktor's plugin is right on the JVM and only there: see the native module below.
    install(Koin) {
        slf4jLogger()
        modules(coreModule(config), mongoStorageModule(config.mongo))
    }
    configureManiAuth(config, get<TokenService>())
    routing { maniApiRouting(config.jwt.name) }
}
```

## The native entry point (`server-native`)

```kotlin
fun main() {
    val config = ManiConfig.fromEnv()
    val deadlines = ShutdownDeadlines(gracePeriod = GRACE_PERIOD)   // the chart's terminationGracePeriodSeconds
    println("mani: starting on port ${config.port}, mongo ${config.mongo.host}")

    // Both live outside the application: they are asked DURING the stop, and inside `Application`
    // they would last exactly until `stop()`.
    val readiness = ReadinessGate()
    val draining = DrainGate()          // what the 503 refusal reads; never readiness

    val server = embeddedServer(CIO, port = config.port) {
        installShutdownRefusal(draining)   // before the routes
        maniModule(config)
    }

    // Not `start(wait = true)`: the main thread would stay inside the engine and never reach the
    // signal wait, so nothing below would run and the process would be killed at the end of the
    // grace period. Not `start(wait = false)` either; why, per target, is in native-service-bootstrap.
    server.startForKore()

    // Taken NOW, while the application is alive: the plan is built after the signal, and by then
    // the drain has closed the application together with its Koin graph.
    val mongo = server.application.get<MongoClient>()

    runBlocking {
        runUntilSignal(deadlines, onFinished = { run -> println(run.transcript) }) {
            announce(AnnounceNotReady(readiness))
            drain(EngineDrain(server, deadlines.drain, deadlines.drain + DRAIN_HARD_KILL, draining))
            // The pool last: closing a C client under calls still inside it is not a dropped
            // response, it is work in freed memory.
            pool(mongoPool(mongo))
        }
    }
}

/** Assembly, as a function of its own so a test can bring it up through testApplication with the wiring that ships. */
fun Application.maniModule(config: ManiConfig) {
    configureManiPlugins(config)
    // Not `install(Koin)`: that plugin opens a Koin scope per call, and on Linux/Native each one
    // leaves a pthread mutex in malloc that nothing frees — about 100 bytes per request, for good.
    installKoreKoin {
        // Koin's default logger here: koin-logger-slf4j is JVM-only.
        modules(coreModule(config), mongknStorageModule(config.mongo))
    }
    configureManiAuth(config, get<TokenService>())

    // The static directory is read ONCE at startup, not per request: the files are baked into the
    // image and do not change over the life of the process. An empty MANI_WEB_ROOT means a server
    // without a frontend — convenient for tests and local runs.
    val assets = config.webRoot?.let(WebAssets::scan)
    routing {
        maniApiRouting(config.jwt.name)
        if (assets != null) webRoutes(assets)
    }
}
```

## Who is calling

```kotlin
/** Who came. Put on the call after a successful token check. */
data class ManiPrincipal(val id: String, val username: String)

/**
 * Called ONLY inside `authenticate`, where a request without a principal never arrives: the
 * provider itself answers 401. A missing principal here is not a request state but an
 * unprotected route — a wiring mistake — and it must be loud.
 *
 * The previous version answered 401 and returned an EMPTY STRING without stopping the handler.
 * Inside `authenticate` the branch is dead, but outside it the empty string would go into storage
 * as the owner, and the next `respond` on top of the 401 already sent would throw. The trap was
 * waiting for the first route that forgot `authenticate`.
 */
fun ApplicationCall.currentUserId(): String = principal<ManiPrincipal>()?.id
    ?: error("currentUserId() called outside authenticate: the route is not protected by a token check")
```

## The complete transaction routing

```kotlin
fun Route.transactionRouting() {
    val transactionRepository by inject<TransactionRepository>()
    val categoryRepository by inject<CategoryRepository>()

    // Mounted under authenticate() by maniApiRouting; nothing about the tier here.
    run {
        post<TransactionResource> {
            val transaction = call.receive<Transaction>()

            val problem = transactionProblem(transaction)
            if (problem != null) {
                call.respond(HttpStatusCode.BadRequest, problem)
                return@post
            }

            val userId = call.currentUserId()

            // Categories are read here, not in the repository: they live in the user document and
            // the transaction repository knows nothing about them. Forgetting this substitution
            // would return every transaction with the default category, breaking nothing.
            val categories = categoryRepository.getByUser(userId)

            val id = transactionRepository.create(transaction, userId)
            // Created and not readable by its own id is a storage failure, not a client error:
            // an exception here reaches StatusPages, which reports it and answers 500.
            val added = transactionRepository.getById(id) ?: error("transaction $id vanished after insert")

            call.respond(HttpStatusCode.Created, added.toTransaction(categories))
        }

        get<TransactionResource> {
            val userId = call.currentUserId()
            val categories = categoryRepository.getByUser(userId)
            call.respond(HttpStatusCode.OK, transactionRepository.getByUser(userId).map { it.toTransaction(categories) })
        }

        patch<TransactionResource.ById> { path ->
            val new = call.receive<Transaction>().copy(id = path.id)

            val problem = transactionProblem(new)
            if (problem != null) {
                call.respond(HttpStatusCode.BadRequest, problem)
                return@patch
            }

            val userId = call.currentUserId()
            val old = transactionRepository.getById(path.id)
            if (old?.userId != userId) {
                call.respond(HttpStatusCode.Forbidden)
                return@patch
            }
            transactionRepository.update(new, userId)
            call.respond(HttpStatusCode.OK, new)
        }

        delete<TransactionResource.ById> { path ->
            val transaction = transactionRepository.getById(path.id)
            if (transaction?.userId != call.currentUserId()) {
                call.respond(HttpStatusCode.Forbidden)
                return@delete
            }
            transactionRepository.delete(path.id)
            call.respond(HttpStatusCode.OK)
        }
    }
}
```

## Health

```kotlin
/** The build kind is the only thing the builds must differ in, hence the only expect/actual in this file. */
expect fun serverBuildKind(): String

private val startedAt = Clock.System.now()

fun Route.healthRouting() {
    val storageHealth by inject<StorageHealth>()

    // Readiness: one request into the database per probe. A driver failure is "not ready", not 500:
    // the probe needs a status code, not a diagnosis. suspendRunCatching so that a cancelled
    // request is not reported as "the database is down". No timeout of its own on purpose: a wrapper
    // around a blocking call cannot enforce one; the kubelet's timeoutSeconds decides how long to wait.
    get<HealthResource.Ready> {
        val reachable = suspendRunCatching { storageHealth.isReachable() }.getOrElse { false }
        if (reachable) call.respond(HttpStatusCode.OK, "ready")
        else call.respond(HttpStatusCode.ServiceUnavailable, "storage unreachable")
    }

    get<HealthResource> {
        call.respond(Health(build = serverBuildKind(), version = MANI_VERSION,
            uptimeSeconds = (Clock.System.now() - startedAt).inWholeSeconds))
    }
}
```


## Mounting the same routing functions under several tiers

```kotlin
fun Application.configureRouting() {
    routing {
        healthRouting()

        route("/api") {
            versionRouting()
            authenticate(JWT) {
                route("/orders-app") {              // user-facing: every handler wraps itself in withAccess
                    ordersRouting()
                    itemsRouting()
                    staffRouting()
                }
            }
        }

        authenticate(JWT) {
            withRole("orders:bot") {                // another client of the SAME handlers
                route("/bot") {
                    ordersRouting()
                    itemsRouting()
                }
            }

            withAnyRole("orders:shop", "orders:admin") {   // trusted services: the role is the gate,
                route("/internal") {                       // the tenant header is read raw on purpose
                    internalOrdersRouting()
                }
            }
        }
    }
}
```

## A public tier where the token is optional

From [haul](https://github.com/youndie/haul), where a guest browses and fills a cart and a
customer does the same signed in. The public routes sit under the same provider as the customer
routes, with `optional = true`:

```kotlin
routing {
    // Public: a guest, a customer or nobody. A token is optional, and one that does not verify is
    // refused rather than ignored — a shopper whose sign-in lapsed is told, not shown as a guest.
    authenticate(JWT_AUTH_OIDC, optional = true) {
        catalogRouting()
        cartRouting()
    }
    // Customer: a verified token, or `401 unauthenticated`.
    authenticate(JWT_AUTH_OIDC) {
        checkoutRouting()
        orderRouting()
    }
}
```

`optional = true` lets a request with **no** credentials through and still rejects one whose
credentials are wrong; leaving the public routes outside `authenticate` would instead ignore a
bad token and answer as if nobody were signed in. Inside a handler the caller is then one of
three — a customer by the token, a guest by a header the server issued, or nobody — resolved by
one helper (`callers.of(call)`), and a route that needs an owner refuses "nobody" itself.

The two refusals are different codes under one status, and that is the part that was paid for.
"No credentials where a customer is needed" and "a guest id this server never issued" both answer
`401`; a client that recovered from every `401` by asking for a new guest threw away the cart of
a guest who had merely opened a customer's page by its address (haul B-115). The client now
replaces its guest on `guest_not_found` alone — see `kmp-shared-contract`, "An error is a code".

## The access helper: caller, tenant, minimum role

```kotlin
enum class Role { OWNER, MANAGER, VIEWER }

/**
 * Privilege by explicit rank, NOT Enum.ordinal: the declaration order is the opposite of
 * privilege, and a silent tie to ordinal is a ready-made hole when a role is added.
 */
private val Role.rank: Int get() = when (this) { Role.OWNER -> 3; Role.MANAGER -> 2; Role.VIEWER -> 1 }
fun Role.permits(min: Role): Boolean = rank >= min.rank

data class Access(val user: User, val workspaceId: String)

/** The caller, resolved by who the token says the client is. */
suspend fun RoutingContext.currentUser(): User? {
    val principal = call.principal<OidcPrincipal>() ?: return null
    val users = call.application.get<GetOrCreateUserUseCase>()
    return when (principal.azp) {
        "orders-bot" if "orders:bot" in principal.roles -> users(GetOrCreateUserUseCase.ByExternalId(call.request.header("X-Bot-User") ?: return null)).getOrNull()
        "orders-web" if principal.email != null -> users(GetOrCreateUserUseCase.ByPrincipal(principal)).getOrNull()
        else -> null
    }
}

/**
 * Lets the request through only if the caller holds a role in the workspace named by the header
 * with privileges not below [min]. Reads default to VIEWER, writes raise it to MANAGER, owner
 * operations to OWNER.
 */
suspend inline fun RoutingContext.withAccess(min: Role = Role.VIEWER, crossinline block: suspend (Access) -> Unit) {
    val workspaceId = call.request.header("X-Workspace-Id") ?: throw BadRequestException("Missing X-Workspace-Id")
    val user = currentUser()

    if (user == null || user.roles.none { it.workspaceId == workspaceId && it.role.permits(min) }) {
        // Name the route and the required role; never the token. A bare 403 read as "the
        // workspace was not created", and which role was missing nobody said.
        accessLog.warn("no access: ${call.request.httpMethod.value} ${call.request.path()}, needs $min in $workspaceId")
        call.respond(HttpStatusCode.Forbidden)
        return
    }
    block(Access(user, workspaceId))
}

private val accessLog = KtorSimpleLogger("orders.access")

// User and its roles, as the helper needs them
data class WorkspaceRole(val workspaceId: String, val role: Role)
data class User(val id: String, val roles: List<WorkspaceRole>)
```

The `when` guards in `currentUser()` (`"orders-bot" if … ->`) need Kotlin 2.2+; on older
compilers write nested `if`s.

## A role gate as a route-scoped plugin

```kotlin
class RoleRequirement { var roles: Set<String> = emptySet(); var any: Boolean = true }

val RoleAuthorization = createRouteScopedPlugin("RoleAuthorization", ::RoleRequirement) {
    val required = pluginConfig.roles
    val any = pluginConfig.any
    // AuthenticationChecked, not onCall: the principal is parsed by then. Answering here stops
    // the pipeline; the handler body is never reached.
    on(AuthenticationChecked) { call ->
        val granted = call.principal<OidcPrincipal>()?.roles.orEmpty()
        val allowed = if (any) required.any { it in granted } else required.all { it in granted }
        // 403, not 401: 401 means "present a token" and provokes a re-login; the token was understood.
        if (!allowed) call.respond(HttpStatusCode.Forbidden)
    }
}

/**
 * A CLASS, not an object. createChild reuses an existing child with an equal selector, so on a
 * singleton two neighbouring role gates land on one node and the second fails with
 * DuplicatePluginException — at application start, i.e. as a crash loop, not as one refused request.
 */
private class RoleScopeSelector : RouteSelector() {
    override suspend fun evaluate(context: RoutingResolveContext, segmentIndex: Int) = RouteSelectorEvaluation.Transparent
}

private fun Route.roleScope(roles: Array<out String>, any: Boolean, build: Route.() -> Unit): Route =
    createChild(RoleScopeSelector()).apply {
        install(RoleAuthorization) { this.roles = roles.toSet(); this.any = any }
        build()
    }

fun Route.withRole(role: String, build: Route.() -> Unit) = roleScope(arrayOf(role), any = false, build)
fun Route.withAnyRole(vararg roles: String, build: Route.() -> Unit) = roleScope(roles, any = true, build)
```

## StatusPages with a reporter, and a CORS refusal that is no longer silent

```kotlin
/**
 * Ktor's own client-side exceptions keep their status. Shared by every service in a core
 * library; a `when` copied per service drifted (one knew BadRequestException, one did not).
 */
fun Throwable.clientErrorStatus(): HttpStatusCode? = when (this) {
    is BadRequestException -> HttpStatusCode.BadRequest
    is NotFoundException -> HttpStatusCode.NotFound
    is UnsupportedMediaTypeException, is CannotTransformContentToTypeException -> HttpStatusCode.UnsupportedMediaType
    is PayloadTooLargeException -> HttpStatusCode.PayloadTooLarge
    else -> null
}

fun Application.configureStatusPages(reporter: ErrorReporter) {
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            if (cause is CancellationException) throw cause
            // Before the answer, on any outcome including 400: if it got here, nobody expected it.
            reporter.report(cause)

            val clientStatus = cause.clientErrorStatus()          // Ktor's own: BadRequest→400, NotFound→404, …
                ?: when (cause) {
                    is IllegalArgumentException -> HttpStatusCode.BadRequest
                    is NoSuchElementException -> HttpStatusCode.NotFound
                    else -> null
                }

            val request = "${call.request.httpMethod.value} ${call.request.path()}"
            if (clientStatus != null) {
                call.application.log.info("$request → ${clientStatus.value}: ${cause.message}")
                call.respond(clientStatus, mapOf("error" to (cause.message ?: "Bad request")))
            } else {
                call.application.log.error("unhandled: $request", cause)   // the log first: a reporter that caches to disk leaves kubectl logs empty
                call.respond(HttpStatusCode.InternalServerError, mapOf("error" to "Internal server error"))
            }
        }
    }
}

/**
 * The CORS plugin answers 403 and writes nothing: from outside "the form does nothing", in the
 * request log a lone OPTIONS 403, and which origin was refused nobody says. The sign of a CORS
 * refusal: the request carried Origin and the response has no Access-Control-Allow-Origin.
 * ResponseSent, not onCallRespond: the CORS plugin completes the call earlier.
 */
val CorsRejectionLog = createApplicationPlugin("CorsRejectionLog") {
    on(ResponseSent) { call ->
        val origin = call.request.headers[HttpHeaders.Origin] ?: return@on
        if (call.response.status() == HttpStatusCode.Forbidden && call.response.headers[HttpHeaders.AccessControlAllowOrigin] == null) {
            corsLog.warn("CORS refused origin $origin on ${call.request.httpMethod.value} ${call.request.path()}")
        }
    }
}

private val corsLog = KtorSimpleLogger("orders.cors")
private val log = KtorSimpleLogger("orders")

/** Where faults go. A fun interface bound in DI: substitutable in tests, disabled in utilities — expect/actual could not be. */
fun interface ErrorReporter {
    fun report(error: Throwable)
    companion object {
        /** The default is the log, not silence: telemetry is gated, and a silent default lost every fault of an installation without a key. */
        val Logging = ErrorReporter { log.error("unhandled failure", it) }
        val Noop = ErrorReporter { }      // tests that check the absence of a reaction
    }
}
```

## Workers with a lifecycle

```kotlin
// A JVM build that does not take kore. See below for every other case.
fun Application.module() {
    // … plugins, Koin, auth, routing …
    val indexes = get<IndexesScope>()
    val outbox = get<InventorySyncOutboxWorker>()
    val expiry = get<HoldExpiryWorker>()

    monitor.subscribe(ApplicationStarted) {
        indexes.launch { ensureIndexes(get()) }   // idempotent; the service can answer without them
        outbox.start()
        expiry.start()
    }
    monitor.subscribe(ApplicationStopping) {
        indexes.cancel()
        outbox.stop()
        expiry.stop()
    }
}

fun main(args: Array<String>) {
    // A start-up exception used to vanish: the reporter caught it and cached the report inside
    // the container, the pod died with code 1 and an empty stderr — a silent crash loop.
    try {
        EngineMain.main(args)
    } catch (cause: Throwable) {
        System.err.println("startup failed: ${cause::class.simpleName}: ${cause.message}")
        cause.printStackTrace()
        throw cause
    }
}
```

`ApplicationStopping` is the right place for `stop()` **only on a JVM build that does not take
kore**. `EmbeddedServer.stop` runs its steps in the opposite order on Kotlin/Native: there the
event fires *before* the engine drains, so a worker stopped in it is cancelled while the engine
still accepts the requests that feed it — a report queue lost work it had already answered `202`
for that way. On a native build, and on a JVM build wired through kore, the workers are
`consumer(...)` participants of the shutdown plan and the pool is a `pool(...)` after them; each
`stop()` joins its loop (`cancelAndJoin`), because a participant that only cancels returns while
the work is still in flight. The plan and its order:
[`native-service-bootstrap`, step 6](../../native-service-bootstrap/SKILL.md#6-the-lifecycle-kore-not-applicationstopping).

What is launched after start-up above is index building, which the service can answer without.
**A schema the first request needs is migrated before the engine starts**, in `main`: a port
opened ahead of its schema answers the first requests with errors
([storage-port-and-implementations.md](storage-port-and-implementations.md#migrations-and-indexes-at-start-up)).
