package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.CpuArchitecture
import com.example.model.DiskFormat
import com.example.model.ExecutionMode
import com.example.model.GuestOsType
import com.example.model.InstalledPackageItem
import com.example.model.LogSeverity
import com.example.model.NetworkMode
import com.example.model.PerformanceProfile
import com.example.model.VirtualMachine
import com.example.model.VmLogEntry
import com.example.model.VmSnapshot
import com.example.model.VmStatus

@Entity(tableName = "virtual_machines")
data class VirtualMachineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val osType: String,
    val architecture: String,
    val executionMode: String,
    val cpuCores: Int,
    val ramMb: Int,
    val diskSizeGb: Int,
    val diskFormat: String,
    val diskPath: String,
    val isoPath: String?,
    val resolution: String,
    val vncPort: Int,
    val qmpPort: Int,
    val networkMode: String,
    val performanceProfile: String,
    val sharedFolderEnabled: Boolean,
    val kvmRequested: Boolean,
    val status: String,
    val pid: Int?,
    val lastStartedAt: Long?,
    val createdAt: Long
) {
    fun toDomain(): VirtualMachine = VirtualMachine(
        id = id,
        name = name,
        osType = GuestOsType.valueOf(osType),
        architecture = CpuArchitecture.valueOf(architecture),
        executionMode = ExecutionMode.valueOf(executionMode),
        cpuCores = cpuCores,
        ramMb = ramMb,
        diskSizeGb = diskSizeGb,
        diskFormat = DiskFormat.valueOf(diskFormat),
        diskPath = diskPath,
        isoPath = isoPath,
        resolution = resolution,
        vncPort = vncPort,
        qmpPort = qmpPort,
        networkMode = NetworkMode.valueOf(networkMode),
        performanceProfile = PerformanceProfile.valueOf(performanceProfile),
        sharedFolderEnabled = sharedFolderEnabled,
        kvmRequested = kvmRequested,
        status = VmStatus.valueOf(status),
        pid = pid,
        lastStartedAt = lastStartedAt,
        createdAt = createdAt
    )

    companion object {
        fun fromDomain(vm: VirtualMachine): VirtualMachineEntity = VirtualMachineEntity(
            id = vm.id,
            name = vm.name,
            osType = vm.osType.name,
            architecture = vm.architecture.name,
            executionMode = vm.executionMode.name,
            cpuCores = vm.cpuCores,
            ramMb = vm.ramMb,
            diskSizeGb = vm.diskSizeGb,
            diskFormat = vm.diskFormat.name,
            diskPath = vm.diskPath,
            isoPath = vm.isoPath,
            resolution = vm.resolution,
            vncPort = vm.vncPort,
            qmpPort = vm.qmpPort,
            networkMode = vm.networkMode.name,
            performanceProfile = vm.performanceProfile.name,
            sharedFolderEnabled = vm.sharedFolderEnabled,
            kvmRequested = vm.kvmRequested,
            status = vm.status.name,
            pid = vm.pid,
            lastStartedAt = vm.lastStartedAt,
            createdAt = vm.createdAt
        )
    }
}

@Entity(tableName = "vm_snapshots")
data class VmSnapshotEntity(
    @PrimaryKey val id: String,
    val vmId: String,
    val name: String,
    val description: String,
    val diskCopyPath: String,
    val sizeBytes: Long,
    val createdAt: Long
) {
    fun toDomain(): VmSnapshot = VmSnapshot(
        id = id,
        vmId = vmId,
        name = name,
        description = description,
        diskCopyPath = diskCopyPath,
        sizeBytes = sizeBytes,
        createdAt = createdAt
    )

    companion object {
        fun fromDomain(s: VmSnapshot): VmSnapshotEntity = VmSnapshotEntity(
            id = s.id,
            vmId = s.vmId,
            name = s.name,
            description = s.description,
            diskCopyPath = s.diskCopyPath,
            sizeBytes = s.sizeBytes,
            createdAt = s.createdAt
        )
    }
}

@Entity(tableName = "installed_packages")
data class InstalledPackageEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val format: String,
    val architecture: String,
    val filePath: String,
    val sizeBytes: Long,
    val vmId: String?,
    val status: String,
    val installedAt: Long
) {
    fun toDomain(): InstalledPackageItem = InstalledPackageItem(
        id = id,
        name = name,
        version = version,
        format = format,
        architecture = architecture,
        filePath = filePath,
        sizeBytes = sizeBytes,
        vmId = vmId,
        status = status,
        installedAt = installedAt
    )

    companion object {
        fun fromDomain(item: InstalledPackageItem): InstalledPackageEntity = InstalledPackageEntity(
            id = item.id,
            name = item.name,
            version = item.version,
            format = item.format,
            architecture = item.architecture,
            filePath = item.filePath,
            sizeBytes = item.sizeBytes,
            vmId = item.vmId,
            status = item.status,
            installedAt = item.installedAt
        )
    }
}

@Entity(tableName = "vm_logs")
data class VmLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vmId: String,
    val severity: String,
    val source: String,
    val message: String,
    val timestamp: Long
) {
    fun toDomain(): VmLogEntry = VmLogEntry(
        id = id,
        vmId = vmId,
        severity = LogSeverity.valueOf(severity),
        source = source,
        message = message,
        timestamp = timestamp
    )
}
