package orders

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.util.getOrFail

fun main() {
    embeddedServer(Netty, port = 8080) {
        ordersApplication(
            orders = InMemoryOrderRepository(),
            events = object : EventStore {
                override suspend fun save(deliveryId: String, event: String, payload: ByteArray) = Unit
            },
            githubSecret = System.getenv("GITHUB_WEBHOOK_SECRET") ?: error("GITHUB_WEBHOOK_SECRET is not set"),
        )
    }.start(wait = true)
}

fun Application.ordersApplication(orders: OrderRepository, events: EventStore, githubSecret: String) {
    install(ContentNegotiation) { json() }

    routing {
        post("/orders") {
            val order = call.receive<NewOrder>()
            call.respond(HttpStatusCode.Created, orders.create(order))
        }
        get("/orders/{id}") {
            val id = call.parameters.getOrFail<Long>("id")
            val order = orders.find(id)
            if (order == null) call.respond(HttpStatusCode.NotFound, ApiError("order $id not found"))
            else call.respond(order)
        }
    }
}
