package com.example.data

import com.example.model.InstalledPackageItem
import com.example.model.LogSeverity
import com.example.model.VirtualMachine
import com.example.model.VmLogEntry
import com.example.model.VmSnapshot
import com.example.model.VmStatus
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

class VmRepository(private val dao: VmDao) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val vmAdapter = moshi.adapter(VirtualMachine::class.java).indent("  ")

    val vmsFlow: Flow<List<VirtualMachine>> = dao.observeVms().map { list ->
        list.map { it.toDomain() }
    }

    val snapshotsFlow: Flow<List<VmSnapshot>> = dao.observeAllSnapshots().map { list ->
        list.map { it.toDomain() }
    }

    val packagesFlow: Flow<List<InstalledPackageItem>> = dao.observePackages().map { list ->
        list.map { it.toDomain() }
    }

    val logsFlow: Flow<List<VmLogEntry>> = dao.observeLogs().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun resetRunningStates() {
        dao.resetRunningStatesOnBoot()
    }

    suspend fun saveVm(vm: VirtualMachine) {
        dao.upsertVm(VirtualMachineEntity.fromDomain(vm))
    }

    suspend fun updateVmRuntime(vmId: String, status: VmStatus, modeName: String, startedAt: Long?) {
        dao.updateVmRuntime(vmId, status.name, modeName, startedAt)
    }

    suspend fun deleteVm(vm: VirtualMachine) {
        dao.deleteVm(vm.id)
        runCatching {
            if (vm.diskPath.isNotBlank()) File(vm.diskPath).delete()
        }
    }

    suspend fun saveSnapshot(snapshot: VmSnapshot) {
        dao.insertSnapshot(VmSnapshotEntity.fromDomain(snapshot))
    }

    suspend fun deleteSnapshot(snapshot: VmSnapshot) {
        dao.deleteSnapshot(snapshot.id)
        runCatching { File(snapshot.diskCopyPath).delete() }
    }

    suspend fun savePackage(item: InstalledPackageItem) {
        dao.upsertPackage(InstalledPackageEntity.fromDomain(item))
    }

    suspend fun deletePackage(id: String) {
        dao.deletePackage(id)
    }

    suspend fun log(vmId: String, severity: LogSeverity, source: String, message: String) {
        dao.insertLog(
            VmLogEntity(
                vmId = vmId,
                severity = severity.name,
                source = source,
                message = message,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearLogs() {
        dao.clearLogs()
    }

    fun exportVmConfigJson(vm: VirtualMachine): String {
        return vmAdapter.toJson(vm.copy(status = VmStatus.STOPPED, pid = null))
    }

    fun importVmConfigJson(json: String): Result<VirtualMachine> = runCatching {
        val parsed = vmAdapter.fromJson(json) ?: error("Invalid VM configuration JSON")
        parsed.copy(status = VmStatus.STOPPED, pid = null)
    }
}
