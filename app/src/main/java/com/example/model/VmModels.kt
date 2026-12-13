package com.example.model

import com.squareup.moshi.JsonClass

enum class AppLanguage(val code: String) {
    ARABIC("ar"),
    ENGLISH("en")
}

enum class GuestOsType(
    val displayNameEn: String,
    val displayNameAr: String,
    val defaultArch: CpuArchitecture,
    val desktopEnv: String,
    val packageFormat: String,
    val defaultRamMb: Int,
    val defaultDiskGb: Int
) {
    UBUNTU("Ubuntu Linux", "أوبونتو لينكس", CpuArchitecture.ARM64, "XFCE4 / LXQt", "DEB", 2048, 16),
    DEBIAN("Debian Linux", "ديبيان لينكس", CpuArchitecture.ARM64, "LXQt", "DEB", 1536, 12),
    ALPINE("Alpine Linux", "ألبين لينكس", CpuArchitecture.ARM64, "XFCE4 / Ash", "APK", 512, 4),
    FEDORA("Fedora Linux", "فيدورا لينكس", CpuArchitecture.ARM64, "LXQt", "RPM", 2048, 16),
    WINDOWS_X64("Windows x86_64", "ويندوز x86_64", CpuArchitecture.X86_64, "Win32 / QEMU TCG", "EXE / MSI", 4096, 32),
    WINDOWS_ARM64("Windows ARM64", "ويندوز ARM64", CpuArchitecture.ARM64, "ARM64 Desktop", "EXE / MSI", 4096, 32),
    CUSTOM("Custom ISO / Disk", "صورة ISO / قرص مخصص", CpuArchitecture.ARM64, "Custom", "RAW / QCOW2", 1024, 8)
}

enum class CpuArchitecture(val qemuArch: String, val label: String) {
    ARM64("aarch64", "ARM64 (aarch64)"),
    X86_64("x86_64", "x86_64 (amd64)")
}

enum class ExecutionMode(val labelEn: String, val labelAr: String) {
    NATIVE_USERSPACE("Native ARM64 Userspace", "تنفيذ محلي (ARM64 Userspace)"),
    QEMU_TCG("QEMU Software Emulation (TCG)", "محاكاة برمجية QEMU (TCG)"),
    QEMU_KVM("QEMU Hardware Virtualization (KVM)", "محاكاة عتادية QEMU (KVM)"),
    WINE_LAYER("Wine Compatibility Layer", "طبقة توافق Wine")
}

enum class DiskFormat(val extension: String, val qemuFormat: String) {
    QCOW2("qcow2", "qcow2"),
    RAW("raw", "raw"),
    IMG("img", "raw")
}

enum class VmStatus {
    STOPPED,
    STARTING,
    RUNNING,
    PAUSED,
    ERROR
}

enum class PerformanceProfile(val labelEn: String, val labelAr: String) {
    ECO("Eco (Battery Saver)", "توفير الطاقة"),
    BALANCED("Balanced", "متوازن"),
    PERFORMANCE("Performance", "أداء عالٍ")
}

enum class NetworkMode(val labelEn: String, val labelAr: String) {
    USER_NAT("User NAT (SLIRP)", "شبكة NAT معزولة"),
    ISOLATED("Offline / Isolated", "معزول / بدون شبكة")
}

@JsonClass(generateAdapter = true)
data class VirtualMachine(
    val id: String,
    val name: String,
    val osType: GuestOsType,
    val architecture: CpuArchitecture,
    val executionMode: ExecutionMode,
    val cpuCores: Int,
    val ramMb: Int,
    val diskSizeGb: Int,
    val diskFormat: DiskFormat,
    val diskPath: String,
    val isoPath: String? = null,
    val resolution: String = "1280x720",
    val vncPort: Int = 5901,
    val qmpPort: Int = 4444,
    val networkMode: NetworkMode = NetworkMode.USER_NAT,
    val performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val sharedFolderEnabled: Boolean = true,
    val kvmRequested: Boolean = false,
    val status: VmStatus = VmStatus.STOPPED,
    val pid: Int? = null,
    val lastStartedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class VmSnapshot(
    val id: String,
    val vmId: String,
    val name: String,
    val description: String,
    val diskCopyPath: String,
    val sizeBytes: Long,
    val createdAt: Long = System.currentTimeMillis()
)

data class HardwareCapabilities(
    val deviceModel: String,
    val hostAbi: String,
    val supportedAbis: List<String>,
    val kernelRelease: String,
    val cpuModel: String,
    val cpuCores: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val internalFreeGb: Double,
    val kvmDeviceExists: Boolean,
    val kvmAccessible: Boolean,
    val qemuAarch64Path: String?,
    val qemuX8664Path: String?,
    val qemuImgPath: String?,
    val shellPath: String?,
    val availableTools: Map<String, String>,
    val nativeJniLoaded: Boolean
)

data class SystemMetrics(
    val cpuUsagePercent: Float = 0f,
    val usedRamMb: Long = 0L,
    val totalRamMb: Long = 0L,
    val rxBytesPerSec: Long = 0L,
    val txBytesPerSec: Long = 0L,
    val activeVmCount: Int = 0,
    val activeProcesses: List<ProcessEntry> = emptyList(),
    val timestamp: Long = System.currentTimeMillis()
)

data class ProcessEntry(
    val pid: String,
    val name: String,
    val state: String,
    val memoryKb: Long
)

enum class LogSeverity {
    INFO,
    WARN,
    ERROR,
    QMP
}

data class VmLogEntry(
    val id: Long = 0,
    val vmId: String,
    val severity: LogSeverity,
    val source: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class BinaryInspectionResult(
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val detectedType: String,
    val architectureHint: String,
    val details: Map<String, String>,
    val hexPreview: String,
    val isValid: Boolean
)

enum class DesktopAppType {
    TERMINAL,
    FILE_MANAGER,
    CODE_EDITOR,
    SYSTEM_MONITOR,
    QEMU_DISPLAY,
    PACKAGE_INSPECTOR
}

data class DesktopWindowState(
    val id: String,
    val appType: DesktopAppType,
    val titleEn: String,
    val titleAr: String,
    val xDp: Float,
    val yDp: Float,
    val widthDp: Float,
    val heightDp: Float,
    val isMinimized: Boolean = false,
    val isMaximized: Boolean = false,
    val zIndex: Int = 0
)

data class FileNode(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val permissions: String
)

data class InstalledPackageItem(
    val id: String,
    val name: String,
    val version: String,
    val format: String,
    val architecture: String,
    val filePath: String,
    val sizeBytes: Long,
    val vmId: String?,
    val status: String,
    val installedAt: Long
)
