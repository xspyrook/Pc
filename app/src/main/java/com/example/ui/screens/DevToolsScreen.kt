package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.LocalAppStrings
import com.example.model.BinaryInspectionResult
import com.example.model.HardwareCapabilities
import com.example.model.LogSeverity
import com.example.model.SystemMetrics
import com.example.model.VmLogEntry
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun DevToolsScreen(
    capabilities: HardwareCapabilities,
    metrics: SystemMetrics,
    workspaceFiles: List<File>,
    editorFileName: String,
    editorContent: String,
    editorOutput: String,
    isRunningCode: Boolean,
    logs: List<VmLogEntry>,
    inspectedBinary: BinaryInspectionResult?,
    onSelectWorkspaceFile: (File) -> Unit,
    onUpdateFileName: (String) -> Unit,
    onUpdateContent: (String) -> Unit,
    onSaveCode: () -> Unit,
    onRunCode: () -> Unit,
    onClearLogs: () -> Unit,
    onExportLogs: (Uri) -> Unit,
    onInspectUri: (Uri) -> Unit
) {
    val s = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val exportLogsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let(onExportLogs)
    }
    val inspectFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onInspectUri)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(s.tabCodeEditor, maxLines = 1) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(s.tabMonitor, maxLines = 1) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(s.tabLogsAndInspector, maxLines = 1) })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            WorkstationCard {
                                SectionHeader(title = s.toolchainDetection, icon = Icons.Default.Code)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val tools = listOf("sh", "toybox", "python3", "node", "clang", "gcc", "java", "git")
                                    tools.forEach { t ->
                                        val found = capabilities.availableTools.containsKey(t)
                                        StatusPill(
                                            text = if (found) "$t ✓" else "$t ✗",
                                            color = if (found) EmeraldRunning else TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            WorkstationCard(accentBorder = true) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    workspaceFiles.forEach { file ->
                                        FilterChip(
                                            selected = editorFileName == file.name,
                                            onClick = { onSelectWorkspaceFile(file) },
                                            label = { Text(file.name, fontFamily = JetBrainsMonoFontFamily) }
                                        )
                                    }
                                }

                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    OutlinedTextField(
                                        value = editorFileName,
                                        onValueChange = onUpdateFileName,
                                        label = { Text(s.fileNameHint) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = editorContent,
                                        onValueChange = onUpdateContent,
                                        minLines = 8,
                                        maxLines = 14,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = onSaveCode, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(s.saveFile)
                                    }
                                    Button(
                                        onClick = onRunCode,
                                        enabled = !isRunningCode,
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldRunning, contentColor = ObsidianBlack),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(s.runCode)
                                    }
                                }

                                if (isRunningCode) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = CyanAccent)
                                }

                                if (editorOutput.isNotEmpty()) {
                                    Text(s.executionOutput, style = MaterialTheme.typography.labelLarge, color = CyanAccent)
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Surface(color = ObsidianBlack, shape = MaterialTheme.shapes.small) {
                                            Text(
                                                text = editorOutput,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 12.sp,
                                                color = EmeraldRunning,
                                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            WorkstationCard(accentBorder = true) {
                                KeyValueRow(s.cpuUsage, "%.1f %%".format(metrics.cpuUsagePercent), CyanAccent)
                                LinearProgressIndicator(
                                    progress = { (metrics.cpuUsagePercent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                    color = CyanAccent,
                                    trackColor = CharcoalElevated
                                )
                                KeyValueRow(s.ramUsage, "${metrics.usedRamMb} / ${metrics.totalRamMb} MB")
                                val ramRatio = if (metrics.totalRamMb > 0) (metrics.usedRamMb.toFloat() / metrics.totalRamMb).coerceIn(0f, 1f) else 0f
                                LinearProgressIndicator(
                                    progress = { ramRatio },
                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                    color = EmeraldRunning,
                                    trackColor = CharcoalElevated
                                )
                                KeyValueRow(s.networkIo, "RX ${metrics.rxBytesPerSec} B/s • TX ${metrics.txBytesPerSec} B/s")
                            }
                        }

                        item {
                            Text("${s.activeProcesses} (${metrics.activeProcesses.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        items(metrics.activeProcesses) { proc ->
                            Surface(color = CharcoalElevated, shape = MaterialTheme.shapes.small) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(proc.pid, fontFamily = JetBrainsMonoFontFamily, color = CyanAccent, fontSize = 12.sp)
                                    Text(proc.name, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                                    Text("${proc.state} • ${proc.memoryKb} KB", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = TextSecondary)
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            WorkstationCard(accentBorder = true) {
                                SectionHeader(title = s.binaryInspectorTitle, icon = Icons.Default.Search)
                                Button(
                                    onClick = { inspectFileLauncher.launch(arrayOf("*/*")) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBlack)
                                ) {
                                    Text(s.pickFileToInspect)
                                }
                                inspectedBinary?.let { res ->
                                    KeyValueRow("File", res.fileName)
                                    KeyValueRow("Detected", res.detectedType, CyanAccent)
                                    KeyValueRow("Arch", res.architectureHint)
                                    res.details.forEach { (k, v) -> KeyValueRow(k, v) }
                                    Surface(color = ObsidianBlack, shape = MaterialTheme.shapes.small) {
                                        Text(
                                            res.hexPreview,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            color = TextSecondary,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(s.logsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { exportLogsLauncher.launch("pc_emulator_logs.txt") }) {
                                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.exportLogs)
                                    }
                                    OutlinedButton(onClick = onClearLogs) {
                                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.clearLogs)
                                    }
                                }
                            }
                        }

                        items(logs, key = { it.id }) { log ->
                            val color = when (log.severity) {
                                LogSeverity.ERROR -> CrimsonError
                                LogSeverity.WARN -> AmberWarning
                                LogSeverity.QMP -> CyanAccent
                                LogSeverity.INFO -> TextPrimary
                            }
                            Surface(color = ObsidianBlack, shape = MaterialTheme.shapes.small) {
                                Text(
                                    text = "[${log.severity}] [${log.vmId}/${log.source}] ${log.message}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = color,
                                    modifier = Modifier.fillMaxWidth().padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
