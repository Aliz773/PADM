package com.download.manager.padm

import com.download.manager.padm.download.engine.RemoteFileProbe
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.Executors

class RemoteFileProbeTest {

    private fun startServer(handler: (HttpExchange) -> Unit): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            try {
                handler(exchange)
            } finally {
                exchange.close()
            }
        }
        server.executor = Executors.newSingleThreadExecutor()
        server.start()
        return server
    }

    private fun url(server: HttpServer) = "http://127.0.0.1:${server.address.port}/file.bin"

    @Test
    fun headRejected_usesRangeContentRange() {
        val server = startServer { exchange ->
            if (exchange.requestMethod == "HEAD") {
                exchange.sendResponseHeaders(405, -1)
            } else {
                exchange.responseHeaders.add("Content-Type", "video/mp4")
                exchange.responseHeaders.add("Accept-Ranges", "bytes")
                exchange.responseHeaders.add("Content-Range", "bytes 0-0/12345")
                exchange.sendResponseHeaders(206, 1)
                exchange.responseBody.write(0)
            }
        }
        try {
            val result = runBlocking {
                RemoteFileProbe.probe(OkHttpClient(), url(server))
            }
            assertEquals(12345L, result.totalBytes)
            assertTrue(result.supportsRange)
            assertEquals("video/mp4", result.contentType)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun headProvidesLength_withoutExtraGet() {
        var getCount = 0
        val server = startServer { exchange ->
            if (exchange.requestMethod == "HEAD") {
                exchange.responseHeaders.add("Content-Type", "video/mp4")
                exchange.responseHeaders.add("Accept-Ranges", "bytes")
                exchange.responseHeaders.add("Content-Length", "54321")
                exchange.sendResponseHeaders(200, -1)
            } else {
                getCount++
                exchange.sendResponseHeaders(500, -1)
            }
        }
        try {
            val result = runBlocking {
                RemoteFileProbe.probe(OkHttpClient(), url(server))
            }
            assertEquals(54321L, result.totalBytes)
            assertTrue(result.supportsRange)
            assertEquals(0, getCount)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun unsatisfiableRange_uses416Total() {
        val server = startServer { exchange ->
            if (exchange.requestMethod == "HEAD") {
                exchange.sendResponseHeaders(200, 0)
            } else {
                exchange.responseHeaders.add("Content-Range", "bytes */98765")
                exchange.sendResponseHeaders(416, -1)
            }
        }
        try {
            val result = runBlocking {
                RemoteFileProbe.probe(OkHttpClient(), url(server))
            }
            assertEquals(98765L, result.totalBytes)
            assertTrue(result.supportsRange)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun serverIgnoresRange_uses200Length() {
        val server = startServer { exchange ->
            if (exchange.requestMethod == "HEAD") {
                exchange.sendResponseHeaders(405, -1)
            } else {
                exchange.responseHeaders.add("Content-Type", "application/octet-stream")
                exchange.sendResponseHeaders(200, 4)
                exchange.responseBody.write(byteArrayOf(1, 2, 3, 4))
            }
        }
        try {
            val result = runBlocking {
                RemoteFileProbe.probe(OkHttpClient(), url(server))
            }
            assertEquals(4L, result.totalBytes)
            assertFalse(result.supportsRange)
        } finally {
            server.stop(0)
        }
    }
}
