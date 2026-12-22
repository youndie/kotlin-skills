package orders

/** Keeps a webhook delivery exactly as it arrived. */
interface EventStore {
    suspend fun save(deliveryId: String, event: String, payload: ByteArray)
}
