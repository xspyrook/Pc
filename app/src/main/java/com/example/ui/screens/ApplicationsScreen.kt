package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.model.BinaryInspectionResult
import com.example.model.DesktopAppType
import com.example.model.HardwareCapabilities
import com.example.model.InstalledPackageItem
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.WorkstationCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldRunning
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextSecondary

@Composable
fun ApplicationsScreen(
    capabilities: HardwareCapabilities,
    packages: List<InstalledPackageItem>,
    inspectedBinary: BinaryInspectionResult?,
    onImportPackage: (Uri) -> Unit,
    onDeletePackage: (String) -> Unit,
    onInspectPath: (String) -> Unit,
    onLaunchDesktopApp: (DesktopAppType) -> Unit
) {
    val s = LocalAppStrings.current
    val packagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onImportPackage)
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
                    title = s.applicationsTitle,
                    icon = Icons.Default.Apps,
                    trailing = {
                        Button(
                            onClick = { packagePicker.launch(arrayOf("*/*")) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBlack),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.importPackage)
                        }
                    }
                )
            }

            // Built-in Desktop Workstation Applications
            item {
                WorkstationCard(accentBorder = true) {
                    Text(s.supportedFormatsHint, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onLaunchDesktopApp(DesktopAppType.TERMINAL) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.navTerminal, maxLines = 1)
                        }
                        OutlinedButton(onClick = { onLaunchDesktopApp(DesktopAppType.FILE_MANAGER) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.navFiles, maxLines = 1)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onLaunchDesktopApp(DesktopAppType.CODE_EDITOR) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.tabCodeEditor, maxLines = 1)
                        }
                        OutlinedButton(onClick = { onLaunchDesktopApp(DesktopAppType.SYSTEM_MONITOR) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.MonitorHeart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.tabMonitor, maxLines = 1)
                        }
                    }
                }
            }

            // Wine & Toolchain Status Card
            item {
                WorkstationCard {
                    SectionHeader(title = s.wineStatusTitle, icon = Icons.Default.Info)
                    StatusPill(
                        text = if (capabilities.qemuX8664Path != null) "QEMU x86_64 Ready for Guest OS" else "Wine / x86_64 Requires QEMU + Rootfs",
                        color = if (capabilities.qemuX8664Path != null) EmeraldRunning else AmberWarning
                    )
                    Text(s.wineStatusDetail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }

            // Last Inspected Package Details
            inspectedBinary?.let { res ->
                item {
                    WorkstationCard(accentBorder = true) {
                        SectionHeader(title = res.fileName, icon = Icons.Default.DesktopWindows)
                        KeyValueRow("Format", res.detectedType, CyanAccent)
                        KeyValueRow(s.architecture, res.architectureHint)
                        res.details.forEach { (k, v) -> KeyValueRow(k, v) }
                        Surface(color = CharcoalElevated, shape = MaterialTheme.shapes.small) {
                            Text(
                                text = res.hexPreview,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            if (packages.isEmpty()) {
                item {
                    WorkstationCard {
                        Text(s.noPackagesYet, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }

            items(packages, key = { it.id }) { pkg ->
                WorkstationCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pkg.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("${pkg.format} • ${pkg.architecture}", style = MaterialTheme.typography.bodyMedium, color = CyanAccent)
                            Text("${pkg.sizeBytes / 1024} KB • ${pkg.status}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        OutlinedButton(onClick = { onInspectPath(pkg.filePath) }) {
                            Text(s.inspectBinary)
                        }
                        IconButton(onClick = { onDeletePackage(pkg.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = s.deleteFile, tint = CrimsonError)
                        }
                    }
                }
            }
        }
    }
}
