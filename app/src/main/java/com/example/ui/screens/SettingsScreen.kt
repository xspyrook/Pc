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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.EmulatorSettings
import com.example.i18n.LocalAppStrings
import com.example.model.AppLanguage
import com.example.model.HardwareCapabilities
import com.example.model.NetworkMode
import com.example.model.PerformanceProfile
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.WorkstationCard
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: EmulatorSettings,
    capabilities: HardwareCapabilities,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetPureBlack: (Boolean) -> Unit,
    onSetProfile: (PerformanceProfile) -> Unit,
    onSetNetworkMode: (NetworkMode) -> Unit,
    onImportQemuBinary: (Uri) -> Unit,
    onSaveVncEndpoint: (String, Int) -> Unit,
    onConfigureSharedDir: (Uri) -> Unit,
    onRefreshCapabilities: () -> Unit
) {
    val s = LocalAppStrings.current
    var vncHost by remember(settings.defaultVncHost) { mutableStateOf(settings.defaultVncHost) }
    var vncPort by remember(settings.defaultVncPort) { mutableStateOf(settings.defaultVncPort.toString()) }

    val binaryPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onImportQemuBinary)
    }
    val sharedDirPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(onConfigureSharedDir)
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
                SectionHeader(title = s.settingsTitle, icon = Icons.Default.Build)
            }

            // Language & RTL
            item {
                WorkstationCard(accentBorder = true) {
                    SectionHeader(title = s.languageSection, icon = Icons.Default.Language)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = settings.language == AppLanguage.ARABIC,
                            onClick = { onSetLanguage(AppLanguage.ARABIC) },
                            label = { Text(s.arabicRtl) }
                        )
                        FilterChip(
                            selected = settings.language == AppLanguage.ENGLISH,
                            onClick = { onSetLanguage(AppLanguage.ENGLISH) },
                            label = { Text(s.englishLtr) }
                        )
                    }
                }
            }

            // Display & Theme
            item {
                WorkstationCard {
                    SectionHeader(title = s.appearanceSection, icon = Icons.Default.Palette)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.pureBlackTheme, style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = settings.pureBlackTheme, onCheckedChange = onSetPureBlack)
                    }
                }
            }

            // Performance & Network Profile
            item {
                WorkstationCard {
                    SectionHeader(title = s.performanceProfile, icon = Icons.Default.Speed)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PerformanceProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = settings.defaultProfile == profile,
                                onClick = { onSetProfile(profile) },
                                label = {
                                    Text(if (settings.language == AppLanguage.ARABIC) profile.labelAr else profile.labelEn)
                                }
                            )
                        }
                    }
                    Text(s.networkMode, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NetworkMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.defaultNetworkMode == mode,
                                onClick = { onSetNetworkMode(mode) },
                                label = {
                                    Text(if (settings.language == AppLanguage.ARABIC) mode.labelAr else mode.labelEn)
                                }
                            )
                        }
                    }
                }
            }

            // QEMU & VNC Backend
            item {
                WorkstationCard {
                    SectionHeader(title = s.engineSection, icon = Icons.Default.Build)
                    KeyValueRow(s.qemuBinaryPath, settings.customQemuPath.ifBlank { capabilities.qemuAarch64Path ?: s.binaryNotBundled })
                    KeyValueRow("JNI Bridge", if (capabilities.nativeJniLoaded) "Loaded" else "POSIX Os Fallback")

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { binaryPicker.launch(arrayOf("*/*")) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBlack)
                        ) {
                            Text(s.importQemuBinary)
                        }
                        OutlinedButton(onClick = onRefreshCapabilities) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.resetToolchain)
                        }
                    }

                    Text(s.vncEndpointTitle, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = vncHost,
                            onValueChange = { vncHost = it },
                            label = { Text(s.vncHost) },
                            singleLine = true,
                            modifier = Modifier.weight(0.6f)
                        )
                        OutlinedTextField(
                            value = vncPort,
                            onValueChange = { vncPort = it },
                            label = { Text(s.vncPort) },
                            singleLine = true,
                            modifier = Modifier.weight(0.4f)
                        )
                    }
                    Button(
                        onClick = {
                            onSaveVncEndpoint(vncHost, vncPort.toIntOrNull() ?: 5901)
                        }
                    ) {
                        Text(s.saveSettings)
                    }
                }
            }

            // Shared SAF Folder
            item {
                WorkstationCard {
                    SectionHeader(title = s.sharedDirLabel, icon = Icons.Default.FolderShared)
                    Text(
                        settings.sharedFolderUri.ifBlank { s.diagnosticsNote },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedButton(onClick = { sharedDirPicker.launch(null) }) {
                        Text(s.configureSharedDir)
                    }
                }
            }
        }
    }
}
