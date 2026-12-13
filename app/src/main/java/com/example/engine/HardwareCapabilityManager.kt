package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import com.example.model.HardwareCapabilities
import java.io.File

class HardwareCapabilityManager(private val context: Context) {

    fun probe(customQemuPath: String? = null): HardwareCapabilities {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRamMb = if (memInfo.totalMem > 0) {
            memInfo.totalMem / (1024L * 1024L)
        } else {
            readMemInfoMb("MemTotal:")
        }
        val availRamMb = if (memInfo.availMem > 0) {
            memInfo.availMem / (1024L * 1024L)
        } else {
            readMemInfoMb("MemAvailable:")
        }

        val statFs = StatFs(context.filesDir.absolutePath)
        val freeGb = statFs.availableBytes / (1024.0 * 1024.0 * 1024.0)

        val kvmFile = File("/dev/kvm")
        val kvmExists = kvmFile.exists()
        val kvmAccessible = kvmExists && (kvmFile.canRead() && kvmFile.canWrite() || NativeBridge.queryKvmVersion() >= 12)

        val cpuModel = readCpuModel()
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        val binDir = File(context.filesDir, "bin").apply { mkdirs() }
        val searchDirs = buildList {
            if (!customQemuPath.isNullOrBlank()) {
                val customFile = File(customQemuPath)
                if (customFile.isDirectory) add(customFile) else customFile.parentFile?.let { add(it) }
            }
            add(binDir)
            context.applicationInfo.nativeLibraryDir?.let { add(File(it)) }
            System.getenv("PATH")?.split(":")?.forEach { pathEntry ->
                if (pathEntry.isNotBlank()) add(File(pathEntry))
            }
            add(File("/system/bin"))
            add(File("/vendor/bin"))
        }

        val qemuAarch64 = findExecutable(
            searchDirs,
            listOf("qemu-system-aarch64", "libqemu-system-aarch64.so"),
            customQemuPath
        )
        val qemuX8664 = findExecutable(
            searchDirs,
            listOf("qemu-system-x86_64", "libqemu-system-x86_64.so"),
            customQemuPath
        )
        val qemuImg = findExecutable(searchDirs, listOf("qemu-img", "libqemu-img.so"), null)
        val shellPath = findExecutable(searchDirs, listOf("bash", "sh"), null)

        val toolCandidates = listOf(
            "sh", "toybox", "busybox", "proot", "python3", "python",
            "node", "clang", "gcc", "java", "dalvikvm", "git", "curl", "tar", "unzip"
        )
        val availableTools = linkedMapOf<String, String>()
        for (tool in toolCandidates) {
            findExecutable(searchDirs, listOf(tool), null)?.let { path ->
                availableTools[tool] = path
            }
        }

        return HardwareCapabilities(
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            hostAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            kernelRelease = NativeBridge.queryKernelUname(),
            cpuModel = cpuModel,
            cpuCores = cpuCores,
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            internalFreeGb = freeGb,
            kvmDeviceExists = kvmExists,
            kvmAccessible = kvmAccessible,
            qemuAarch64Path = qemuAarch64,
            qemuX8664Path = qemuX8664,
            qemuImgPath = qemuImg,
            shellPath = shellPath,
            availableTools = availableTools,
            nativeJniLoaded = NativeBridge.isLoaded
        )
    }

    private fun findExecutable(
        dirs: List<File>,
        names: List<String>,
        explicitFile: String?
    ): String? {
        if (!explicitFile.isNullOrBlank()) {
            val f = File(explicitFile)
            if (f.isFile && names.any { f.name.contains(it.removePrefix("lib").removeSuffix(".so")) }) {
                NativeBridge.ensureExecutable(f)
                if (f.canExecute()) return f.absolutePath
            }
        }
        for (dir in dirs) {
            if (!dir.exists() || !dir.isDirectory) continue
            for (name in names) {
                val candidate = File(dir, name)
                if (candidate.isFile && (candidate.canExecute() || dir == File(context.filesDir, "bin"))) {
                    if (!candidate.canExecute()) NativeBridge.ensureExecutable(candidate)
                    if (candidate.canExecute()) return candidate.absolutePath
                }
            }
        }
        return null
    }

    private fun readCpuModel(): String {
        return try {
            val lines = File("/proc/cpuinfo").readLines()
            val hw = lines.firstOrNull { it.startsWith("Hardware") }?.substringAfter(":")?.trim()
            val model = lines.firstOrNull { it.startsWith("model name") }?.substringAfter(":")?.trim()
            val impl = lines.firstOrNull { it.startsWith("CPU architecture") }?.substringAfter(":")?.trim()
            when {
                !hw.isNullOrBlank() -> hw
                !model.isNullOrBlank() -> model
                !impl.isNullOrBlank() -> "ARMv$impl (${Build.HARDWARE})"
                else -> Build.HARDWARE
            }
        } catch (_: Throwable) {
            Build.HARDWARE
        }
    }

    private fun readMemInfoMb(key: String): Long {
        return try {
            val line = File("/proc/meminfo").useLines { seq ->
                seq.firstOrNull { it.startsWith(key) }
            } ?: return 0L
            val kb = line.replace(Regex("[^0-9]"), "").toLongOrNull() ?: 0L
            kb / 1024L
        } catch (_: Throwable) {
            0L
        }
    }
}
