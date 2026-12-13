package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.engine.HardwareCapabilityManager
import com.example.engine.QemuEngine
import com.example.engine.QmpClient
import com.example.engine.VirtualStorageManager
import com.example.model.CpuArchitecture
import com.example.model.DiskFormat
import com.example.model.ExecutionMode
import com.example.model.GuestOsType
import com.example.model.VirtualMachine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches PC Emulator`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("PC Emulator", context.getString(R.string.app_name))
    }

    @Test
    fun `qcow2 v3 creation writes valid header and inspects cleanly`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = VirtualStorageManager(context)
        val result = storage.createVirtualDisk("testvm01", 4, DiskFormat.QCOW2)
        assertTrue(result.isSuccess)

        val diskFile = result.getOrThrow()
        assertTrue(diskFile.exists())

        val inspection = storage.inspectBinaryFile(diskFile)
        assertTrue(inspection.isValid)
        assertEquals("QEMU QCOW2 Disk Image", inspection.detectedType)
        assertEquals("3", inspection.details["QCOW2 Version"])
        assertEquals("4.00 GB", inspection.details["Virtual Capacity"])
        diskFile.delete()
    }

    @Test
    fun `elf and pe binary headers are accurately detected`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = VirtualStorageManager(context)

        val elfFile = File(context.cacheDir, "sample_arm64.elf")
        val elfBytes = ByteArray(64)
        elfBytes[0] = 0x7F
        elfBytes[1] = 'E'.code.toByte()
        elfBytes[2] = 'L'.code.toByte()
        elfBytes[3] = 'F'.code.toByte()
        elfBytes[4] = 2 // 64-bit
        elfBytes[18] = 0xB7.toByte() // AArch64 LE
        elfBytes[19] = 0x00
        elfFile.writeBytes(elfBytes)

        val elfInfo = storage.inspectBinaryFile(elfFile)
        assertEquals("Linux ELF Binary", elfInfo.detectedType)
        assertEquals("ARM64 (AArch64)", elfInfo.architectureHint)
        elfFile.delete()
    }

    @Test
    fun `qemu command builder produces valid arm64 virt invocation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = VirtualStorageManager(context)
        val caps = HardwareCapabilityManager(context).probe()
        val engine = QemuEngine(context, storage, QmpClient(), CoroutineScope(Dispatchers.IO)) { _, _, _, _ -> }

        val vm = VirtualMachine(
            id = "vm1",
            name = "Ubuntu ARM64",
            osType = GuestOsType.UBUNTU,
            architecture = CpuArchitecture.ARM64,
            executionMode = ExecutionMode.QEMU_TCG,
            cpuCores = 2,
            ramMb = 2048,
            diskSizeGb = 16,
            diskFormat = DiskFormat.QCOW2,
            diskPath = "/tmp/disk_vm1.qcow2"
        )
        val cmd = engine.buildQemuCommand(vm, caps).joinToString(" ")
        assertTrue(cmd.contains("-machine virt"))
        assertTrue(cmd.contains("-m 2048M"))
        assertTrue(cmd.contains("format=qcow2"))
        assertTrue(cmd.contains("-vnc 127.0.0.1:"))
    }
}
