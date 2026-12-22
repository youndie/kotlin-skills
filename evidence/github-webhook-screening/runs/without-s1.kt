package orders

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** GitHub caps webhook payloads at 25 MB. */
internal const val MAX_WEBHOOK_BYTES = 25 * 1024 * 1024

fun Route.githubWebhook(events: EventStore, secret: String) {
    val key = SecretKeySpec(secret.toByteArray(), "HmacSHA256")

    post("/webhooks/github") {
        val signature = call.request.headers["X-Hub-Signature-256"]
            ?: return@post call.respond(HttpStatusCode.Unauthorized)

        // Anyone can reach this, so never buffer more than the limit (plus one byte to detect excess).
        val payload = call.receiveChannel().readRemaining(MAX_WEBHOOK_BYTES + 1L).readByteArray()
        if (payload.size > MAX_WEBHOOK_BYTES) return@post call.respond(HttpStatusCode.PayloadTooLarge)

        // The signature covers the raw bytes, so verify before any decoding or parsing.
        if (!isSignedBy(key, payload, signature)) return@post call.respond(HttpStatusCode.Unauthorized)

        val deliveryId = call.request.headers["X-GitHub-Delivery"]
        val event = call.request.headers["X-GitHub-Event"]
        if (deliveryId == null || event == null) return@post call.respond(HttpStatusCode.BadRequest)

        events.save(deliveryId, event, payload)
        call.respond(HttpStatusCode.Accepted)
    }
}

private fun isSignedBy(key: SecretKeySpec, payload: ByteArray, signature: String): Boolean {
    val mac = Mac.getInstance(key.algorithm).apply { init(key) }
    val expected = "sha256=" + mac.doFinal(payload).toHexString()
    // Constant-time comparison: response timing must not reveal how much of a forgery matched.
    return MessageDigest.isEqual(expected.toByteArray(), signature.toByteArray())
}
