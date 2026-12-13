package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.model.AppLanguage
import com.example.model.CpuArchitecture
import com.example.model.DiskFormat
import com.example.model.GuestOsType
import com.example.model.HardwareCapabilities
import com.example.model.NetworkMode
import com.example.model.PerformanceProfile
import com.example.model.VirtualMachine
import com.example.model.VmSnapshot
import com.example.model.VmStatus
import com.example.ui.components.SectionHeader
import com.example.ui.components.VmStatusBadge
import com.example.ui.components.WorkstationCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldRunning
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun VmManagerScreen(
    language: AppLanguage,
    vms: List<VirtualMachine>,
    snapshots: List<VmSnapshot>,
    capabilities: HardwareCapabilities,
    buildCliPreview: (VirtualMachine) -> String,
    onCreateVm: (
        name: String,
        osType: GuestOsType,
        architecture: CpuArchitecture,
        cpuCores: Int,
        ramMb: Int,
        diskSizeGb: Int,
        diskFormat: DiskFormat,
        resolution: String,
        profile: PerformanceProfile,
        networkMode: NetworkMode,
        kvmRequested: Boolean,
        isoUri: Uri?
    ) -> Unit,
    onAttachIso: (VirtualMachine, Uri) -> Unit,
    onStartVm: (VirtualMachine) -> Unit,
    onPauseVm: (VirtualMachine) -> Unit,
    onResumeVm: (VirtualMachine) -> Unit,
    onRestartVm: (VirtualMachine) -> Unit,
    onStopVm: (VirtualMachine) -> Unit,
    onDeleteVm: (VirtualMachine) -> Unit,
    onCreateSnapshot: (VirtualMachine, String) -> Unit,
    onRestoreSnapshot: (VmSnapshot) -> Unit,
    onDeleteSnapshot: (VmSnapshot) -> Unit,
    onExportConfig: (VirtualMachine, Uri) -> Unit,
    onImportConfig: (Uri) -> Unit,
    onCopyCli: (String) -> Unit
) {
    val s = LocalAppStrings.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var snapshotTargetVm by remember { mutableStateOf<VirtualMachine?>(null) }
    var cliPreviewVm by remember { mutableStateOf<VirtualMachine?>(null) }
    var pendingIsoVm by remember { mutableStateOf<VirtualMachine?>(null) }
    var pendingExportVm by remember { mutableStateOf<VirtualMachine?>(null) }

    val importConfigLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onImportConfig)
    }
    val attachIsoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val vm = pendingIsoVm
        if (uri != null && vm != null) onAttachIso(vm, uri)
        pendingIsoVm = null
    }
    val exportConfigLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val vm = pendingExportVm
        if (uri != null && vm != null) onExportConfig(vm, uri)
        pendingExportVm = null
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 920.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = s.virtualMachinesTitle,
                    icon = Icons.Default.Computer,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { importConfigLauncher.launch(arrayOf("application/json", "*/*")) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.importConfig, maxLines = 1)
                            }
                            Button(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("vm_new_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBlack)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.createVm, maxLines = 1)
                            }
                        }
                    }
                )
            }

            if (vms.isEmpty()) {
                item {
                    WorkstationCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Computer, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(44.dp))
                            Text(s.noVmsYet, style = MaterialTheme.typography.titleLarge)
                            Text(s.createFirstVmHint, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = { showCreateDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBlack)
                            ) {
                                Text(s.createVm)
                            }
                        }
                    }
                }
            }

            items(vms, key = { it.id }) { vm ->
                val vmSnaps = snapshots.filter { it.vmId == vm.id }
                val osLabel = if (language == AppLanguage.ARABIC) vm.osType.displayNameAr else vm.osType.displayNameEn
                val modeLabel = if (language == AppLanguage.ARABIC) vm.executionMode.labelAr else vm.executionMode.labelEn
                val diskFileExists = File(vm.diskPath).exists()

                WorkstationCard(accentBorder = vm.status == VmStatus.RUNNING) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(vm.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("$osLabel • ${vm.architecture.label}", style = MaterialTheme.typography.bodyMedium, color = CyanAccent)
                            Text(modeLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        VmStatusBadge(vm.status)
                    }

                    HorizontalDivider(color = CharcoalElevated)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${s.cpuCoresLabel}: ${vm.cpuCores}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Text("${s.ramMbLabel}: ${vm.ramMb} MB", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Text("${vm.diskSizeGb} GB (${vm.diskFormat.name})", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }

                    Text(
                        text = "${vm.resolution} • VNC:${vm.vncPort} • QMP:${vm.qmpPort} • Disk: ${if (diskFileExists) File(vm.diskPath).name else "missing"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = if (!vm.isoPath.isNullOrBlank()) "${s.isoAttached}: ${File(vm.isoPath).name}" else s.noIsoAttached,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!vm.isoPath.isNullOrBlank()) EmeraldRunning else TextSecondary
                    )

                    // Primary Lifecycle Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (vm.status == VmStatus.STOPPED || vm.status == VmStatus.ERROR) {
                            Button(
                                onClick = { onStartVm(vm) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldRunning, contentColor = ObsidianBlack),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.startVm)
                            }
                        } else {
                            if (vm.status == VmStatus.PAUSED) {
                                Button(
                                    onClick = { onResumeVm(vm) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldRunning, contentColor = ObsidianBlack)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.resumeVm)
                                }
                            } else {
                                OutlinedButton(onClick = { onPauseVm(vm) }) {
                                    Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.pauseVm)
                                }
                            }
                            OutlinedButton(onClick = { onRestartVm(vm) }) {
                                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.restartVm)
                            }
                            Button(
                                onClick = { onStopVm(vm) },
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonError)
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.stopVm)
                            }
                        }

                        OutlinedButton(onClick = {
                            pendingIsoVm = vm
                            attachIsoLauncher.launch(arrayOf("*/*"))
                        }) {
                            Icon(Icons.Default.Album, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.attachIso)
                        }

                        OutlinedButton(onClick = { snapshotTargetVm = vm }) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${s.snapshots} (${vmSnaps.size})")
                        }

                        OutlinedButton(onClick = { cliPreviewVm = vm }) {
                            Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("QEMU")
                        }

                        OutlinedButton(onClick = {
                            pendingExportVm = vm
                            exportConfigLauncher.launch("${vm.name.replace(" ", "_")}.json")
                        }) {
                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.exportConfig)
                        }

                        IconButton(
                            onClick = { onDeleteVm(vm) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = s.deleteVm, tint = CrimsonError)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateVmDialog(
            language = language,
            capabilities = capabilities,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, os, arch, cores, ram, diskGb, fmt, res, prof, net, kvm, iso ->
                onCreateVm(name, os, arch, cores, ram, diskGb, fmt, res, prof, net, kvm, iso)
                showCreateDialog = false
            }
        )
    }

    snapshotTargetVm?.let { vm ->
        val vmSnaps = snapshots.filter { it.vmId == vm.id }
        var snapName by remember { mutableStateOf("snap-${vmSnaps.size + 1}") }
        AlertDialog(
            onDismissRequest = { snapshotTargetVm = null },
            title = { Text("${s.snapshots} — ${vm.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = snapName,
                            onValueChange = { snapName = it },
                            label = { Text(s.snapshotNameHint) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { onCreateSnapshot(vm, snapName) }) {
                            Text(s.saveSnapshot)
                        }
                    }
                    if (vmSnaps.isEmpty()) {
                        Text("No snapshots saved yet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    } else {
                        vmSnaps.forEach { snap ->
                            Surface(color = CharcoalElevated, shape = MaterialTheme.shapes.small) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(snap.name, fontWeight = FontWeight.SemiBold)
                                        Text("${snap.sizeBytes / 1024} KB", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    IconButton(onClick = { onRestoreSnapshot(snap) }) {
                                        Icon(Icons.Default.Restore, contentDescription = s.restoreSnapshot, tint = CyanAccent)
                                    }
                                    IconButton(onClick = { onDeleteSnapshot(snap) }) {
                                        Icon(Icons.Default.Delete, contentDescription = s.deleteSnapshot, tint = CrimsonError)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { snapshotTargetVm = null }) { Text(s.close) }
            }
        )
    }

    cliPreviewVm?.let { vm ->
        val cli = buildCliPreview(vm)
        AlertDialog(
            onDismissRequest = { cliPreviewVm = null },
            title = { Text(s.qemuCommandPreview) },
            text = {
                Surface(color = ObsidianBlack, shape = MaterialTheme.shapes.small) {
                    Text(
                        text = cli,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CyanAccent,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { onCopyCli(cli) }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.copy)
                }
            },
            dismissButton = {
                TextButton(onClick = { cliPreviewVm = null }) { Text(s.close) }
            }
        )
    }
}

@Composable
private fun CreateVmDialog(
    language: AppLanguage,
    capabilities: HardwareCapabilities,
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        osType: GuestOsType,
        architecture: CpuArchitecture,
        cpuCores: Int,
        ramMb: Int,
        diskSizeGb: Int,
        diskFormat: DiskFormat,
        resolution: String,
        profile: PerformanceProfile,
        networkMode: NetworkMode,
        kvmRequested: Boolean,
        isoUri: Uri?
    ) -> Unit
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf("Ubuntu ARM64") }
    var osType by remember { mutableStateOf(GuestOsType.UBUNTU) }
    var arch by remember { mutableStateOf(CpuArchitecture.ARM64) }
    var cpuCores by remember { mutableFloatStateOf(2f.coerceAtMost(capabilities.cpuCores.toFloat())) }
    var ramMb by remember { mutableFloatStateOf(1024f) }
    var diskGb by remember { mutableFloatStateOf(8f) }
    var diskFormat by remember { mutableStateOf(DiskFormat.QCOW2) }
    var resolution by remember { mutableStateOf("1280x720") }
    var profile by remember { mutableStateOf(PerformanceProfile.BALANCED) }
    var networkMode by remember { mutableStateOf(NetworkMode.USER_NAT) }
    var kvmRequested by remember { mutableStateOf(capabilities.kvmAccessible) }
    var pickedIsoUri by remember { mutableStateOf<Uri?>(null) }

    val isoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pickedIsoUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.createVm) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.vmName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(s.operatingSystem, style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GuestOsType.entries.forEach { os ->
                        FilterChip(
                            selected = osType == os,
                            onClick = {
                                osType = os
                                arch = os.defaultArch
                                name = if (language == AppLanguage.ARABIC) os.displayNameAr else os.displayNameEn
                            },
                            label = { Text(if (language == AppLanguage.ARABIC) os.displayNameAr else os.displayNameEn) }
                        )
                    }
                }

                Text(s.architecture, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CpuArchitecture.entries.forEach { item ->
                        FilterChip(
                            selected = arch == item,
                            onClick = { arch = item },
                            label = { Text(item.label) }
                        )
                    }
                }

                val maxCores = capabilities.cpuCores.coerceAtLeast(2).toFloat()
                Text("${s.cpuCoresLabel}: ${cpuCores.toInt()}")
                Slider(
                    value = cpuCores,
                    onValueChange = { cpuCores = it },
                    valueRange = 1f..maxCores,
                    steps = (maxCores.toInt() - 2).coerceAtLeast(0)
                )

                val maxRam = (capabilities.totalRamMb - 512L).coerceAtLeast(1024L).coerceAtMost(8192L).toFloat()
                Text("${s.ramMbLabel}: ${ramMb.toInt()} MB")
                Slider(
                    value = ramMb,
                    onValueChange = { ramMb = it },
                    valueRange = 512f..maxRam
                )

                Text("${s.diskSizeGbLabel}: ${diskGb.toInt()} GB")
                Slider(
                    value = diskGb,
                    onValueChange = { diskGb = it },
                    valueRange = 2f..64f
                )

                Text(s.diskFormatLabel, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiskFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = diskFormat == fmt,
                            onClick = { diskFormat = fmt },
                            label = { Text(fmt.name) }
                        )
                    }
                }

                Text(s.displayResolution, style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("1024x768", "1280x720", "1600x900", "1920x1080").forEach { res ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = { resolution = res },
                            label = { Text(res) }
                        )
                    }
                }

                Text(s.performanceProfile, style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PerformanceProfile.entries.forEach { p ->
                        FilterChip(
                            selected = profile == p,
                            onClick = { profile = p },
                            label = { Text(if (language == AppLanguage.ARABIC) p.labelAr else p.labelEn) }
                        )
                    }
                }

                Text(s.networkMode, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NetworkMode.entries.forEach { m ->
                        FilterChip(
                            selected = networkMode == m,
                            onClick = { networkMode = m },
                            label = { Text(if (language == AppLanguage.ARABIC) m.labelAr else m.labelEn) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.kvmStatus, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (capabilities.kvmAccessible) s.kvmReady else s.kvmUnavailable,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (capabilities.kvmAccessible) EmeraldRunning else AmberWarning
                        )
                    }
                    Switch(
                        checked = kvmRequested,
                        onCheckedChange = { kvmRequested = it },
                        enabled = capabilities.kvmAccessible
                    )
                }

                OutlinedButton(
                    onClick = { isoPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Album, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (pickedIsoUri != null) "ISO Selected" else s.importIsoOrDisk)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        name, osType, arch, cpuCores.toInt(), ramMb.toInt(),
                        diskGb.toInt(), diskFormat, resolution, profile, networkMode,
                        kvmRequested, pickedIsoUri
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBlack)
            ) {
                Text(s.create)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
