package com.example.engine

import android.app.ActivityManager
import android.content.Context
import com.example.model.ProcessEntry
import com.example.model.SystemMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

class SystemMonitorManager(private val context: Context) {

    private var prevIdleTime = 0L
    private var prevTotalTime = 0L
    private var prevRxBytes = 0L
    private var prevTxBytes = 0L
    private var prevSampleTime = 0L

    suspend fun sample(activeVmCount: Int): SystemMetrics = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cpuPercent = readCpuUsagePercent()
        val (usedRamMb, totalRamMb) = readRamStats()
        val (rxRate, txRate) = readNetworkThroughput(now)
        val processes = readProcesses()

        SystemMetrics(
            cpuUsagePercent = cpuPercent,
            usedRamMb = usedRamMb,
            totalRamMb = totalRamMb,
            rxBytesPerSec = rxRate,
            txBytesPerSec = txRate,
            activeVmCount = activeVmCount,
            activeProcesses = processes,
            timestamp = now
        )
    }

    private fun readCpuUsagePercent(): Float {
        return try {
            val line = File("/proc/stat").bufferedReader().use { it.readLine() } ?: return estimateAppCpu()
            if (!line.startsWith("cpu ")) return estimateAppCpu()
            val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (parts.size < 4) return estimateAppCpu()
            val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
            val total = parts.sum()
            val diffTotal = total - prevTotalTime
            val diffIdle = idle - prevIdleTime
            prevTotalTime = total
            prevIdleTime = idle
            if (diffTotal <= 0L) 0f else (((diffTotal - diffIdle).toFloat() / diffTotal.toFloat()) * 100f).coerceIn(0f, 100f)
        } catch (_: Throwable) {
            estimateAppCpu()
        }
    }

    private fun estimateAppCpu(): Float {
        // Fallback on Android 8+ where /proc/stat is SELinux-restricted: read /proc/self/stat
        return try {
            val stat = File("/proc/self/stat").readText().split(" ")
            val utime = stat.getOrNull(13)?.toLongOrNull() ?: 0L
            val stime = stat.getOrNull(14)?.toLongOrNull() ?: 0L
            val totalTicks = utime + stime
            val diff = totalTicks - prevTotalTime
            prevTotalTime = totalTicks
            (diff.toFloat() * 1.5f).coerceIn(0.5f, 100f)
        } catch (_: Throwable) {
            0f
        }
    }

    private fun readRamStats(): Pair<Long, Long> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val total = info.totalMem / (1024L * 1024L)
        val avail = info.availMem / (1024L * 1024L)
        return (total - avail).coerceAtLeast(0L) to total
    }

    private fun readNetworkThroughput(now: Long): Pair<Long, Long> {
        var rxTotal = 0L
        var txTotal = 0L
        try {
            File("/proc/net/dev").forEachLine { line ->
                if (line.contains(":") && !line.trim().startsWith("lo:")) {
                    val data = line.substringAfter(":").trim().split(Regex("\\s+"))
                    rxTotal += data.getOrNull(0)?.toLongOrNull() ?: 0L
                    txTotal += data.getOrNull(8)?.toLongOrNull() ?: 0L
                }
            }
        } catch (_: Throwable) {
        }
        val elapsedMs = (now - prevSampleTime).coerceAtLeast(1L)
        val rxRate = if (prevSampleTime == 0L) 0L else ((rxTotal - prevRxBytes).coerceAtLeast(0L) * 1000L / elapsedMs)
        val txRate = if (prevSampleTime == 0L) 0L else ((txTotal - prevTxBytes).coerceAtLeast(0L) * 1000L / elapsedMs)
        prevRxBytes = rxTotal
        prevTxBytes = txTotal
        prevSampleTime = now
        return rxRate to txRate
    }

    private fun readProcesses(): List<ProcessEntry> {
        val entries = mutableListOf<ProcessEntry>()
        try {
            val proc = ProcessBuilder("/system/bin/ps", "-A", "-o", "PID,RSS,S,NAME")
                .redirectErrorStream(true)
                .start()
            BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                reader.lineSequence().drop(1).take(35).forEach { line ->
                    val cols = line.trim().split(Regex("\\s+"), limit = 4)
                    if (cols.size >= 4) {
                        entries += ProcessEntry(
                            pid = cols[0],
                            memoryKb = cols[1].toLongOrNull() ?: 0L,
                            state = cols[2],
                            name = cols[3]
                        )
                    }
                }
            }
            proc.waitFor()
        } catch (_: Throwable) {
        }
        if (entries.isEmpty()) {
            entries += ProcessEntry(
                pid = android.os.Process.myPid().toString(),
                name = context.packageName,
                state = "R",
                memoryKb = Runtime.getRuntime().totalMemory() / 1024L
            )
        }
        return entries
    }
}
