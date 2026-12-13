package com.example.engine

import android.system.Os
import java.io.File

object NativeBridge {
    val isLoaded: Boolean = try {
        System.loadLibrary("pc_emulator_native")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    private external fun probeKvmApiVersion(): Int
    private external fun getUnameSummary(): String
    private external fun makeExecutable(path: String): Int

    fun queryKvmVersion(): Int {
        return if (isLoaded) {
            try {
                probeKvmApiVersion()
            } catch (_: Throwable) {
                -1
            }
        } else {
            -1
        }
    }

    fun queryKernelUname(): String {
        if (isLoaded) {
            try {
                return getUnameSummary()
            } catch (_: Throwable) {
                // Fallback to android.system.Os
            }
        }
        return try {
            val uts = Os.uname()
            "${uts.sysname} ${uts.release} (${uts.machine})"
        } catch (_: Throwable) {
            System.getProperty("os.arch") ?: "unknown"
        }
    }

    fun ensureExecutable(file: File): Boolean {
        if (!file.exists()) return false
        if (isLoaded) {
            try {
                if (makeExecutable(file.absolutePath) == 0) return true
            } catch (_: Throwable) {
            }
        }
        return try {
            Os.chmod(file.absolutePath, 493) // 0755
            true
        } catch (_: Throwable) {
            file.setExecutable(true, true)
        }
    }
}
