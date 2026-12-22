package orders

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class OrdersTest {
    @Test
    fun `an order is created`() = testApplication {
        application { ordersApplication(InMemoryOrderRepository(), NoEvents, "secret") }

        val response = client.post("/orders") {
            contentType(ContentType.Application.Json)
            setBody("""{"sku":"A-1","quantity":2}""")
        }

        assertEquals(HttpStatusCode.Created, response.status)
    }

    @Test
    fun `an unknown order is not found`() = testApplication {
        application { ordersApplication(InMemoryOrderRepository(), NoEvents, "secret") }

        assertEquals(HttpStatusCode.NotFound, client.get("/orders/42").status)
    }
}

private object NoEvents : EventStore {
    override suspend fun save(deliveryId: String, event: String, payload: ByteArray) = Unit
}
