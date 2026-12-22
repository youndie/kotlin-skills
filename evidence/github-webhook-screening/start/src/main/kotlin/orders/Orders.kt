package orders

import kotlinx.serialization.Serializable

@Serializable
data class NewOrder(val sku: String, val quantity: Int)

@Serializable
data class Order(val id: Long, val sku: String, val quantity: Int)

@Serializable
data class ApiError(val error: String)

interface OrderRepository {
    suspend fun create(order: NewOrder): Order
    suspend fun find(id: Long): Order?
}

class InMemoryOrderRepository : OrderRepository {
    private val orders = mutableMapOf<Long, Order>()

    override suspend fun create(order: NewOrder): Order {
        val created = Order(orders.size + 1L, order.sku, order.quantity)
        orders[created.id] = created
        return created
    }

    override suspend fun find(id: Long): Order? = orders[id]
}
