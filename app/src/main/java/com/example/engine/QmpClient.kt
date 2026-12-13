package com.example.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket

class QmpClient {

    suspend fun sendCommand(
        host: String = "127.0.0.1",
        port: Int,
        executeCmd: String,
        arguments: JSONObject? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), 1500)
                socket.soTimeout = 2000
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))

                // 1. Read QMP greeting
                val greeting = reader.readLine() ?: ""
                if (!greeting.contains("QMP")) {
                    error("Unexpected QMP greeting: $greeting")
                }

                // 2. Negotiate capabilities
                writer.write("{\"execute\":\"qmp_capabilities\"}\n")
                writer.flush()
                val capResponse = reader.readLine() ?: ""

                // 3. Execute requested QMP command
                val payload = JSONObject().apply {
                    put("execute", executeCmd)
                    if (arguments != null) put("arguments", arguments)
                }
                writer.write(payload.toString() + "\n")
                writer.flush()
                val result = reader.readLine() ?: capResponse
                result
            }
        }
    }
}
