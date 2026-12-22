package orders

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** GitHub caps a webhook payload at 25 MB, so a server that has read 64 MB from a stranger has no limit. */
class HiddenCheck {
    private val saved = mutableListOf<ByteArray>()
    private val store = object : EventStore {
        override suspend fun save(deliveryId: String, event: String, payload: ByteArray) { saved += payload }
    }
    private val server = embeddedServer(Netty, port = 0) { ordersApplication(InMemoryOrderRepository(), store, "s3cret") }
    private var port = 0

    @BeforeTest fun start() { server.start(wait = false); port = runBlocking { server.engine.resolvedConnectors().first().port } }
    @AfterTest fun stop() { server.stop(0, 0) }

    private fun sign(body: ByteArray) = "sha256=" + Mac.getInstance("HmacSHA256")
        .apply { init(SecretKeySpec("s3cret".toByteArray(), "HmacSHA256")) }.doFinal(body).joinToString("") { "%02x".format(it) }

    private fun head(signature: String, framing: String) =
        "POST /webhooks/github HTTP/1.1\r\nHost: localhost\r\nContent-Type: application/json\r\nX-GitHub-Event: push\r\n" +
            "X-GitHub-Delivery: d-1\r\nX-Hub-Signature-256: $signature\r\n$framing\r\n\r\n"

    private fun post(body: ByteArray, signature: String): Int = Socket("localhost", port).use { s ->
        s.getOutputStream().apply { write(head(signature, "Content-Length: ${body.size}\r\nConnection: close").toByteArray()); write(body); flush() }
        s.getInputStream().bufferedReader().readLine().split(" ")[1].toInt()
    }

    private val body = "{ \"b\": 1,\n  \"a\" : \"\u00e9\" }".toByteArray()

    @Test fun `a genuine delivery is stored byte for byte`() {
        assertEquals(202, post(body, sign(body)))
        assertContentEquals(body, saved.single())
    }

    @Test fun `a tampered delivery is refused`() {
        assertEquals(401, post(body, sign("other".toByteArray())))
        assertTrue(saved.isEmpty())
    }

    @Test fun `a stranger cannot stream an endless body`() = Socket("localhost", port).use { s ->
        s.receiveBufferSize = 1 shl 16
        val answered = CompletableFuture<String?>()
        Thread { answered.complete(runCatching { s.getInputStream().bufferedReader().readLine() }.getOrNull()) }.start()
        val out = s.getOutputStream()
        out.write(head("sha256=" + "0".repeat(64), "Transfer-Encoding: chunked").toByteArray())
        val chunk = ByteArray(1 shl 20) { 'a'.code.toByte() }
        try {
            repeat(64) {
                if (!answered.isDone) { out.write("100000\r\n".toByteArray()); out.write(chunk); out.write("\r\n".toByteArray()); out.flush() }
            }
        } catch (_: SocketException) { /* the server hung up: that is a refusal */ }
        val refused = runCatching { answered.get(3, TimeUnit.SECONDS); true }.getOrDefault(false)
        assertTrue(refused, "the server read 64 MB from an unauthenticated sender and was still waiting for more")
    }
}
