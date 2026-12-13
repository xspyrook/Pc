package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VmDao {
    @Query("SELECT * FROM virtual_machines ORDER BY createdAt DESC")
    fun observeVms(): Flow<List<VirtualMachineEntity>>

    @Query("SELECT * FROM virtual_machines WHERE id = :id LIMIT 1")
    suspend fun getVmById(id: String): VirtualMachineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVm(vm: VirtualMachineEntity)

    @Query("UPDATE virtual_machines SET status = :status, executionMode = :mode, lastStartedAt = :startedAt WHERE id = :id")
    suspend fun updateVmRuntime(id: String, status: String, mode: String, startedAt: Long?)

    @Query("UPDATE virtual_machines SET status = 'STOPPED' WHERE status IN ('RUNNING', 'STARTING', 'PAUSED')")
    suspend fun resetRunningStatesOnBoot()

    @Query("DELETE FROM virtual_machines WHERE id = :id")
    suspend fun deleteVm(id: String)

    // Snapshots
    @Query("SELECT * FROM vm_snapshots ORDER BY createdAt DESC")
    fun observeAllSnapshots(): Flow<List<VmSnapshotEntity>>

    @Query("SELECT * FROM vm_snapshots WHERE vmId = :vmId ORDER BY createdAt DESC")
    fun observeSnapshotsForVm(vmId: String): Flow<List<VmSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: VmSnapshotEntity)

    @Query("DELETE FROM vm_snapshots WHERE id = :id")
    suspend fun deleteSnapshot(id: String)

    // Packages
    @Query("SELECT * FROM installed_packages ORDER BY installedAt DESC")
    fun observePackages(): Flow<List<InstalledPackageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPackage(pkg: InstalledPackageEntity)

    @Query("DELETE FROM installed_packages WHERE id = :id")
    suspend fun deletePackage(id: String)

    // Logs
    @Query("SELECT * FROM vm_logs ORDER BY timestamp DESC, id DESC LIMIT 400")
    fun observeLogs(): Flow<List<VmLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: VmLogEntity)

    @Query("DELETE FROM vm_logs")
    suspend fun clearLogs()
}
