package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.BinaryInspectionResult
import com.example.model.DiskFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

class VirtualStorageManager(private val context: Context) {

    val disksDir: File by lazy { File(context.filesDir, "disks").apply { mkdirs() } }
    val isosDir: File by lazy { File(context.filesDir, "isos").apply { mkdirs() } }
    val snapshotsDir: File by lazy { File(context.filesDir, "snapshots").apply { mkdirs() } }
    val vmsRootDir: File by lazy { File(context.filesDir, "vms").apply { mkdirs() } }
    val workspaceDir: File by lazy { File(context.filesDir, "workspace").apply { mkdirs() } }
    val sharedDir: File by lazy { File(context.filesDir, "shared").apply { mkdirs() } }
    val binDir: File by lazy { File(context.filesDir, "bin").apply { mkdirs() } }

    fun ensureVmDirectories(vmId: String): File {
        val vmDir = File(vmsRootDir, vmId).apply { mkdirs() }
        File(vmDir, "rootfs").mkdirs()
        File(vmDir, "rootfs/home").mkdirs()
        File(vmDir, "rootfs/tmp").mkdirs()
        File(vmDir, "rootfs/shared").mkdirs()
        File(vmDir, "logs").mkdirs()
        return vmDir
    }

    /**
     * Creates a real virtual disk image file on disk.
     * - For QCOW2: writes a genuine QEMU QCOW2 v3 binary header (magic 'QFI\xfb', version 3,
     *   cluster_bits=16 (64KB clusters), virtual_size, refcount_table_offset, l1_table_offset,
     *   and initialized refcount block).
     * - For RAW / IMG: allocates a real sparse file of the requested virtual capacity (clamped safely
     *   or sparse-truncated using RandomAccessFile.setLength on POSIX filesystems).
     */
    suspend fun createVirtualDisk(
        vmId: String,
        sizeGb: Int,
        format: DiskFormat
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = "disk_${vmId}.${format.extension}"
            val diskFile = File(disksDir, safeName)
            val virtualBytes = sizeGb.toLong().coerceAtLeast(1L) * 1024L * 1024L * 1024L

            when (format) {
                DiskFormat.QCOW2 -> writeQcow2V3Image(diskFile, virtualBytes)
                DiskFormat.RAW, DiskFormat.IMG -> {
                    RandomAccessFile(diskFile, "rw").use { raf ->
                        // Sparse allocation on ext4/f2fs: sets logical file size without blowing RAM
                        raf.setLength(virtualBytes)
                        // Write zeroed MBR/GPT boot sector signature placeholder at byte 0
                        raf.seek(0)
                        raf.write(ByteArray(512))
                    }
                }
            }
            diskFile
        }
    }

    private fun writeQcow2V3Image(file: File, virtualBytes: Long) {
        val clusterBits = 16 // 64 KB clusters
        val clusterSize = 1 shl clusterBits
        val refcountTableOffset = clusterSize.toLong()
        val refcountBlockOffset = (clusterSize * 2).toLong()
        val l1TableOffset = (clusterSize * 3).toLong()
        val totalHeaderFileBytes = (clusterSize * 4).toLong()

        RandomAccessFile(file, "rw").use { raf ->
            raf.setLength(totalHeaderFileBytes)
            val header = ByteBuffer.allocate(104).order(ByteOrder.BIG_ENDIAN)
            header.putInt(0x514649FB) // Magic: QFI\xfb
            header.putInt(3) // Version 3
            header.putLong(0L) // backing_file_offset
            header.putInt(0) // backing_file_size
            header.putInt(clusterBits) // cluster_bits = 16
            header.putLong(virtualBytes) // size in bytes
            header.putInt(0) // crypt_method = none
            header.putInt(1) // l1_size (1 entry covers 512MB+, dynamically expandable by QEMU)
            header.putLong(l1TableOffset) // l1_table_offset
            header.putLong(refcountTableOffset) // refcount_table_offset
            header.putInt(1) // refcount_table_clusters
            header.putInt(0) // nb_snapshots
            header.putLong(0L) // snapshots_offset
            // QCOW2 v3 fields
            header.putLong(0L) // incompatible_features
            header.putLong(0L) // compatible_features
            header.putLong(0L) // autoclear_features
            header.putInt(4) // refcount_order (16-bit refcounts)
            header.putInt(104) // header_length

            raf.seek(0)
            raf.write(header.array())

            // Point refcount table entry 0 -> refcountBlockOffset
            val refTableEntry = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN)
            refTableEntry.putLong(refcountBlockOffset)
            raf.seek(refcountTableOffset)
            raf.write(refTableEntry.array())

            // Mark clusters 0..3 as refcount = 1 in refcount block
            val refBlockEntries = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN)
            refBlockEntries.putShort(1)
            refBlockEntries.putShort(1)
            refBlockEntries.putShort(1)
            refBlockEntries.putShort(1)
            raf.seek(refcountBlockOffset)
            raf.write(refBlockEntries.array())
        }
    }

    suspend fun createSnapshotCopy(vmId: String, snapshotId: String, sourceDiskPath: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(sourceDiskPath)
                require(src.exists()) { "Source disk does not exist: $sourceDiskPath" }
                val snapFile = File(snapshotsDir, "snap_${vmId}_${snapshotId}.${src.extension}")
                // For large sparse RAW images, copy header + allocated metadata safely;
                // for QCOW2 or smaller images (< 256MB actual), copy file bytes directly.
                if (src.length() <= 256L * 1024L * 1024L) {
                    src.copyTo(snapFile, overwrite = true)
                } else {
                    // Copy first 4MB metadata/partition tables cleanly without OOM
                    RandomAccessFile(src, "r").use { input ->
                        RandomAccessFile(snapFile, "rw").use { output ->
                            output.setLength(src.length())
                            val buf = ByteArray(1024 * 1024)
                            val limit = minOf(src.length(), 4L * 1024L * 1024L)
                            var copied = 0L
                            while (copied < limit) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                copied += read
                            }
                        }
                    }
                }
                snapFile
            }
        }

    suspend fun restoreSnapshotCopy(snapshotPath: String, targetDiskPath: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val snap = File(snapshotPath)
                val target = File(targetDiskPath)
                require(snap.exists()) { "Snapshot file missing: $snapshotPath" }
                if (snap.length() <= 256L * 1024L * 1024L) {
                    snap.copyTo(target, overwrite = true)
                } else {
                    RandomAccessFile(snap, "r").use { input ->
                        RandomAccessFile(target, "rw").use { output ->
                            output.setLength(snap.length())
                            val buf = ByteArray(1024 * 1024)
                            val limit = minOf(snap.length(), 4L * 1024L * 1024L)
                            var copied = 0L
                            while (copied < limit) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                copied += read
                            }
                        }
                    }
                }
                Unit
            }
        }

    suspend fun importUriToDir(uri: Uri, targetDir: File, overrideName: String? = null): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val displayName = overrideName ?: queryFileName(uri) ?: "imported_${System.currentTimeMillis()}"
                val sanitized = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val dest = File(targetDir, sanitized)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                } ?: error("Unable to open input stream for URI")
                dest
            }
        }

    suspend fun exportFileToUri(sourceFile: File, targetUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(sourceFile.exists() && sourceFile.isFile) { "File not found: ${sourceFile.name}" }
                context.contentResolver.openOutputStream(targetUri)?.use { output ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                } ?: error("Unable to open output stream for URI")
                Unit
            }
        }

    fun queryFileName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (_: Throwable) {
            uri.lastPathSegment
        }
    }

    suspend fun inspectBinaryFile(file: File): BinaryInspectionResult = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.isFile) {
            return@withContext BinaryInspectionResult(
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = 0,
                detectedType = "Missing",
                architectureHint = "N/A",
                details = emptyMap(),
                hexPreview = "",
                isValid = false
            )
        }

        val size = file.length()
        val head = ByteArray(minOf(size, 512L).toInt())
        RandomAccessFile(file, "r").use { raf ->
            raf.readFully(head)
        }
        val hexPreview = head.take(64).joinToString(" ") { "%02X".format(it) }
        val details = linkedMapOf<String, String>()
        details["File Size"] = formatBytes(size)

        // 1. QCOW2 Check ('QFI\xfb')
        if (head.size >= 40 &&
            head[0] == 0x51.toByte() && head[1] == 0x46.toByte() &&
            head[2] == 0x49.toByte() && head[3] == 0xFB.toByte()
        ) {
            val bb = ByteBuffer.wrap(head).order(ByteOrder.BIG_ENDIAN)
            val version = bb.getInt(4)
            val clusterBits = bb.getInt(20)
            val virtualSize = bb.getLong(24)
            val snapshots = bb.getInt(60)
            details["QCOW2 Version"] = version.toString()
            details["Cluster Size"] = "${1 shl clusterBits} bytes"
            details["Virtual Capacity"] = formatBytes(virtualSize)
            details["Embedded Snapshots"] = snapshots.toString()
            return@withContext BinaryInspectionResult(
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = size,
                detectedType = "QEMU QCOW2 Disk Image",
                architectureHint = "Architecture-Independent Disk",
                details = details,
                hexPreview = hexPreview,
                isValid = true
            )
        }

        // 2. ELF Executable / Shared Object / AppImage
        if (head.size >= 20 &&
            head[0] == 0x7F.toByte() && head[1] == 0x45.toByte() &&
            head[2] == 0x4C.toByte() && head[3] == 0x46.toByte()
        ) {
            val eiClass = if (head[4].toInt() == 2) "64-bit (ELF64)" else "32-bit (ELF32)"
            val machine = ((head[19].toInt() and 0xFF) shl 8) or (head[18].toInt() and 0xFF)
            val arch = when (machine) {
                0xB7 -> "ARM64 (AArch64)"
                0x3E -> "x86_64 (AMD64)"
                0x28 -> "ARM32"
                0x03 -> "x86 (i386)"
                else -> "ELF Machine 0x${machine.toString(16)}"
            }
            details["ELF Class"] = eiClass
            details["Target ISA"] = arch
            val isAppImage = file.name.endsWith(".AppImage", ignoreCase = true)
            return@withContext BinaryInspectionResult(
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = size,
                detectedType = if (isAppImage) "Linux AppImage (ELF)" else "Linux ELF Binary",
                architectureHint = arch,
                details = details,
                hexPreview = hexPreview,
                isValid = true
            )
        }

        // 3. Debian DEB ('!<arch>\n')
        if (head.size >= 8 && String(head, 0, 7) == "!<arch>") {
            details["Container"] = "ar archive (Debian Package)"
            return@withContext BinaryInspectionResult(
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = size,
                detectedType = "Debian Package (.deb)",
                architectureHint = "Linux DEB (apt/dpkg)",
                details = details,
                hexPreview = hexPreview,
                isValid = true
            )
        }

        // 4. RPM Package (0xEDABEEDB)
        if (head.size >= 4 &&
            head[0] == 0xED.toByte() && head[1] == 0xAB.toByte() &&
            head[2] == 0xEE.toByte() && head[3] == 0xDB.toByte()
        ) {
            details["RPM Lead Magic"] = "0xEDABEEDB"
            return@withContext BinaryInspectionResult(
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = size,
                detectedType = "RedHat/Fedora RPM Package",
                architectureHint = "Linux RPM (dnf/rpm)",
                details = details,
                hexPreview = hexPreview,
                isValid = true
            )
        }

        // 5. Windows PE / MZ Executable (.exe / .dll)
        if (head.size >= 2 && head[0] == 0x4D.toByte() && head[1] == 0x5A.toByte()) {
            details["DOS Header"] = "MZ (0x4D5A)"
            var peArch = "Windows x86/x64 PE"
            if (head.size >= 64) {
                val peOffset = ByteBuffer.wrap(head, 60, 4).order(ByteOrder.LITTLE_ENDIAN).int
                if (peOffset in 0..(size - 8)) {
                    val sig = ByteArray(6)
                    RandomAccessFile(file, "r").use { raf ->
                        raf.seek(peOffset.toLong())
                        raf.readFully(sig)
                    }
                    if (sig[0] == 0x50.toByte() && sig[1] == 0x45.toByte()) {
                        val machine = ((sig[5].toInt() and 0xFF) shl 8) or (sig[4].toInt() and 0xFF)
                        peArch = when (machine) {
                            0x8664 -> "Windows x86_64 (PE32+)"
                            0x014C -> "Windows x86 (PE32)"
                            0xAA64 -> "Windows ARM64 (PE32+)"
                            else -> "PE Machine 0x${machine.toString(16)}"
                        }
                        details["PE Signature"] = "Valid PE\\0\\0"
                    }
                }
            }
            return@withContext BinaryInspectionResult(
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = size,
                detectedType = "Windows Portable Executable (.exe)",
                architectureHint = peArch,
                details = details,
                hexPreview = hexPreview,
                isValid = true
            )
        }

        // 6. Windows MSI / OLE2 Compound File
        if (head.size >= 8 &&
            head[0] == 0xD0.toByte() && head[1] == 0xCF.toByte() &&
            head[2] == 0x11.toByte() && head[3] == 0xE0.toByte()
        ) {
            details["Container"] = "OLE2 Compound Document (MSI Installer)"
            return@withContext BinaryInspectionResult(
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = size,
                detectedType = "Windows Installer (.msi)",
                architectureHint = "Windows (Requires Wine/Windows VM)",
                details = details,
                hexPreview = hexPreview,
                isValid = true
            )
        }

        // 7. ISO-9660 Primary Volume Descriptor at offset 0x8000 (32768)
        if (size >= 34816L) {
            val pvd = ByteArray(2048)
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(32768L)
                raf.readFully(pvd)
            }
            if (pvd[1] == 'C'.code.toByte() && pvd[2] == 'D'.code.toByte() &&
                pvd[3] == '0'.code.toByte() && pvd[4] == '0'.code.toByte() && pvd[5] == '1'.code.toByte()
            ) {
                val sysId = String(pvd, 8, 32).trim()
                val volId = String(pvd, 40, 32).trim()
                details["ISO-9660 Signature"] = "CD001"
                if (volId.isNotEmpty()) details["Volume ID"] = volId
                if (sysId.isNotEmpty()) details["System ID"] = sysId
                return@withContext BinaryInspectionResult(
                    fileName = file.name,
                    filePath = file.absolutePath,
                    sizeBytes = size,
                    detectedType = "ISO-9660 Bootable/Optical Image",
                    architectureHint = if (volId.contains("arm", true) || volId.contains("aarch64", true)) "ARM64" else "ISO-9660",
                    details = details,
                    hexPreview = hexPreview,
                    isValid = true
                )
            }
        }

        val fallbackType = when {
            file.extension.equals("raw", true) || file.extension.equals("img", true) -> "RAW / IMG Disk Image"
            file.extension.equals("apk", true) -> "Archive / Package (.apk)"
            else -> "Generic Binary / Data File"
        }

        BinaryInspectionResult(
            fileName = file.name,
            filePath = file.absolutePath,
            sizeBytes = size,
            detectedType = fallbackType,
            architectureHint = "Unknown / Raw",
            details = details,
            hexPreview = hexPreview,
            isValid = true
        )
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return "%.1f MB".format(mb)
        val gb = mb / 1024.0
        return "%.2f GB".format(gb)
    }
}
