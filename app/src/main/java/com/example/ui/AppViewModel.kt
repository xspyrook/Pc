package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.EmulatorSettings
import com.example.data.SettingsDataStore
import com.example.data.VmRepository
import com.example.engine.HardwareCapabilityManager
import com.example.engine.NativeBridge
import com.example.engine.QemuEngine
import com.example.engine.QmpClient
import com.example.engine.SystemMonitorManager
import com.example.engine.VirtualStorageManager
import com.example.engine.VmForegroundService
import com.example.engine.VncConnectionState
import com.example.engine.VncFramebufferClient
import com.example.model.AppLanguage
import com.example.model.BinaryInspectionResult
import com.example.model.CpuArchitecture
import com.example.model.DesktopAppType
import com.example.model.DesktopWindowState
import com.example.model.DiskFormat
import com.example.model.ExecutionMode
import com.example.model.FileNode
import com.example.model.GuestOsType
import com.example.model.HardwareCapabilities
import com.example.model.InstalledPackageItem
import com.example.model.LogSeverity
import com.example.model.NetworkMode
import com.example.model.PerformanceProfile
import com.example.model.SystemMetrics
import com.example.model.VirtualMachine
import com.example.model.VmLogEntry
import com.example.model.VmSnapshot
import com.example.model.VmStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class TerminalLine(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isCommand: Boolean = false,
    val isError: Boolean = false
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val db = AppDatabase.getInstance(context)
    private val repository = VmRepository(db.vmDao())
    private val settingsStore = SettingsDataStore(context)
    private val capabilityManager = HardwareCapabilityManager(context)
    val storageManager = VirtualStorageManager(context)
    private val qmpClient = QmpClient()
    private val systemMonitor = SystemMonitorManager(context)
    val vncClient = VncFramebufferClient(viewModelScope)

    private val qemuEngine = QemuEngine(
        context = context,
        storageManager = storageManager,
        qmpClient = qmpClient,
        scope = viewModelScope,
        onLog = { vmId, severity, source, message ->
            viewModelScope.launch {
                repository.log(vmId, severity, source, message)
            }
        }
    )

    val settings: StateFlow<EmulatorSettings> = settingsStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = EmulatorSettings()
    )

    val vms: StateFlow<List<VirtualMachine>> = repository.vmsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val snapshots: StateFlow<List<VmSnapshot>> = repository.snapshotsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val packages: StateFlow<List<InstalledPackageItem>> = repository.packagesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val logs: StateFlow<List<VmLogEntry>> = repository.logsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    private val _capabilities = MutableStateFlow(capabilityManager.probe())
    val capabilities: StateFlow<HardwareCapabilities> = _capabilities.asStateFlow()

    private val _metrics = MutableStateFlow(SystemMetrics())
    val metrics: StateFlow<SystemMetrics> = _metrics.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Terminal state
    private val _terminalTargetVmId = MutableStateFlow<String?>(null)
    val terminalTargetVmId: StateFlow<String?> = _terminalTargetVmId.asStateFlow()

    private val _terminalCwd = MutableStateFlow(storageManager.workspaceDir.absolutePath)
    val terminalCwd: StateFlow<String> = _terminalCwd.asStateFlow()

    private val _terminalLines = MutableStateFlow(
        listOf(
            TerminalLine(text = "PC Emulator Linux Userspace Shell — Real Android POSIX /bin/sh"),
            TerminalLine(text = "Kernel: ${NativeBridge.queryKernelUname()}")
        )
    )
    val terminalLines: StateFlow<List<TerminalLine>> = _terminalLines.asStateFlow()

    private val _terminalBusy = MutableStateFlow(false)
    val terminalBusy: StateFlow<Boolean> = _terminalBusy.asStateFlow()

    // File Manager state
    private val _fileCurrentDir = MutableStateFlow(context.filesDir.absolutePath)
    val fileCurrentDir: StateFlow<String> = _fileCurrentDir.asStateFlow()

    private val _fileNodes = MutableStateFlow<List<FileNode>>(emptyList())
    val fileNodes: StateFlow<List<FileNode>> = _fileNodes.asStateFlow()

    private val _inspectedBinary = MutableStateFlow<BinaryInspectionResult?>(null)
    val inspectedBinary: StateFlow<BinaryInspectionResult?> = _inspectedBinary.asStateFlow()

    // Desktop state
    private val _desktopWindows = MutableStateFlow<List<DesktopWindowState>>(
        listOf(
            DesktopWindowState(
                id = "win_term_init",
                appType = DesktopAppType.TERMINAL,
                titleEn = "Terminal",
                titleAr = "الطرفية",
                xDp = 16f,
                yDp = 16f,
                widthDp = 340f,
                heightDp = 260f,
                zIndex = 1
            )
        )
    )
    val desktopWindows: StateFlow<List<DesktopWindowState>> = _desktopWindows.asStateFlow()

    val vncState: StateFlow<VncConnectionState> = vncClient.state
    val vncBitmap: StateFlow<Bitmap?> = vncClient.framebuffer

    // Developer Workspace Code Editor state
    private val _workspaceFiles = MutableStateFlow<List<File>>(emptyList())
    val workspaceFiles: StateFlow<List<File>> = _workspaceFiles.asStateFlow()

    private val _editorFileName = MutableStateFlow("hello_sys.sh")
    val editorFileName: StateFlow<String> = _editorFileName.asStateFlow()

    private val _editorContent = MutableStateFlow(
        "#!/system/bin/sh\necho \"Host Kernel: $(uname -a)\"\necho \"CPU Cores: $(nproc 2>/dev/null || echo unknown)\"\necho \"Workspace: $(pwd)\"\nls -la\n"
    )
    val editorContent: StateFlow<String> = _editorContent.asStateFlow()

    private val _editorOutput = MutableStateFlow("")
    val editorOutput: StateFlow<String> = _editorOutput.asStateFlow()

    private val _isRunningCode = MutableStateFlow(false)
    val isRunningCode: StateFlow<Boolean> = _isRunningCode.asStateFlow()

    private var topZIndex = 2

    init {
        viewModelScope.launch {
            repository.resetRunningStates()
            ensureDefaultWorkspaceSample()
            refreshFiles()
            refreshWorkspaceFiles()
            refreshCapabilities()
        }

        // Real /proc telemetry loop
        viewModelScope.launch {
            while (isActive) {
                val runningCount = vms.value.count { it.status == VmStatus.RUNNING }
                _metrics.value = systemMonitor.sample(runningCount)
                delay(2000)
            }
        }
    }

    private suspend fun ensureDefaultWorkspaceSample() = withContext(Dispatchers.IO) {
        val sample = File(storageManager.workspaceDir, "hello_sys.sh")
        if (!sample.exists()) {
            sample.writeText(_editorContent.value)
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    fun refreshCapabilities() {
        viewModelScope.launch(Dispatchers.IO) {
            _capabilities.value = capabilityManager.probe(settings.value.customQemuPath)
        }
    }

    // --- Settings Actions ---
    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsStore.setLanguage(language) }
    }

    fun setPureBlackTheme(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setPureBlackTheme(enabled) }
    }

    fun setPerformanceProfile(profile: PerformanceProfile) {
        viewModelScope.launch { settingsStore.setPerformanceProfile(profile) }
    }

    fun setNetworkMode(mode: NetworkMode) {
        viewModelScope.launch { settingsStore.setNetworkMode(mode) }
    }

    fun setVncEndpoint(host: String, port: Int) {
        viewModelScope.launch { settingsStore.setVncEndpoint(host.trim(), port) }
    }

    fun setSharedFolderUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            settingsStore.setSharedFolderUri(uri.toString())
            repository.log("SYSTEM", LogSeverity.INFO, "SAF", "Shared directory configured: $uri")
        }
    }

    fun importQemuBinary(uri: Uri) {
        viewModelScope.launch {
            val result = storageManager.importUriToDir(uri, storageManager.binDir)
            result.onSuccess { file ->
                NativeBridge.ensureExecutable(file)
                settingsStore.setCustomQemuPath(file.absolutePath)
                refreshCapabilities()
                repository.log("SYSTEM", LogSeverity.INFO, "Toolchain", "Imported binary: ${file.absolutePath}")
                _statusBanner.value = "Imported ${file.name}"
            }.onFailure { err ->
                _statusBanner.value = err.message
            }
        }
    }

    // --- VM Lifecycle Actions ---
    fun createVirtualMachine(
        name: String,
        osType: GuestOsType,
        architecture: CpuArchitecture,
        cpuCores: Int,
        ramMb: Int,
        diskSizeGb: Int,
        diskFormat: DiskFormat,
        resolution: String,
        performanceProfile: PerformanceProfile,
        networkMode: NetworkMode,
        kvmRequested: Boolean,
        isoUri: Uri? = null
    ) {
        viewModelScope.launch {
            val vmId = UUID.randomUUID().toString().take(8)
            storageManager.ensureVmDirectories(vmId)
            val diskResult = storageManager.createVirtualDisk(vmId, diskSizeGb, diskFormat)
            diskResult.onFailure { err ->
                _statusBanner.value = err.message
                return@launch
            }
            val diskPath = diskResult.getOrThrow().absolutePath

            var isoPath: String? = null
            if (isoUri != null) {
                storageManager.importUriToDir(isoUri, storageManager.isosDir).onSuccess {
                    isoPath = it.absolutePath
                }
            }

            val caps = _capabilities.value
            val executionMode = when {
                osType.name.startsWith("WINDOWS") && architecture == CpuArchitecture.X86_64 -> ExecutionMode.QEMU_TCG
                kvmRequested && caps.kvmAccessible -> ExecutionMode.QEMU_KVM
                (architecture == CpuArchitecture.ARM64 && caps.qemuAarch64Path != null) ||
                    (architecture == CpuArchitecture.X86_64 && caps.qemuX8664Path != null) -> ExecutionMode.QEMU_TCG
                else -> ExecutionMode.NATIVE_USERSPACE
            }

            val vmIndex = vms.value.size
            val vm = VirtualMachine(
                id = vmId,
                name = name.ifBlank { "${osType.displayNameEn} #$vmIndex" },
                osType = osType,
                architecture = architecture,
                executionMode = executionMode,
                cpuCores = cpuCores.coerceIn(1, caps.cpuCores.coerceAtLeast(2)),
                ramMb = ramMb.coerceIn(256, (caps.totalRamMb.toInt() - 512).coerceAtLeast(512)),
                diskSizeGb = diskSizeGb,
                diskFormat = diskFormat,
                diskPath = diskPath,
                isoPath = isoPath,
                resolution = resolution,
                vncPort = 5901 + vmIndex,
                qmpPort = 4444 + vmIndex,
                networkMode = networkMode,
                performanceProfile = performanceProfile,
                kvmRequested = kvmRequested && caps.kvmAccessible
            )
            repository.saveVm(vm)
            repository.log(vm.id, LogSeverity.INFO, "VMManager", "Created ${vm.name} (${vm.diskFormat.name} ${vm.diskSizeGb}GB)")
        }
    }

    fun attachIsoToVm(vm: VirtualMachine, uri: Uri) {
        viewModelScope.launch {
            storageManager.importUriToDir(uri, storageManager.isosDir).onSuccess { file ->
                repository.saveVm(vm.copy(isoPath = file.absolutePath))
                repository.log(vm.id, LogSeverity.INFO, "Storage", "Attached image: ${file.name}")
                _statusBanner.value = "Attached ${file.name}"
            }.onFailure {
                _statusBanner.value = it.message
            }
        }
    }

    fun startVm(vm: VirtualMachine) {
        viewModelScope.launch {
            repository.updateVmRuntime(vm.id, VmStatus.STARTING, vm.executionMode.name, System.currentTimeMillis())
            val result = qemuEngine.startVm(vm, _capabilities.value) { exitedId, code ->
                viewModelScope.launch {
                    val status = if (code == 0) VmStatus.STOPPED else VmStatus.ERROR
                    repository.updateVmRuntime(exitedId, status, vm.executionMode.name, null)
                    if (vms.value.none { it.status == VmStatus.RUNNING }) {
                        VmForegroundService.stop(context)
                    }
                }
            }
            result.onSuccess { activeMode ->
                repository.updateVmRuntime(vm.id, VmStatus.RUNNING, activeMode.name, System.currentTimeMillis())
                VmForegroundService.start(context, vm.name)
                selectTerminalTarget(vm.id)
                if (activeMode == ExecutionMode.QEMU_KVM || activeMode == ExecutionMode.QEMU_TCG) {
                    delay(800)
                    vncClient.connect("127.0.0.1", vm.vncPort)
                }
            }.onFailure { err ->
                repository.updateVmRuntime(vm.id, VmStatus.ERROR, vm.executionMode.name, null)
                _statusBanner.value = err.message
            }
        }
    }

    fun pauseVm(vm: VirtualMachine) {
        viewModelScope.launch {
            qemuEngine.pauseVm(vm)
            repository.updateVmRuntime(vm.id, VmStatus.PAUSED, vm.executionMode.name, vm.lastStartedAt)
        }
    }

    fun resumeVm(vm: VirtualMachine) {
        viewModelScope.launch {
            qemuEngine.resumeVm(vm)
            repository.updateVmRuntime(vm.id, VmStatus.RUNNING, vm.executionMode.name, vm.lastStartedAt)
        }
    }

    fun restartVm(vm: VirtualMachine) {
        viewModelScope.launch {
            qemuEngine.restartVm(vm)
            repository.log(vm.id, LogSeverity.INFO, "VMManager", "Restart requested for ${vm.name}")
        }
    }

    fun stopVm(vm: VirtualMachine) {
        viewModelScope.launch {
            qemuEngine.stopVm(vm)
            vncClient.disconnect()
            repository.updateVmRuntime(vm.id, VmStatus.STOPPED, vm.executionMode.name, null)
            if (vms.value.none { it.id != vm.id && it.status == VmStatus.RUNNING }) {
                VmForegroundService.stop(context)
            }
        }
    }

    fun deleteVm(vm: VirtualMachine) {
        viewModelScope.launch {
            if (vm.status == VmStatus.RUNNING || vm.status == VmStatus.PAUSED) {
                qemuEngine.stopVm(vm)
            }
            repository.deleteVm(vm)
            repository.log(vm.id, LogSeverity.WARN, "VMManager", "Deleted VM ${vm.name}")
        }
    }

    fun createSnapshot(vm: VirtualMachine, name: String) {
        viewModelScope.launch {
            val snapId = UUID.randomUUID().toString().take(8)
            val result = storageManager.createSnapshotCopy(vm.id, snapId, vm.diskPath)
            result.onSuccess { file ->
                repository.saveSnapshot(
                    VmSnapshot(
                        id = snapId,
                        vmId = vm.id,
                        name = name.ifBlank { "snap-$snapId" },
                        description = "${vm.diskFormat.name} snapshot",
                        diskCopyPath = file.absolutePath,
                        sizeBytes = file.length()
                    )
                )
                repository.log(vm.id, LogSeverity.INFO, "Snapshots", "Saved snapshot $name")
                _statusBanner.value = "Snapshot saved"
            }.onFailure {
                _statusBanner.value = it.message
            }
        }
    }

    fun restoreSnapshot(snapshot: VmSnapshot) {
        viewModelScope.launch {
            val vm = vms.value.firstOrNull { it.id == snapshot.vmId } ?: return@launch
            if (vm.status == VmStatus.RUNNING) {
                _statusBanner.value = "Stop VM before restoring disk snapshot"
                return@launch
            }
            storageManager.restoreSnapshotCopy(snapshot.diskCopyPath, vm.diskPath)
                .onSuccess {
                    repository.log(vm.id, LogSeverity.INFO, "Snapshots", "Restored snapshot ${snapshot.name}")
                    _statusBanner.value = "Restored ${snapshot.name}"
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun deleteSnapshot(snapshot: VmSnapshot) {
        viewModelScope.launch { repository.deleteSnapshot(snapshot) }
    }

    fun exportVmConfig(vm: VirtualMachine, targetUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = repository.exportVmConfigJson(vm)
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot write config")
            }.onSuccess {
                _statusBanner.value = "Exported ${vm.name}.json"
            }.onFailure {
                _statusBanner.value = it.message
            }
        }
    }

    fun importVmConfig(sourceUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Cannot read file")
                val parsed = repository.importVmConfigJson(json).getOrThrow()
                val newId = UUID.randomUUID().toString().take(8)
                storageManager.ensureVmDirectories(newId)
                val diskFile = storageManager.createVirtualDisk(newId, parsed.diskSizeGb, parsed.diskFormat).getOrThrow()
                val importedVm = parsed.copy(id = newId, diskPath = diskFile.absolutePath)
                repository.saveVm(importedVm)
                repository.log(newId, LogSeverity.INFO, "VMManager", "Imported VM config ${importedVm.name}")
            }.onFailure {
                _statusBanner.value = it.message
            }
        }
    }

    fun buildQemuCliPreview(vm: VirtualMachine): String {
        return qemuEngine.buildQemuCommand(vm, _capabilities.value).joinToString(" ")
    }

    // --- Terminal Actions ---
    fun selectTerminalTarget(vmId: String?) {
        _terminalTargetVmId.value = vmId
        val targetDir = if (vmId != null) {
            storageManager.ensureVmDirectories(vmId).resolve("rootfs")
        } else {
            storageManager.workspaceDir
        }
        _terminalCwd.value = targetDir.absolutePath
    }

    fun executeTerminalCommand(rawCommand: String) {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return

        if (cmd == "clear") {
            clearTerminal()
            return
        }

        val currentLines = _terminalLines.value.toMutableList()
        currentLines += TerminalLine(text = "$ $cmd", isCommand = true)
        _terminalLines.value = currentLines

        // Handle built-in cd tracking so working directory persists between commands
        if (cmd == "cd" || cmd.startsWith("cd ")) {
            val arg = cmd.removePrefix("cd").trim()
            val cwdFile = File(_terminalCwd.value)
            val target = when {
                arg.isEmpty() || arg == "~" -> storageManager.workspaceDir
                arg == ".." -> cwdFile.parentFile ?: cwdFile
                arg.startsWith("/") -> File(arg)
                else -> File(cwdFile, arg)
            }
            if (target.exists() && target.isDirectory) {
                _terminalCwd.value = target.canonicalPath
            } else {
                _terminalLines.value = _terminalLines.value + TerminalLine(
                    text = "cd: ${target.path}: No such directory",
                    isError = true
                )
            }
            return
        }

        viewModelScope.launch {
            _terminalBusy.value = true
            val cwd = File(_terminalCwd.value)
            val vmId = _terminalTargetVmId.value ?: "HOST"
            try {
                val exit = qemuEngine.executeLinuxCommand(cmd, cwd, vmId) { line ->
                    _terminalLines.value = (_terminalLines.value + TerminalLine(text = line)).takeLast(400)
                }
                if (exit != 0) {
                    _terminalLines.value = _terminalLines.value + TerminalLine(
                        text = "[exit $exit]",
                        isError = true
                    )
                }
            } catch (t: Throwable) {
                _terminalLines.value = _terminalLines.value + TerminalLine(
                    text = "Error: ${t.message}",
                    isError = true
                )
            } finally {
                _terminalBusy.value = false
            }
        }
    }

    fun clearTerminal() {
        _terminalLines.value = emptyList()
    }

    // --- File Manager Actions ---
    fun refreshFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val dir = File(_fileCurrentDir.value)
            val list = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                ?.map { f ->
                    val perms = buildString {
                        append(if (f.isDirectory) 'd' else '-')
                        append(if (f.canRead()) 'r' else '-')
                        append(if (f.canWrite()) 'w' else '-')
                        append(if (f.canExecute()) 'x' else '-')
                    }
                    FileNode(
                        name = f.name,
                        path = f.absolutePath,
                        isDirectory = f.isDirectory,
                        sizeBytes = if (f.isDirectory) (f.list()?.size?.toLong() ?: 0L) else f.length(),
                        lastModified = f.lastModified(),
                        permissions = perms
                    )
                } ?: emptyList()
            _fileNodes.value = list
        }
    }

    fun navigateToDirectory(path: String) {
        val f = File(path)
        if (f.exists() && f.isDirectory) {
            _fileCurrentDir.value = f.absolutePath
            refreshFiles()
        }
    }

    fun navigateUpDirectory() {
        val current = File(_fileCurrentDir.value)
        val rootLimit = context.filesDir.parentFile
        val parent = current.parentFile
        if (parent != null && parent.absolutePath.startsWith(context.filesDir.absolutePath)) {
            _fileCurrentDir.value = parent.absolutePath
            refreshFiles()
        } else if (rootLimit != null && current.absolutePath != context.filesDir.absolutePath) {
            _fileCurrentDir.value = context.filesDir.absolutePath
            refreshFiles()
        }
    }

    fun createDirectory(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val safe = name.trim().replace("/", "_")
            if (safe.isNotEmpty()) {
                File(_fileCurrentDir.value, safe).mkdirs()
                refreshFiles()
            }
        }
    }

    fun createOrUpdateFile(name: String, content: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val safe = name.trim().replace("/", "_")
            if (safe.isNotEmpty()) {
                File(_fileCurrentDir.value, safe).writeText(content)
                refreshFiles()
            }
        }
    }

    fun deleteFileNode(node: FileNode) {
        viewModelScope.launch(Dispatchers.IO) {
            File(node.path).deleteRecursively()
            refreshFiles()
        }
    }

    suspend fun readFileText(path: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(path)
            if (f.length() > 512 * 1024) {
                f.inputStream().bufferedReader().use {
                    val buf = CharArray(8192)
                    val n = it.read(buf)
                    if (n > 0) String(buf, 0, n) + "\n... [truncated]" else ""
                }
            } else {
                f.readText()
            }
        }.getOrElse { "Unable to read file: ${it.message}" }
    }

    fun importFileToCurrentDir(uri: Uri) {
        viewModelScope.launch {
            storageManager.importUriToDir(uri, File(_fileCurrentDir.value))
                .onSuccess {
                    refreshFiles()
                    _statusBanner.value = "Imported ${it.name}"
                }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun exportFileFromPath(sourcePath: String, targetUri: Uri) {
        viewModelScope.launch {
            storageManager.exportFileToUri(File(sourcePath), targetUri)
                .onSuccess { _statusBanner.value = "Exported file" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun inspectBinary(filePath: String) {
        viewModelScope.launch {
            _inspectedBinary.value = storageManager.inspectBinaryFile(File(filePath))
        }
    }

    fun inspectExternalUri(uri: Uri) {
        viewModelScope.launch {
            val cacheDir = File(context.cacheDir, "inspect").apply { mkdirs() }
            storageManager.importUriToDir(uri, cacheDir).onSuccess { file ->
                _inspectedBinary.value = storageManager.inspectBinaryFile(file)
            }.onFailure {
                _statusBanner.value = it.message
            }
        }
    }

    // --- Packages & Applications ---
    fun importAndRegisterPackage(uri: Uri) {
        viewModelScope.launch {
            val pkgDir = File(context.filesDir, "packages").apply { mkdirs() }
            storageManager.importUriToDir(uri, pkgDir).onSuccess { file ->
                val inspection = storageManager.inspectBinaryFile(file)
                val pkg = InstalledPackageItem(
                    id = UUID.randomUUID().toString().take(8),
                    name = file.nameWithoutExtension,
                    version = "Imported",
                    format = inspection.detectedType,
                    architecture = inspection.architectureHint,
                    filePath = file.absolutePath,
                    sizeBytes = file.length(),
                    vmId = vms.value.firstOrNull { it.status == VmStatus.RUNNING }?.id,
                    status = "Inspected (${inspection.architectureHint})",
                    installedAt = System.currentTimeMillis()
                )
                repository.savePackage(pkg)
                _inspectedBinary.value = inspection
                repository.log("APPS", LogSeverity.INFO, "PackageInspector", "Registered ${file.name}: ${inspection.detectedType}")
                _statusBanner.value = "${file.name}: ${inspection.detectedType}"
            }.onFailure {
                _statusBanner.value = it.message
            }
        }
    }

    fun deletePackageItem(id: String) {
        viewModelScope.launch { repository.deletePackage(id) }
    }

    // --- Desktop Window Manager ---
    fun openDesktopWindow(appType: DesktopAppType) {
        val existing = _desktopWindows.value.firstOrNull { it.appType == appType }
        if (existing != null) {
            focusDesktopWindow(existing.id)
            return
        }
        val (titleEn, titleAr) = when (appType) {
            DesktopAppType.TERMINAL -> "Terminal" to "الطرفية"
            DesktopAppType.FILE_MANAGER -> "File Manager" to "مدير الملفات"
            DesktopAppType.CODE_EDITOR -> "Code Studio" to "محرر الأكواد"
            DesktopAppType.SYSTEM_MONITOR -> "System Monitor" to "مراقب النظام"
            DesktopAppType.QEMU_DISPLAY -> "QEMU VNC Display" to "شاشة QEMU VNC"
            DesktopAppType.PACKAGE_INSPECTOR -> "Package Inspector" to "فاحص الحزم"
        }
        val offset = (_desktopWindows.value.size * 22f) % 88f
        val newWin = DesktopWindowState(
            id = "win_${UUID.randomUUID().toString().take(6)}",
            appType = appType,
            titleEn = titleEn,
            titleAr = titleAr,
            xDp = 18f + offset,
            yDp = 18f + offset,
            widthDp = 340f,
            heightDp = 280f,
            zIndex = ++topZIndex
        )
        _desktopWindows.value = _desktopWindows.value + newWin
    }

    fun focusDesktopWindow(id: String) {
        topZIndex++
        _desktopWindows.value = _desktopWindows.value.map {
            if (it.id == id) it.copy(isMinimized = false, zIndex = topZIndex) else it
        }
    }

    fun minimizeDesktopWindow(id: String) {
        _desktopWindows.value = _desktopWindows.value.map {
            if (it.id == id) it.copy(isMinimized = true) else it
        }
    }

    fun toggleMaximizeDesktopWindow(id: String) {
        topZIndex++
        _desktopWindows.value = _desktopWindows.value.map {
            if (it.id == id) it.copy(isMaximized = !it.isMaximized, isMinimized = false, zIndex = topZIndex) else it
        }
    }

    fun closeDesktopWindow(id: String) {
        _desktopWindows.value = _desktopWindows.value.filterNot { it.id == id }
    }

    fun closeAllDesktopWindows() {
        _desktopWindows.value = emptyList()
    }

    fun moveDesktopWindow(id: String, deltaXDp: Float, deltaYDp: Float) {
        _desktopWindows.value = _desktopWindows.value.map {
            if (it.id == id && !it.isMaximized) {
                it.copy(
                    xDp = (it.xDp + deltaXDp).coerceAtLeast(0f),
                    yDp = (it.yDp + deltaYDp).coerceAtLeast(0f)
                )
            } else it
        }
    }

    fun resizeDesktopWindow(id: String, deltaWDp: Float, deltaHDp: Float) {
        _desktopWindows.value = _desktopWindows.value.map {
            if (it.id == id && !it.isMaximized) {
                it.copy(
                    widthDp = (it.widthDp + deltaWDp).coerceIn(220f, 900f),
                    heightDp = (it.heightDp + deltaHDp).coerceIn(170f, 700f)
                )
            } else it
        }
    }

    fun connectVnc(host: String = settings.value.defaultVncHost, port: Int = settings.value.defaultVncPort) {
        vncClient.connect(host, port)
    }

    fun disconnectVnc() {
        vncClient.disconnect()
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readClipboardText(): String {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        return cm?.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
    }

    // --- Developer Workspace Editor ---
    fun refreshWorkspaceFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            _workspaceFiles.value = storageManager.workspaceDir
                .listFiles()
                ?.filter { it.isFile }
                ?.sortedBy { it.name.lowercase() }
                ?: emptyList()
        }
    }

    fun loadWorkspaceFile(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            _editorFileName.value = file.name
            _editorContent.value = runCatching { file.readText() }.getOrDefault("")
        }
    }

    fun updateEditorFileName(name: String) {
        _editorFileName.value = name
    }

    fun updateEditorContent(content: String) {
        _editorContent.value = content
    }

    fun saveAndRunWorkspaceFile(runAfterSave: Boolean) {
        viewModelScope.launch {
            val safeName = _editorFileName.value.trim().ifEmpty { "script.sh" }.replace("/", "_")
            val file = File(storageManager.workspaceDir, safeName)
            withContext(Dispatchers.IO) {
                file.writeText(_editorContent.value)
                NativeBridge.ensureExecutable(file)
            }
            refreshWorkspaceFiles()

            if (!runAfterSave) {
                _editorOutput.value = "Saved ${file.name} (${file.length()} bytes)"
                return@launch
            }

            _isRunningCode.value = true
            val outBuilder = StringBuilder()
            val caps = _capabilities.value
            val cmd = when {
                safeName.endsWith(".py", true) -> {
                    val py = caps.availableTools["python3"] ?: caps.availableTools["python"]
                    if (py != null) "$py \"${file.absolutePath}\""
                    else {
                        _editorOutput.value = "python3 interpreter is not installed on this device PATH/bin.\nSave succeeded at: ${file.absolutePath}"
                        _isRunningCode.value = false
                        return@launch
                    }
                }
                safeName.endsWith(".js", true) -> {
                    val node = caps.availableTools["node"]
                    if (node != null) "$node \"${file.absolutePath}\""
                    else {
                        _editorOutput.value = "Node.js binary is not installed on this device PATH/bin.\nSave succeeded at: ${file.absolutePath}"
                        _isRunningCode.value = false
                        return@launch
                    }
                }
                safeName.endsWith(".c", true) || safeName.endsWith(".cpp", true) -> {
                    val cc = caps.availableTools["clang"] ?: caps.availableTools["gcc"]
                    if (cc != null) {
                        val outBin = File(storageManager.workspaceDir, safeName.substringBeforeLast("."))
                        "$cc \"${file.absolutePath}\" -o \"${outBin.absolutePath}\" && \"${outBin.absolutePath}\""
                    } else {
                        _editorOutput.value = "C/C++ compiler (clang/gcc) is not available on this device PATH/bin.\nSave succeeded at: ${file.absolutePath}"
                        _isRunningCode.value = false
                        return@launch
                    }
                }
                else -> "/system/bin/sh \"${file.absolutePath}\""
            }

            try {
                val exit = qemuEngine.executeLinuxCommand(cmd, storageManager.workspaceDir, "DEV") { line ->
                    outBuilder.appendLine(line)
                    _editorOutput.value = outBuilder.toString()
                }
                outBuilder.appendLine("\n[Process exited with code $exit]")
                _editorOutput.value = outBuilder.toString()
            } catch (t: Throwable) {
                _editorOutput.value = "Execution failed: ${t.message}"
            } finally {
                _isRunningCode.value = false
            }
        }
    }

    fun clearLogs() {
        viewModelScope.launch { repository.clearLogs() }
    }

    fun exportLogsToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val text = logs.value.joinToString("\n") {
                    "[${it.timestamp}] [${it.severity}] [${it.vmId}/${it.source}] ${it.message}"
                }
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                _statusBanner.value = "Logs exported"
            }.onFailure {
                _statusBanner.value = it.message
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        vncClient.disconnect()
    }
}
