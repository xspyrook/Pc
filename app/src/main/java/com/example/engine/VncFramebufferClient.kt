package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket

data class VncConnectionState(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val serverName: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val errorMessage: String? = null,
    val frameCounter: Long = 0L
)

class VncFramebufferClient(private val scope: CoroutineScope) {

    private val _state = MutableStateFlow(VncConnectionState())
    val state: StateFlow<VncConnectionState> = _state.asStateFlow()

    private val _framebuffer = MutableStateFlow<Bitmap?>(null)
    val framebuffer: StateFlow<Bitmap?> = _framebuffer.asStateFlow()

    private var socket: Socket? = null
    private var output: DataOutputStream? = null
    private var readJob: Job? = null

    fun connect(host: String, port: Int) {
        disconnect()
        _state.value = VncConnectionState(isConnecting = true)

        readJob = scope.launch(Dispatchers.IO) {
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(host, port), 3000)
                sock.tcpNoDelay = true
                socket = sock

                val input = DataInputStream(sock.getInputStream())
                val out = DataOutputStream(sock.getOutputStream())
                output = out

                // 1. ProtocolVersion handshake (12 bytes: "RFB 003.008\n")
                val versionBytes = ByteArray(12)
                input.readFully(versionBytes)
                val serverVersion = String(versionBytes)
                if (!serverVersion.startsWith("RFB ")) {
                    error("Invalid RFB server banner: $serverVersion")
                }
                out.write("RFB 003.008\n".toByteArray(Charsets.US_ASCII))
                out.flush()

                // 2. Security negotiation (RFB 3.8)
                val numSecTypes = input.readUnsignedByte()
                if (numSecTypes == 0) {
                    val reasonLen = input.readInt()
                    val reasonBytes = ByteArray(reasonLen.coerceIn(0, 4096))
                    input.readFully(reasonBytes)
                    error("VNC security rejected: ${String(reasonBytes)}")
                }
                val secTypes = ByteArray(numSecTypes)
                input.readFully(secTypes)
                if (!secTypes.contains(1.toByte())) {
                    error("VNC server requires authentication (only RFB SecurityType=None supported directly)")
                }
                out.writeByte(1) // Select SecurityType 1 (None)
                out.flush()

                val secResult = input.readInt()
                if (secResult != 0) {
                    error("VNC security handshake failed: code=$secResult")
                }

                // 3. ClientInit (shared = 1)
                out.writeByte(1)
                out.flush()

                // 4. ServerInit
                val fbWidth = input.readUnsignedShort().coerceIn(64, 4096)
                val fbHeight = input.readUnsignedShort().coerceIn(64, 4096)
                val pixelFormat = ByteArray(16)
                input.readFully(pixelFormat)
                val nameLen = input.readInt().coerceIn(0, 1024)
                val nameBytes = ByteArray(nameLen)
                input.readFully(nameBytes)
                val serverName = String(nameBytes, Charsets.UTF_8)

                // 5. Request 32-bit BGRA/ARGB true-color pixel format
                sendSetPixelFormat(out)
                // 6. Request Raw encoding (0) and DesktopSize (-223)
                sendSetEncodings(out)

                var bitmap = Bitmap.createBitmap(fbWidth, fbHeight, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.BLACK)
                _framebuffer.value = bitmap
                _state.value = VncConnectionState(
                    isConnected = true,
                    isConnecting = false,
                    serverName = serverName,
                    width = fbWidth,
                    height = fbHeight
                )

                var incremental = false
                while (isActive && !sock.isClosed) {
                    sendFramebufferUpdateRequest(out, incremental, 0, 0, bitmap.width, bitmap.height)
                    incremental = true

                    val msgType = input.readUnsignedByte()
                    when (msgType) {
                        0 -> { // FramebufferUpdate
                            input.readUnsignedByte() // padding
                            val numRects = input.readUnsignedShort()
                            for (i in 0 until numRects) {
                                val x = input.readUnsignedShort()
                                val y = input.readUnsignedShort()
                                val w = input.readUnsignedShort()
                                val h = input.readUnsignedShort()
                                val encoding = input.readInt()

                                if (encoding == -223) { // DesktopSize pseudo-encoding
                                    val newW = w.coerceIn(64, 4096)
                                    val newH = h.coerceIn(64, 4096)
                                    bitmap = Bitmap.createBitmap(newW, newH, Bitmap.Config.ARGB_8888)
                                    _framebuffer.value = bitmap
                                    _state.value = _state.value.copy(width = newW, height = newH)
                                    incremental = false
                                } else if (encoding == 0) { // Raw
                                    val raw = ByteArray(w * h * 4)
                                    input.readFully(raw)
                                    val pixels = IntArray(w * h)
                                    var idx = 0
                                    for (p in pixels.indices) {
                                        val b = raw[idx].toInt() and 0xFF
                                        val g = raw[idx + 1].toInt() and 0xFF
                                        val r = raw[idx + 2].toInt() and 0xFF
                                        pixels[p] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                                        idx += 4
                                    }
                                    if (x + w <= bitmap.width && y + h <= bitmap.height) {
                                        bitmap.setPixels(pixels, 0, w, x, y, w, h)
                                    }
                                }
                            }
                            _state.value = _state.value.copy(frameCounter = _state.value.frameCounter + 1L)
                        }
                        2 -> Unit // Bell
                        3 -> { // ServerCutText
                            input.skipBytes(3)
                            val len = input.readInt().coerceIn(0, 1024 * 64)
                            input.skipBytes(len)
                        }
                    }
                    delay(16)
                }
            } catch (t: Throwable) {
                _state.value = VncConnectionState(
                    isConnected = false,
                    isConnecting = false,
                    errorMessage = t.message ?: "VNC connection closed"
                )
            }
        }
    }

    fun sendPointerEvent(x: Int, y: Int, buttonMask: Int) {
        val out = output ?: return
        scope.launch(Dispatchers.IO) {
            try {
                synchronized(out) {
                    out.writeByte(5) // PointerEvent
                    out.writeByte(buttonMask)
                    out.writeShort(x.coerceAtLeast(0))
                    out.writeShort(y.coerceAtLeast(0))
                    out.flush()
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun sendKeyEvent(keysym: Int, down: Boolean) {
        val out = output ?: return
        scope.launch(Dispatchers.IO) {
            try {
                synchronized(out) {
                    out.writeByte(4) // KeyEvent
                    out.writeByte(if (down) 1 else 0)
                    out.writeShort(0) // padding
                    out.writeInt(keysym)
                    out.flush()
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun disconnect() {
        readJob?.cancel()
        readJob = null
        try {
            socket?.close()
        } catch (_: Throwable) {
        }
        socket = null
        output = null
        _state.value = VncConnectionState()
    }

    private fun sendSetPixelFormat(out: DataOutputStream) {
        out.writeByte(0) // SetPixelFormat
        out.writeByte(0); out.writeByte(0); out.writeByte(0)
        out.writeByte(32) // bitsPerPixel
        out.writeByte(24) // depth
        out.writeByte(0) // bigEndianFlag (little endian)
        out.writeByte(1) // trueColourFlag
        out.writeShort(255) // redMax
        out.writeShort(255) // greenMax
        out.writeShort(255) // blueMax
        out.writeByte(16) // redShift
        out.writeByte(8) // greenShift
        out.writeByte(0) // blueShift
        out.writeByte(0); out.writeByte(0); out.writeByte(0)
        out.flush()
    }

    private fun sendSetEncodings(out: DataOutputStream) {
        out.writeByte(2) // SetEncodings
        out.writeByte(0)
        out.writeShort(2)
        out.writeInt(0) // Raw
        out.writeInt(-223) // DesktopSize
        out.flush()
    }

    private fun sendFramebufferUpdateRequest(
        out: DataOutputStream,
        incremental: Boolean,
        x: Int,
        y: Int,
        w: Int,
        h: Int
    ) {
        synchronized(out) {
            out.writeByte(3)
            out.writeByte(if (incremental) 1 else 0)
            out.writeShort(x)
            out.writeShort(y)
            out.writeShort(w)
            out.writeShort(h)
            out.flush()
        }
    }
}
