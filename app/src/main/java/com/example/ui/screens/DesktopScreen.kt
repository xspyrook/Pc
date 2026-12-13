package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.engine.VncConnectionState
import com.example.i18n.LocalAppStrings
import com.example.model.AppLanguage
import com.example.model.DesktopAppType
import com.example.model.DesktopWindowState
import com.example.model.FileNode
import com.example.model.SystemMetrics
import com.example.ui.TerminalLine
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldRunning
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun DesktopScreen(
    language: AppLanguage,
    windows: List<DesktopWindowState>,
    terminalLines: List<TerminalLine>,
    fileNodes: List<FileNode>,
    metrics: SystemMetrics,
    editorFileName: String,
    editorContent: String,
    editorOutput: String,
    vncState: VncConnectionState,
    vncBitmap: Bitmap?,
    vncHost: String,
    vncPort: Int,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onOpenWindow: (DesktopAppType) -> Unit,
    onFocusWindow: (String) -> Unit,
    onMinimizeWindow: (String) -> Unit,
    onMaximizeWindow: (String) -> Unit,
    onCloseWindow: (String) -> Unit,
    onCloseAllWindows: () -> Unit,
    onMoveWindow: (String, Float, Float) -> Unit,
    onResizeWindow: (String, Float, Float) -> Unit,
    onExecuteTerminalCommand: (String) -> Unit,
    onNavigateDir: (String) -> Unit,
    onSaveAndRunCode: () -> Unit,
    onUpdateEditorContent: (String) -> Unit,
    onConnectVnc: () -> Unit,
    onDisconnectVnc: () -> Unit,
    onVncPointer: (Int, Int, Int) -> Unit,
    onVncKey: (Int, Boolean) -> Unit,
    onSyncClipboard: () -> Unit
) {
    val s = LocalAppStrings.current
    var startMenuOpen by remember { mutableStateOf(false) }
    var contextMenuOpen by remember { mutableStateOf(false) }
    var vncMode by remember { mutableStateOf(false) }
    var touchpadEnabled by remember { mutableStateOf(false) }
    var virtualKeyboardOpen by remember { mutableStateOf(false) }
    var cursorX by remember { mutableFloatStateOf(160f) }
    var cursorY by remember { mutableFloatStateOf(140f) }
    var quickInput by remember { mutableStateOf("") }

    val timeString = remember(metrics.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(metrics.timestamp))
    }

    Column(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        // Desktop Top Strip (Mode Switcher + Fullscreen + Input Tools)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CharcoalBase)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (!vncMode) CyanAccent.copy(alpha = 0.18f) else CharcoalElevated,
                border = BorderStroke(1.dp, if (!vncMode) CyanAccent else CharcoalBorder),
                modifier = Modifier.clickable { vncMode = false }
            ) {
                Text(
                    s.workspaceMode,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (!vncMode) CyanAccent else TextSecondary
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (vncMode) CyanAccent.copy(alpha = 0.18f) else CharcoalElevated,
                border = BorderStroke(1.dp, if (vncMode) CyanAccent else CharcoalBorder),
                modifier = Modifier.clickable { vncMode = true }
            ) {
                Text(
                    s.vncDisplayMode,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (vncMode) CyanAccent else TextSecondary
                )
            }

            IconButton(onClick = { touchpadEnabled = !touchpadEnabled }) {
                Icon(
                    if (touchpadEnabled) Icons.Default.Mouse else Icons.Default.TouchApp,
                    contentDescription = if (touchpadEnabled) s.touchpadMode else s.directTouchMode,
                    tint = if (touchpadEnabled) CyanAccent else TextSecondary
                )
            }
            IconButton(onClick = { virtualKeyboardOpen = !virtualKeyboardOpen }) {
                Icon(
                    Icons.Default.Keyboard,
                    contentDescription = s.virtualKeyboard,
                    tint = if (virtualKeyboardOpen) CyanAccent else TextSecondary
                )
            }
            IconButton(onClick = onSyncClipboard) {
                Icon(Icons.Default.ContentPaste, contentDescription = s.syncClipboard, tint = TextSecondary)
            }
            IconButton(onClick = onToggleFullscreen) {
                Icon(
                    if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                    contentDescription = if (isFullscreen) s.exitFullscreen else s.fullscreen,
                    tint = CyanAccent
                )
            }
        }

        // Main Desktop Surface (Wallpaper + Icons + Floating Windows OR Live VNC Canvas)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .combinedClickable(
                    onClick = { startMenuOpen = false },
                    onLongClick = { contextMenuOpen = true }
                )
        ) {
            val desktopWidthDp = maxWidth.value
            val desktopHeightDp = maxHeight.value
            val density = LocalDensity.current

            if (!vncMode) {
                // Wallpaper
                Image(
                    painter = painterResource(id = R.drawable.img_desktop_wallpaper_1797182032107),
                    contentDescription = s.desktopEnvironment,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Desktop Icons Grid
                val icons = listOf(
                    Triple(DesktopAppType.TERMINAL, Icons.Default.Terminal, if (language == AppLanguage.ARABIC) "الطرفية" else "Terminal"),
                    Triple(DesktopAppType.FILE_MANAGER, Icons.Default.Folder, if (language == AppLanguage.ARABIC) "الملفات" else "Files"),
                    Triple(DesktopAppType.CODE_EDITOR, Icons.Default.Code, if (language == AppLanguage.ARABIC) "محرر الأكواد" else "Code Studio"),
                    Triple(DesktopAppType.SYSTEM_MONITOR, Icons.Default.MonitorHeart, if (language == AppLanguage.ARABIC) "المراقب" else "Monitor"),
                    Triple(DesktopAppType.QEMU_DISPLAY, Icons.Default.DesktopWindows, "VNC")
                )

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    icons.forEach { (appType, icon, label) ->
                        Column(
                            modifier = Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianBlack.copy(alpha = 0.45f))
                                .clickable { onOpenWindow(appType) }
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(icon, contentDescription = label, tint = CyanAccent, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Multi-Window Compositor
                windows.filter { !it.isMinimized }.sortedBy { it.zIndex }.forEach { win ->
                    val wDp = if (win.isMaximized) desktopWidthDp else win.widthDp.coerceAtMost(desktopWidthDp - 12f)
                    val hDp = if (win.isMaximized) desktopHeightDp else win.heightDp.coerceAtMost(desktopHeightDp - 12f)
                    val xPos = if (win.isMaximized) 0f else win.xDp.coerceIn(0f, (desktopWidthDp - wDp).coerceAtLeast(0f))
                    val yPos = if (win.isMaximized) 0f else win.yDp.coerceIn(0f, (desktopHeightDp - hDp).coerceAtLeast(0f))

                    Surface(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    with(density) { xPos.dp.roundToPx() },
                                    with(density) { yPos.dp.roundToPx() }
                                )
                            }
                            .size(wDp.dp, hDp.dp)
                            .zIndex(win.zIndex.toFloat())
                            .clickable { onFocusWindow(win.id) },
                        shape = if (win.isMaximized) RoundedCornerShape(0.dp) else RoundedCornerShape(12.dp),
                        color = CharcoalBase.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f)),
                        shadowElevation = 10.dp
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Draggable Titlebar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CharcoalElevated)
                                    .pointerInput(win.id) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            onFocusWindow(win.id)
                                            onMoveWindow(
                                                win.id,
                                                dragAmount.x / density.density,
                                                dragAmount.y / density.density
                                            )
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (language == AppLanguage.ARABIC) win.titleAr else win.titleEn,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(
                                        onClick = { onMinimizeWindow(win.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Minimize, contentDescription = "Minimize", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { onMaximizeWindow(win.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.CropSquare, contentDescription = "Maximize", tint = CyanAccent, modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(
                                        onClick = { onCloseWindow(win.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = s.close, tint = CrimsonError, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            // Window Content Body
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                DesktopWindowBody(
                                    appType = win.appType,
                                    terminalLines = terminalLines,
                                    fileNodes = fileNodes,
                                    metrics = metrics,
                                    editorFileName = editorFileName,
                                    editorContent = editorContent,
                                    editorOutput = editorOutput,
                                    vncState = vncState,
                                    vncBitmap = vncBitmap,
                                    onExecuteTerminal = onExecuteTerminalCommand,
                                    onNavigateDir = onNavigateDir,
                                    onUpdateEditorContent = onUpdateEditorContent,
                                    onSaveAndRunCode = onSaveAndRunCode,
                                    onConnectVnc = onConnectVnc,
                                    onDisconnectVnc = onDisconnectVnc
                                )

                                // Resize corner handle
                                if (!win.isMaximized) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(22.dp)
                                            .pointerInput(win.id) {
                                                detectDragGestures { change, dragAmount ->
                                                    change.consume()
                                                    onResizeWindow(
                                                        win.id,
                                                        dragAmount.x / density.density,
                                                        dragAmount.y / density.density
                                                    )
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.OpenInFull,
                                            contentDescription = "Resize",
                                            tint = CyanAccent.copy(alpha = 0.7f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Live VNC Framebuffer Display Mode
                VncCanvasDisplay(
                    vncState = vncState,
                    vncBitmap = vncBitmap,
                    vncHost = vncHost,
                    vncPort = vncPort,
                    onConnect = onConnectVnc,
                    onDisconnect = onDisconnectVnc,
                    onPointer = onVncPointer
                )
            }

            // Virtual Mouse Pointer Overlay (when Touchpad mode is active)
            if (touchpadEnabled) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                with(density) { cursorX.dp.roundToPx() },
                                with(density) { cursorY.dp.roundToPx() }
                            )
                        }
                        .zIndex(999f)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(CyanAccent.copy(alpha = 0.9f))
                )
            }

            // Right-Click / Long-Press Context Menu
            DropdownMenu(
                expanded = contextMenuOpen,
                onDismissRequest = { contextMenuOpen = false }
            ) {
                DropdownMenuItem(
                    text = { Text(s.newTerminalWindow) },
                    leadingIcon = { Icon(Icons.Default.Terminal, contentDescription = null) },
                    onClick = { contextMenuOpen = false; onOpenWindow(DesktopAppType.TERMINAL) }
                )
                DropdownMenuItem(
                    text = { Text(s.newFileWindow) },
                    leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null) },
                    onClick = { contextMenuOpen = false; onOpenWindow(DesktopAppType.FILE_MANAGER) }
                )
                DropdownMenuItem(
                    text = { Text(s.newEditorWindow) },
                    leadingIcon = { Icon(Icons.Default.Code, contentDescription = null) },
                    onClick = { contextMenuOpen = false; onOpenWindow(DesktopAppType.CODE_EDITOR) }
                )
                DropdownMenuItem(
                    text = { Text(s.newMonitorWindow) },
                    leadingIcon = { Icon(Icons.Default.MonitorHeart, contentDescription = null) },
                    onClick = { contextMenuOpen = false; onOpenWindow(DesktopAppType.SYSTEM_MONITOR) }
                )
                DropdownMenuItem(
                    text = { Text(s.closeAll) },
                    leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
                    onClick = { contextMenuOpen = false; onCloseAllWindows() }
                )
            }

            // Start Menu Overlay
            if (startMenuOpen) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .width(270.dp)
                        .zIndex(1000f),
                    shape = RoundedCornerShape(14.dp),
                    color = CharcoalSurface.copy(alpha = 0.97f),
                    border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
                    shadowElevation = 14.dp
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(s.startMenu, style = MaterialTheme.typography.titleMedium, color = CyanAccent, fontWeight = FontWeight.Bold)
                        val startApps = listOf(
                            Triple(DesktopAppType.TERMINAL, Icons.Default.Terminal, s.newTerminalWindow),
                            Triple(DesktopAppType.FILE_MANAGER, Icons.Default.Folder, s.newFileWindow),
                            Triple(DesktopAppType.CODE_EDITOR, Icons.Default.Code, s.newEditorWindow),
                            Triple(DesktopAppType.SYSTEM_MONITOR, Icons.Default.MonitorHeart, s.newMonitorWindow),
                            Triple(DesktopAppType.QEMU_DISPLAY, Icons.Default.DesktopWindows, s.vncDisplayMode)
                        )
                        startApps.forEach { (type, icon, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        startMenuOpen = false
                                        if (type == DesktopAppType.QEMU_DISPLAY) vncMode = true else onOpenWindow(type)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = label, tint = CyanAccent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // Virtual Touchpad Trackpad Area (when Touchpad mode is active)
        if (touchpadEnabled) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            cursorX = (cursorX + drag.x / 2f).coerceIn(0f, 900f)
                            cursorY = (cursorY + drag.y / 2f).coerceIn(0f, 900f)
                            if (vncMode && vncState.isConnected) {
                                onVncPointer(cursorX.roundToInt(), cursorY.roundToInt(), 0)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (vncMode && vncState.isConnected) {
                                    onVncPointer(cursorX.roundToInt(), cursorY.roundToInt(), 1)
                                    onVncPointer(cursorX.roundToInt(), cursorY.roundToInt(), 0)
                                }
                            }
                        )
                    },
                color = CharcoalElevated,
                border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.4f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "${s.touchpadMode} (${cursorX.toInt()}, ${cursorY.toInt()}) — Drag to move, Tap to click",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Virtual Keyboard Quick Input Bar
        if (virtualKeyboardOpen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CharcoalElevated)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    value = quickInput,
                    onValueChange = { quickInput = it },
                    textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, color = TextPrimary),
                    cursorBrush = SolidColor(CyanAccent),
                    modifier = Modifier
                        .weight(1f)
                        .background(ObsidianBlack, RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
                Button(
                    onClick = {
                        if (vncMode && vncState.isConnected) {
                            quickInput.forEach { ch ->
                                onVncKey(ch.code, true)
                                onVncKey(ch.code, false)
                            }
                            onVncKey(0xFF0D, true) // Return keysym
                            onVncKey(0xFF0D, false)
                        } else if (quickInput.isNotBlank()) {
                            onExecuteTerminalCommand(quickInput)
                        }
                        quickInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBlack)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = s.run, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Desktop Taskbar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = CharcoalBase,
            border = BorderStroke(1.dp, CharcoalBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Start Button
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (startMenuOpen) CyanAccent else CharcoalElevated,
                    modifier = Modifier
                        .clickable { startMenuOpen = !startMenuOpen }
                        .testTag("desktop_start_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Apps,
                            contentDescription = s.startMenu,
                            tint = if (startMenuOpen) ObsidianBlack else CyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            s.startMenu,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (startMenuOpen) ObsidianBlack else TextPrimary
                        )
                    }
                }

                // Active Window Pills
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    windows.forEach { win ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (!win.isMinimized) CharcoalElevated else ObsidianBlack,
                            border = BorderStroke(1.dp, if (!win.isMinimized) CyanAccent.copy(alpha = 0.6f) else CharcoalBorder),
                            modifier = Modifier.clickable { onFocusWindow(win.id) }
                        ) {
                            Text(
                                text = if (language == AppLanguage.ARABIC) win.titleAr else win.titleEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!win.isMinimized) TextPrimary else TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // System Tray (RAM + Clock)
                Column(horizontalAlignment = Alignment.End) {
                    Text(timeString, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text(
                        "${metrics.usedRamMb}M",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopWindowBody(
    appType: DesktopAppType,
    terminalLines: List<TerminalLine>,
    fileNodes: List<FileNode>,
    metrics: SystemMetrics,
    editorFileName: String,
    editorContent: String,
    editorOutput: String,
    vncState: VncConnectionState,
    vncBitmap: Bitmap?,
    onExecuteTerminal: (String) -> Unit,
    onNavigateDir: (String) -> Unit,
    onUpdateEditorContent: (String) -> Unit,
    onSaveAndRunCode: () -> Unit,
    onConnectVnc: () -> Unit,
    onDisconnectVnc: () -> Unit
) {
    val s = LocalAppStrings.current
    when (appType) {
        DesktopAppType.TERMINAL -> {
            var cmd by remember { mutableStateOf("") }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(modifier = Modifier.fillMaxSize().background(ObsidianBlack).padding(8.dp)) {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(terminalLines.takeLast(60), key = { it.id }) { line ->
                            Text(
                                line.text,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = if (line.isCommand) EmeraldRunning else if (line.isError) CrimsonError else TextPrimary
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().background(CharcoalElevated).padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("$ ", fontFamily = JetBrainsMonoFontFamily, color = EmeraldRunning, fontSize = 12.sp)
                        BasicTextField(
                            value = cmd,
                            onValueChange = { cmd = it },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = TextPrimary),
                            cursorBrush = SolidColor(CyanAccent),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (cmd.isNotBlank()) {
                                    onExecuteTerminal(cmd)
                                    cmd = ""
                                }
                            },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = s.run, tint = CyanAccent, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
        DesktopAppType.FILE_MANAGER -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(fileNodes, key = { it.path }) { node ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(CharcoalElevated)
                            .clickable { if (node.isDirectory) onNavigateDir(node.path) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Folder,
                            contentDescription = null,
                            tint = if (node.isDirectory) CyanAccent else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(node.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(node.permissions, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextSecondary)
                    }
                }
            }
        }
        DesktopAppType.CODE_EDITOR -> {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(editorFileName, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = CyanAccent)
                        Button(onClick = onSaveAndRunCode, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Text(s.run, fontSize = 11.sp)
                        }
                    }
                    BasicTextField(
                        value = editorContent,
                        onValueChange = onUpdateEditorContent,
                        textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = TextPrimary),
                        cursorBrush = SolidColor(CyanAccent),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(ObsidianBlack, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                    )
                    if (editorOutput.isNotEmpty()) {
                        Text(
                            editorOutput.take(300),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = EmeraldRunning,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        DesktopAppType.SYSTEM_MONITOR -> {
            Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${s.cpuUsage}: %.1f%%".format(metrics.cpuUsagePercent), color = CyanAccent, fontWeight = FontWeight.Bold)
                Text("${s.ramUsage}: ${metrics.usedRamMb} / ${metrics.totalRamMb} MB", color = TextPrimary)
                Text("${s.networkIo}: ↓ ${metrics.rxBytesPerSec} B/s  ↑ ${metrics.txBytesPerSec} B/s", color = TextSecondary, fontSize = 12.sp)
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(metrics.activeProcesses.take(15)) { p ->
                        Text("${p.pid}  ${p.name}  (${p.memoryKb} KB)", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextSecondary, maxLines = 1)
                    }
                }
            }
        }
        DesktopAppType.QEMU_DISPLAY, DesktopAppType.PACKAGE_INSPECTOR -> {
            VncCanvasDisplay(
                vncState = vncState,
                vncBitmap = vncBitmap,
                vncHost = "127.0.0.1",
                vncPort = 5901,
                onConnect = onConnectVnc,
                onDisconnect = onDisconnectVnc,
                onPointer = { _, _, _ -> }
            )
        }
    }
}

@Composable
private fun VncCanvasDisplay(
    vncState: VncConnectionState,
    vncBitmap: Bitmap?,
    vncHost: String,
    vncPort: Int,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onPointer: (Int, Int, Int) -> Unit
) {
    val s = LocalAppStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.Center
    ) {
        if (vncState.isConnected && vncBitmap != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(vncState.width, vncState.height) {
                        detectTapGestures { offset ->
                            val rx = ((offset.x / size.width) * vncState.width).roundToInt()
                            val ry = ((offset.y / size.height) * vncState.height).roundToInt()
                            onPointer(rx, ry, 1)
                            onPointer(rx, ry, 0)
                        }
                    }
            ) {
                drawImage(
                    image = vncBitmap.asImageBitmap(),
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                )
            }
            OutlinedButton(
                onClick = onDisconnect,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
            ) {
                Text(s.disconnectVnc)
            }
        } else {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.DesktopWindows, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(48.dp))
                Text("$vncHost:$vncPort", fontFamily = JetBrainsMonoFontFamily, color = CyanAccent)
                Text(
                    vncState.errorMessage ?: s.vncDisconnectedHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onConnect,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ObsidianBlack)
                ) {
                    Text(if (vncState.isConnecting) "..." else s.connectVnc)
                }
            }
        }
    }
}
