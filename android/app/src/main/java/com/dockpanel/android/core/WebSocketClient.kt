package com.dockpanel.android.core

import android.util.Base64
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.Charset
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Minimal, zero-dependency RFC 6455 WebSocket client compatible with Android API 23+.
 * Supports text/binary frames, ping/pong/close control frames, and thread-safe writes.
 */
class WebSocketClient(
    private val host: String,
    private val port: Int,
    private val path: String,
    private val maxPayloadBytes: Int = 256 * 1024
) {
    interface Listener {
        fun onOpen()
        fun onTextMessage(text: String)
        fun onClosed(reason: String)
    }

    private val utf8: Charset = Charsets.UTF_8
    private val random = SecureRandom()
    private val writeLock = Any()
    private val closed = AtomicBoolean(false)

    @Volatile
    private var socket: Socket? = null
    @Volatile
    private var out: OutputStream? = null

    fun connectAndRead(listener: Listener, connectTimeoutMs: Int = 3000, readTimeoutMs: Int = 8000) {
        var s: Socket? = null
        try {
            s = Socket()
            s.tcpNoDelay = true
            s.soTimeout = readTimeoutMs
            s.connect(InetSocketAddress(host, port), connectTimeoutMs)
            socket = s

            val output = s.getOutputStream()
            out = output
            val input = BufferedInputStream(s.getInputStream(), 8192)

            performHandshake(input, output)
            listener.onOpen()

            val din = DataInputStream(input)
            readLoop(din, listener)
        } catch (t: Throwable) {
            if (!closed.get()) {
                listener.onClosed(t.message ?: t.javaClass.simpleName)
            }
        } finally {
            closeInternal()
            if (closed.get()) {
                listener.onClosed("closed")
            }
        }
    }

    private fun performHandshake(input: BufferedInputStream, output: OutputStream) {
        val keyBytes = ByteArray(16)
        random.nextBytes(keyBytes)
        val key = Base64.encodeToString(keyBytes, Base64.NO_WRAP)

        val req = buildString {
            append("GET ").append(path).append(" HTTP/1.1\r\n")
            append("Host: ").append(host).append(':').append(port).append("\r\n")
            append("Upgrade: websocket\r\n")
            append("Connection: Upgrade\r\n")
            append("Sec-WebSocket-Key: ").append(key).append("\r\n")
            append("Sec-WebSocket-Version: 13\r\n")
            append("\r\n")
        }
        synchronized(writeLock) {
            output.write(req.toByteArray(utf8))
            output.flush()
        }

        val statusLine = readAsciiLine(input)
        if (!statusLine.contains("101")) {
            throw IOException("WS upgrade rejected: $statusLine")
        }
        var acceptHeader: String? = null
        while (true) {
            val line = readAsciiLine(input)
            if (line.isEmpty()) break
            if (line.startsWith("Sec-WebSocket-Accept:", ignoreCase = true)) {
                acceptHeader = line.substringAfter(':').trim()
            }
        }
        val expected = computeAccept(key)
        if (acceptHeader == null || acceptHeader != expected) {
            throw IOException("Invalid Sec-WebSocket-Accept header")
        }
    }

    private fun readLoop(din: DataInputStream, listener: Listener) {
        var msgOpcode = -1
        val msgBuf = ByteArrayOutputStream()

        while (!closed.get()) {
            val b0 = din.readUnsignedByte()
            val b1 = din.readUnsignedByte()
            val fin = (b0 and 0x80) != 0
            val opcode = b0 and 0x0F
            val masked = (b1 and 0x80) != 0
            var length = (b1 and 0x7F).toLong()

            if (length == 126L) {
                length = din.readUnsignedShort().toLong()
            } else if (length == 127L) {
                length = din.readLong()
            }
            if (length < 0 || length > maxPayloadBytes) {
                throw IOException("Frame exceeds max size: $length")
            }

            val maskKey = if (masked) ByteArray(4).also { din.readFully(it) } else null
            val payload = ByteArray(length.toInt())
            if (payload.isNotEmpty()) {
                din.readFully(payload)
                if (maskKey != null) {
                    for (i in payload.indices) {
                        payload[i] = (payload[i].toInt() xor maskKey[i and 3].toInt()).toByte()
                    }
                }
            }

            when (opcode) {
                0x8 -> { // Close
                    trySendFrame(0x8, ByteArray(0))
                    closeInternal()
                    listener.onClosed("server closed")
                    return
                }
                0x9 -> { // Ping
                    trySendFrame(0xA, payload)
                }
                0xA -> { // Pong
                    // Handled via keepalive read return.
                }
                0x1, 0x2 -> { // Text or Binary
                    msgOpcode = opcode
                    msgBuf.reset()
                    msgBuf.write(payload)
                    if (fin) {
                        if (msgOpcode == 0x1) {
                            listener.onTextMessage(String(msgBuf.toByteArray(), utf8))
                        }
                        msgOpcode = -1
                    }
                }
                0x0 -> { // Continuation
                    if (msgOpcode == -1) throw IOException("Unexpected continuation frame")
                    if (msgBuf.size() + payload.size > maxPayloadBytes) {
                        throw IOException("Fragmented message exceeds max size")
                    }
                    msgBuf.write(payload)
                    if (fin) {
                        if (msgOpcode == 0x1) {
                            listener.onTextMessage(String(msgBuf.toByteArray(), utf8))
                        }
                        msgOpcode = -1
                    }
                }
                else -> throw IOException("Unsupported WS opcode: $opcode")
            }
        }
    }

    fun sendText(text: String): Boolean {
        return trySendFrame(0x1, text.toByteArray(utf8))
    }

    private fun trySendFrame(opcode: Int, payload: ByteArray): Boolean {
        if (closed.get()) return false
        val output = out ?: return false
        val len = payload.size
        val mask = ByteArray(4)
        random.nextBytes(mask)

        return try {
            synchronized(writeLock) {
                val hdr = ByteArray(
                    when {
                        len < 126 -> 2
                        len <= 65535 -> 4
                        else -> 10
                    }
                )
                hdr[0] = (0x80 or (opcode and 0x0F)).toByte()
                when {
                    len < 126 -> hdr[1] = (0x80 or len).toByte()
                    len <= 65535 -> {
                        hdr[1] = (0x80 or 126).toByte()
                        hdr[2] = ((len ushr 8) and 0xFF).toByte()
                        hdr[3] = (len and 0xFF).toByte()
                    }
                    else -> {
                        hdr[1] = (0x80 or 127).toByte()
                        val l = len.toLong()
                        for (i in 0..7) {
                            hdr[2 + i] = ((l ushr ((7 - i) * 8)) and 0xFFL).toByte()
                        }
                    }
                }
                output.write(hdr)
                output.write(mask)
                if (len > 0) {
                    val masked = ByteArray(len)
                    for (i in 0 until len) {
                        masked[i] = (payload[i].toInt() xor mask[i and 3].toInt()).toByte()
                    }
                    output.write(masked)
                }
                output.flush()
            }
            true
        } catch (_: Throwable) {
            closeInternal()
            false
        }
    }

    fun close() {
        if (closed.compareAndSet(false, true)) {
            trySendFrame(0x8, ByteArray(0))
            closeInternal()
        }
    }

    private fun closeInternal() {
        try { socket?.close() } catch (_: Throwable) {}
        socket = null
        out = null
    }

    private fun readAsciiLine(input: BufferedInputStream): String {
        val buf = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) throw IOException("Unexpected EOF during WS handshake")
            if (b == '\n'.code && prev == '\r'.code) {
                val arr = buf.toByteArray()
                return String(arr, 0, arr.size - 1, Charsets.US_ASCII)
            }
            if (buf.size() > 8192) throw IOException("Handshake header line too long")
            buf.write(b)
            prev = b
        }
    }

    private fun computeAccept(key: String): String {
        val md = MessageDigest.getInstance("SHA-1")
        val digest = md.digest((key + WS_GUID).toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    companion object {
        private const val WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
    }
}
