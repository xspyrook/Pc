package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.i18n.LocalAppStrings
import com.example.model.AppLanguage
import com.example.model.HardwareCapabilities
import com.example.model.SystemMetrics
import com.example.model.VirtualMachine
import com.example.model.VmStatus
import com.example.ui.Routes
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VmStatusBadge
import com.example.ui.components.WorkstationCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldRunning
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    language: AppLanguage,
    capabilities: HardwareCapabilities,
    metrics: SystemMetrics,
    vms: List<VirtualMachine>,
    onNavigate: (String) -> Unit,
    onStartVm: (VirtualMachine) -> Unit,
    onStopVm: (VirtualMachine) -> Unit
) {
    val s = LocalAppStrings.current
    val activeVms = vms.filter { it.status == VmStatus.RUNNING || it.status == VmStatus.PAUSED }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 920.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Workstation Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(MaterialTheme.shapes.large)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_vm_hero_1797182032179),
                        contentDescription = s.workstationOverview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        ObsidianBlack.copy(alpha = 0.25f),
                                        ObsidianBlack.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            text = if (activeVms.isNotEmpty()) {
                                "${s.activeVmBanner}: ${activeVms.first().name}"
                            } else {
                                s.noActiveVm
                            },
                            color = if (activeVms.isNotEmpty()) EmeraldRunning else CyanAccent
                        )
                        Text(
                            text = s.appTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${capabilities.deviceModel} • ${capabilities.hostAbi} • ${capabilities.cpuCores} Cores",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Quick Action Buttons
            item {
                WorkstationCard(accentBorder = true) {
                    SectionHeader(title = s.quickActions, icon = Icons.Default.DesktopWindows)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onNavigate(Routes.VMS) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("home_create_vm_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBlack)
                        ) {
                            Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.createVmAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onNavigate(Routes.DESKTOP) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("home_open_desktop_btn")
                        ) {
                            Icon(Icons.Default.DesktopWindows, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.openDesktopAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onNavigate(Routes.TERMINAL) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("home_open_terminal_btn")
                        ) {
                            Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.openTerminalAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onNavigate(Routes.FILES) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("home_open_files_btn")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.navFiles, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Real Hardware & Virtualization Probe Card
            item {
                WorkstationCard {
                    SectionHeader(title = s.hardwareCapabilities, icon = Icons.Default.Memory)

                    val ramRatio = if (metrics.totalRamMb > 0) {
                        (metrics.usedRamMb.toFloat() / metrics.totalRamMb.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.ramUsage, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Text(
                                "${metrics.usedRamMb} / ${capabilities.totalRamMb} MB",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CyanAccent
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ramRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = CyanAccent,
                            trackColor = CharcoalElevated
                        )
                    }

                    KeyValueRow(s.hostAbi, capabilities.supportedAbis.joinToString(", "))
                    KeyValueRow(s.cpuCores, "${capabilities.cpuCores} (${capabilities.cpuModel})")
                    KeyValueRow(s.storageFree, "%.2f GB".format(capabilities.internalFreeGb))
                    KeyValueRow(
                        s.kvmStatus,
                        if (capabilities.kvmAccessible) s.kvmReady else s.kvmUnavailable,
                        valueColor = if (capabilities.kvmAccessible) EmeraldRunning else AmberWarning
                    )
                    KeyValueRow(
                        s.qemuAarch64,
                        capabilities.qemuAarch64Path ?: s.binaryNotBundled,
                        valueColor = if (capabilities.qemuAarch64Path != null) EmeraldRunning else TextSecondary
                    )
                    KeyValueRow(
                        s.qemuX8664,
                        capabilities.qemuX8664Path ?: s.binaryNotBundled,
                        valueColor = if (capabilities.qemuX8664Path != null) EmeraldRunning else TextSecondary
                    )

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = CharcoalElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                tint = CyanAccent,
                                modifier = Modifier.size(16.dp).padding(top = 2.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = s.capabilityHonestyNotice,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Recent / Configured VMs
            if (vms.isNotEmpty()) {
                item {
                    SectionHeader(title = s.virtualMachinesTitle, icon = Icons.Default.Computer)
                }
                items(vms.take(4), key = { it.id }) { vm ->
                    WorkstationCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = vm.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${if (language == AppLanguage.ARABIC) vm.osType.displayNameAr else vm.osType.displayNameEn} • ${vm.architecture.label} • ${vm.ramMb} MB",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            VmStatusBadge(vm.status)
                            Spacer(Modifier.width(6.dp))
                            if (vm.status == VmStatus.RUNNING) {
                                IconButton(
                                    onClick = { onStopVm(vm) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = s.stopVm, tint = CrimsonError)
                                }
                            } else {
                                IconButton(
                                    onClick = { onStartVm(vm) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = s.startVm, tint = EmeraldRunning)
                                }
                            }
                        }
                    }
                }
            }

            // 8 Modules Grid
            item {
                SectionHeader(title = s.appTitle, icon = Icons.Default.Apps)
                Spacer(Modifier.height(8.dp))
                val modules = listOf(
                    Triple(Routes.VMS, s.navVms, Icons.Default.Computer),
                    Triple(Routes.DESKTOP, s.navDesktop, Icons.Default.DesktopWindows),
                    Triple(Routes.APPS, s.navApps, Icons.Default.Apps),
                    Triple(Routes.FILES, s.navFiles, Icons.Default.FolderOpen),
                    Triple(Routes.TERMINAL, s.navTerminal, Icons.Default.Terminal),
                    Triple(Routes.DEVTOOLS, s.navDevTools, Icons.Default.Code),
                    Triple(Routes.SETTINGS, s.navSettings, Icons.Default.Settings)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    modules.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { (route, label, icon) ->
                                ModuleNavTile(
                                    label = label,
                                    icon = icon,
                                    onClick = { onNavigate(route) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleNavTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
        shape = MaterialTheme.shapes.medium,
        color = CharcoalElevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, CharcoalBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = CyanAccent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
