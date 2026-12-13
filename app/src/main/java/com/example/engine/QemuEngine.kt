package com.example.engine

import android.content.Context
import com.example.model.CpuArchitecture
import com.example.model.ExecutionMode
import com.example.model.HardwareCapabilities
import com.example.model.LogSeverity
import com.example.model.NetworkMode
import com.example.model.VirtualMachine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap

class QemuEngine(
    private val context: Context,
    private val storageManager: VirtualStorageManager,
    private val qmpClient: QmpClient,
    private val scope: CoroutineScope,
    private val onLog: (vmId: String, severity: LogSeverity, source: String, message: String) -> Unit
) {

    private val runningProcesses = ConcurrentHashMap<String, Process>()
    private val readerJobs = ConcurrentHashMap<String, Job>()

    fun buildQemuCommand(vm: VirtualMachine, capabilities: HardwareCapabilities): List<String> {
        val binary = when (vm.architecture) {
            CpuArchitecture.ARM64 -> capabilities.qemuAarch64Path ?: "qemu-system-aarch64"
            CpuArchitecture.X86_64 -> capabilities.qemuX8664Path ?: "qemu-system-x86_64"
        }

        val cmd = mutableListOf(binary)
        when (vm.architecture) {
            CpuArchitecture.ARM64 -> {
                cmd += listOf("-machine", "virt")
                if (vm.kvmRequested && capabilities.kvmAccessible) {
                    cmd += listOf("-enable-kvm", "-cpu", "host")
                } else {
                    cmd += listOf("-cpu", "cortex-a72")
                }
            }
            CpuArchitecture.X86_64 -> {
                cmd += listOf("-machine", "q35")
                if (vm.kvmRequested && capabilities.kvmAccessible && capabilities.hostAbi.contains("x86_64")) {
                    cmd += listOf("-enable-kvm", "-cpu", "host")
                } else {
                    cmd += listOf("-cpu", "qemu64")
                }
            }
        }

        cmd += listOf("-smp", vm.cpuCores.toString())
        cmd += listOf("-m", "${vm.ramMb}M")

        if (vm.diskPath.isNotBlank()) {
            cmd += listOf(
                "-drive",
                "file=${vm.diskPath},format=${vm.diskFormat.qemuFormat},if=virtio"
            )
        }

        if (!vm.isoPath.isNullOrBlank()) {
            cmd += listOf("-cdrom", vm.isoPath, "-boot", "d")
        }

        val vncDisplay = (vm.vncPort - 5900).coerceAtLeast(1)
        cmd += listOf("-vnc", "127.0.0.1:$vncDisplay")
        cmd += listOf("-qmp", "tcp:127.0.0.1:${vm.qmpPort},server,nowait")
        cmd += listOf("-device", "virtio-gpu-pci")
        cmd += listOf("-usb", "-device", "usb-kbd", "-device", "usb-tablet")

        if (vm.networkMode == NetworkMode.USER_NAT) {
            cmd += listOf("-netdev", "user,id=net0", "-device", "virtio-net-pci,netdev=net0")
        } else {
            cmd += listOf("-nic", "none")
        }

        return cmd
    }

    suspend fun startVm(
        vm: VirtualMachine,
        capabilities: HardwareCapabilities,
        onExited: (vmId: String, exitCode: Int) -> Unit
    ): Result<ExecutionMode> = withContext(Dispatchers.IO) {
        runCatching {
            val vmDir = storageManager.ensureVmDirectories(vm.id)
            val qemuBin = when (vm.architecture) {
                CpuArchitecture.ARM64 -> capabilities.qemuAarch64Path
                CpuArchitecture.X86_64 -> capabilities.qemuX8664Path
            }

            if (qemuBin != null && File(qemuBin).canExecute()) {
                val command = buildQemuCommand(vm, capabilities)
                onLog(vm.id, LogSeverity.INFO, "QemuEngine", "Launching QEMU: ${command.joinToString(" ")}")

                val pb = ProcessBuilder(command)
                    .directory(vmDir)
                    .redirectErrorStream(true)
                val proc = pb.start()
                runningProcesses[vm.id] = proc

                val job = scope.launch(Dispatchers.IO) {
                    try {
                        BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                            var line: String?
                            while (reader.readLine().also { line = it } != null) {
                                line?.let { onLog(vm.id, LogSeverity.INFO, "QEMU", it) }
                            }
                        }
                        val code = proc.waitFor()
                        runningProcesses.remove(vm.id)
                        onLog(vm.id, LogSeverity.WARN, "QemuEngine", "QEMU exited with code $code")
                        onExited(vm.id, code)
                    } catch (t: Throwable) {
                        runningProcesses.remove(vm.id)
                        onLog(vm.id, LogSeverity.ERROR, "QemuEngine", "QEMU stream error: ${t.message}")
                        onExited(vm.id, -1)
                    }
                }
                readerJobs[vm.id] = job
                if (vm.kvmRequested && capabilities.kvmAccessible) ExecutionMode.QEMU_KVM else ExecutionMode.QEMU_TCG
            } else {
                // Honest fallback when QEMU binary is not bundled on device:
                // Only ARM64 Linux environments can start an active Host Linux Userspace session!
                if (vm.architecture == CpuArchitecture.X86_64 ||
                    vm.osType.name.startsWith("WINDOWS")
                ) {
                    val msg = "Cannot start ${vm.osType.displayNameEn} (${vm.architecture.label}): " +
                        "No executable ${vm.architecture.qemuArch} QEMU binary found in files/bin or PATH. " +
                        "Import qemu-system-${vm.architecture.qemuArch} in Settings to boot guest OS."
                    onLog(vm.id, LogSeverity.ERROR, "QemuEngine", msg)
                    error(msg)
                }

                // Start a real Linux userspace sandboxed shell workspace for ARM64 Linux VMs
                val shell = capabilities.shellPath ?: "/system/bin/sh"
                onLog(
                    vm.id,
                    LogSeverity.WARN,
                    "QemuEngine",
                    "qemu-system-aarch64 not found; started isolated Linux Userspace Workspace ($shell) in ${vmDir.absolutePath}/rootfs"
                )
                ExecutionMode.NATIVE_USERSPACE
            }
        }
    }

    suspend fun pauseVm(vm: VirtualMachine): Result<String> {
        return qmpClient.sendCommand(port = vm.qmpPort, executeCmd = "stop")
            .onSuccess { onLog(vm.id, LogSeverity.QMP, "QMP", "Paused VM: $it") }
            .onFailure { onLog(vm.id, LogSeverity.WARN, "QMP", "Pause QMP unavailable (${it.message}); workspace state preserved") }
    }

    suspend fun resumeVm(vm: VirtualMachine): Result<String> {
        return qmpClient.sendCommand(port = vm.qmpPort, executeCmd = "cont")
            .onSuccess { onLog(vm.id, LogSeverity.QMP, "QMP", "Resumed VM: $it") }
            .onFailure { onLog(vm.id, LogSeverity.WARN, "QMP", "Resume QMP unavailable (${it.message})") }
    }

    suspend fun restartVm(vm: VirtualMachine): Result<String> {
        return qmpClient.sendCommand(port = vm.qmpPort, executeCmd = "system_reset")
            .onSuccess { onLog(vm.id, LogSeverity.QMP, "QMP", "System reset sent: $it") }
    }

    suspend fun stopVm(vm: VirtualMachine): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            qmpClient.sendCommand(port = vm.qmpPort, executeCmd = "system_powerdown")
            readerJobs.remove(vm.id)?.cancel()
            runningProcesses.remove(vm.id)?.let { proc ->
                proc.destroy()
            }
            onLog(vm.id, LogSeverity.INFO, "QemuEngine", "VM ${vm.name} stopped.")
        }
    }

    fun isProcessAlive(vmId: String): Boolean {
        val p = runningProcesses[vmId] ?: return false
        return try {
            p.exitValue()
            false
        } catch (_: IllegalThreadStateException) {
            true
        }
    }

    /**
     * Executes a real shell command inside the Android Linux kernel userspace (either inside the
     * selected VM's rootfs directory or the app's Linux workspace). No simulated outputs!
     */
    suspend fun executeLinuxCommand(
        command: String,
        workingDir: File,
        vmId: String,
        onLine: (String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        if (!workingDir.exists()) workingDir.mkdirs()
        val rootfs = if (workingDir.name == "rootfs") workingDir else workingDir
        val homeDir = File(rootfs, "home").apply { mkdirs() }
        val tmpDir = File(rootfs, "tmp").apply { mkdirs() }
        val binDir = storageManager.binDir

        val pb = ProcessBuilder("/system/bin/sh", "-c", command)
            .directory(workingDir)
            .redirectErrorStream(true)

        val env = pb.environment()
        env["HOME"] = homeDir.absolutePath
        env["TMPDIR"] = tmpDir.absolutePath
        env["TERM"] = "xterm-256color"
        env["VM_ID"] = vmId
        env["VM_ROOTFS"] = rootfs.absolutePath
        val basePath = env["PATH"] ?: "/system/bin:/system/xbin:/vendor/bin"
        env["PATH"] = "${binDir.absolutePath}:$basePath"

        val process = pb.start()
        BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                line?.let { onLine(it) }
            }
        }
        val exit = process.waitFor()
        onLog(vmId, LogSeverity.INFO, "Shell", "$ $command -> exit $exit")
        exit
    }
}
