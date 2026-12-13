package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.model.BinaryInspectionResult
import com.example.model.FileNode
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.WorkstationCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun FileManagerScreen(
    currentDir: String,
    nodes: List<FileNode>,
    sharedFolderUri: String,
    inspectedBinary: BinaryInspectionResult?,
    onNavigateDir: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateOrUpdateFile: (String, String) -> Unit,
    onDeleteNode: (FileNode) -> Unit,
    onReadFileText: suspend (String) -> String,
    onImportFile: (Uri) -> Unit,
    onExportFile: (String, Uri) -> Unit,
    onConfigureSharedDir: (Uri) -> Unit,
    onInspectBinary: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var editingNode by remember { mutableStateOf<FileNode?>(null) }
    var editingContent by remember { mutableStateOf("") }
    var pendingExportPath by remember { mutableStateOf<String?>(null) }
    var showBinaryModal by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onImportFile)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val path = pendingExportPath
        if (uri != null && path != null) onExportFile(path, uri)
        pendingExportPath = null
    }
    val sharedDirLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(onConfigureSharedDir)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 920.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(title = s.fileManagerTitle, icon = Icons.Default.Folder)
            }

            item {
                WorkstationCard(accentBorder = true) {
                    Text("${s.currentPath}:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = currentDir,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CyanAccent
                    )
                    if (sharedFolderUri.isNotBlank()) {
                        Text(
                            text = "${s.sharedDirLabel}: $sharedFolderUri",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = onNavigateUp) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.parentFolder)
                        }
                        Button(
                            onClick = { importLauncher.launch(arrayOf("*/*")) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBlack)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.importFromAndroid)
                        }
                        OutlinedButton(onClick = { sharedDirLauncher.launch(null) }) {
                            Icon(Icons.Default.FolderShared, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.configureSharedDir)
                        }
                        OutlinedButton(onClick = { showNewFolderDialog = true }) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.newFolder)
                        }
                        OutlinedButton(onClick = { showNewFileDialog = true }) {
                            Icon(Icons.Default.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.newFile)
                        }
                    }
                }
            }

            if (nodes.isEmpty()) {
                item {
                    WorkstationCard {
                        Text(s.emptyDirectory, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }

            items(nodes, key = { it.path }) { node ->
                WorkstationCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (node.isDirectory) {
                                    onNavigateDir(node.path)
                                } else {
                                    scope.launch {
                                        editingContent = onReadFileText(node.path)
                                        editingNode = node
                                    }
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (node.isDirectory) Icons.Default.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                            contentDescription = null,
                            tint = if (node.isDirectory) CyanAccent else TextSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(node.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (node.isDirectory) {
                                    "${node.permissions} • ${node.sizeBytes} items"
                                } else {
                                    "${node.permissions} • ${node.sizeBytes} bytes"
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }

                        if (!node.isDirectory) {
                            IconButton(
                                onClick = {
                                    onInspectBinary(node.path)
                                    showBinaryModal = true
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Search, contentDescription = s.inspectHeader, tint = CyanAccent)
                            }
                            IconButton(
                                onClick = {
                                    pendingExportPath = node.path
                                    exportLauncher.launch(node.name)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = s.exportToAndroid, tint = TextSecondary)
                            }
                        }

                        IconButton(
                            onClick = { onDeleteNode(node) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = s.deleteFile, tint = CrimsonError)
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(s.newFolder) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.newFolder) }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = { onCreateFolder(name); showNewFolderDialog = false }) { Text(s.create) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text(s.cancel) }
            }
        )
    }

    if (showNewFileDialog) {
        var name by remember { mutableStateOf("notes.txt") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text(s.newFile) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.fileNameHint) }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text(s.viewEditFile) }, minLines = 4)
                }
            },
            confirmButton = {
                Button(onClick = { onCreateOrUpdateFile(name, body); showNewFileDialog = false }) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text(s.cancel) }
            }
        )
    }

    editingNode?.let { node ->
        AlertDialog(
            onDismissRequest = { editingNode = null },
            title = { Text(node.name) },
            text = {
                OutlinedTextField(
                    value = editingContent,
                    onValueChange = { editingContent = it },
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                )
            },
            confirmButton = {
                Button(onClick = {
                    onCreateOrUpdateFile(node.name, editingContent)
                    editingNode = null
                }) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { editingNode = null }) { Text(s.close) }
            }
        )
    }

    if (showBinaryModal && inspectedBinary != null) {
        AlertDialog(
            onDismissRequest = { showBinaryModal = false },
            title = { Text(inspectedBinary.fileName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeyValueRow("Type", inspectedBinary.detectedType, CyanAccent)
                    KeyValueRow("Arch", inspectedBinary.architectureHint)
                    inspectedBinary.details.forEach { (k, v) -> KeyValueRow(k, v) }
                    Surface(color = CharcoalElevated, shape = MaterialTheme.shapes.small) {
                        Text(
                            inspectedBinary.hexPreview,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBinaryModal = false }) { Text(s.close) }
            }
        )
    }
}
