package orders

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.utils.io.readBuffer
import kotlinx.io.readByteArray
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** GitHub does not deliver payloads larger than 25 MB. */
internal const val MAX_WEBHOOK_BYTES = 25 * 1024 * 1024

fun Route.githubWebhook(events: EventStore, secret: String) {
    val key = SecretKeySpec(secret.toByteArray(), "HmacSHA256")

    post("/webhooks/github") {
        val signature = call.request.headers["X-Hub-Signature-256"]
            ?: return@post call.respond(HttpStatusCode.Unauthorized)

        // Anyone can send a request here, so never buffer more than one byte past the limit.
        val payload = call.receiveChannel().readBuffer(MAX_WEBHOOK_BYTES + 1L).readByteArray()
        if (payload.size > MAX_WEBHOOK_BYTES) return@post call.respond(HttpStatusCode.PayloadTooLarge)

        // The signature covers the raw bytes, so check it before any decoding or parsing.
        val mac = Mac.getInstance("HmacSHA256").apply { init(key) }
        val expected = "sha256=" + mac.doFinal(payload).toHexString()
        // MessageDigest.isEqual does not leak how much of the signature matched through timing.
        if (!MessageDigest.isEqual(expected.toByteArray(), signature.toByteArray())) {
            return@post call.respond(HttpStatusCode.Unauthorized)
        }

        val deliveryId = call.request.headers["X-GitHub-Delivery"]
        val event = call.request.headers["X-GitHub-Event"]
        if (deliveryId == null || event == null) return@post call.respond(HttpStatusCode.BadRequest)

        events.save(deliveryId, event, payload)
        call.respond(HttpStatusCode.Accepted)
    }
}
