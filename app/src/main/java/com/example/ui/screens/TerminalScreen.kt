package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.LocalAppStrings
import com.example.model.VirtualMachine
import com.example.ui.TerminalLine
import com.example.ui.components.SectionHeader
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

@Composable
fun TerminalScreen(
    vms: List<VirtualMachine>,
    selectedVmId: String?,
    cwd: String,
    lines: List<TerminalLine>,
    isBusy: Boolean,
    onSelectVm: (String?) -> Unit,
    onExecuteCommand: (String) -> Unit,
    onClear: () -> Unit
) {
    val s = LocalAppStrings.current
    var commandInput by remember { mutableStateOf("") }
    val history = remember { mutableStateListOf<String>() }
    var historyIndex by remember { mutableIntStateOf(-1) }
    val listState = rememberLazyListState()

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.lastIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionHeader(
                title = s.terminalTitle,
                icon = Icons.Default.Terminal,
                trailing = {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("terminal_clear_btn")
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = s.clearTerminal, tint = TextSecondary)
                    }
                }
            )

            // Target Execution Environment Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedVmId == null,
                    onClick = { onSelectVm(null) },
                    label = { Text(s.hostUserspaceTarget) }
                )
                vms.forEach { vm ->
                    FilterChip(
                        selected = selectedVmId == vm.id,
                        onClick = { onSelectVm(vm.id) },
                        label = { Text(vm.name) }
                    )
                }
            }

            // Force LTR for POSIX terminal text & output even when UI is Arabic RTL
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = ObsidianBlack,
                    border = androidx.compose.foundation.BorderStroke(1.dp, CharcoalBorder)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Working directory bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CharcoalSurface)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "cwd: $cwd",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = CyanAccent,
                                maxLines = 1
                            )
                        }

                        if (isBusy) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp),
                                color = CyanAccent,
                                trackColor = CharcoalElevated
                            )
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            items(lines, key = { it.id }) { line ->
                                Text(
                                    text = line.text,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = when {
                                        line.isError -> CrimsonError
                                        line.isCommand -> EmeraldRunning
                                        else -> TextPrimary
                                    }
                                )
                            }
                        }

                        // Extra Keys & Quick Linux Commands Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CharcoalSurface)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val quickTokens = listOf(
                                "uname -a", "ls -la", "pwd", "cat /proc/cpuinfo | head -n 12",
                                "free -m", "df -h", "ps -A | head -n 15", "id", "/", "~", "|", "&&"
                            )
                            quickTokens.forEach { token ->
                                AssistChip(
                                    onClick = {
                                        if (token in listOf("/", "~", "|", "&&")) {
                                            commandInput += token
                                        } else {
                                            history.add(0, token)
                                            onExecuteCommand(token)
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = token,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp
                                        )
                                    }
                                )
                            }
                            AssistChip(
                                onClick = {
                                    if (history.isNotEmpty()) {
                                        historyIndex = (historyIndex + 1).coerceAtMost(history.lastIndex)
                                        commandInput = history[historyIndex]
                                    }
                                },
                                label = { Text("↑ Hist", fontSize = 11.sp) }
                            )
                        }

                        // Command Prompt Input
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CharcoalElevated)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$ ",
                                fontFamily = JetBrainsMonoFontFamily,
                                color = EmeraldRunning,
                                fontSize = 14.sp
                            )
                            BasicTextField(
                                value = commandInput,
                                onValueChange = { commandInput = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.sp,
                                    color = TextPrimary
                                ),
                                cursorBrush = SolidColor(CyanAccent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = {
                                    if (commandInput.isNotBlank()) {
                                        history.add(0, commandInput)
                                        historyIndex = -1
                                        onExecuteCommand(commandInput)
                                        commandInput = ""
                                    }
                                }),
                                decorationBox = { inner ->
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (commandInput.isEmpty()) {
                                            Text(
                                                text = s.commandHint,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 12.sp,
                                                color = TextSecondary
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("terminal_command_input")
                            )
                            Spacer(Modifier.width(6.dp))
                            IconButton(
                                onClick = {
                                    if (commandInput.isNotBlank()) {
                                        history.add(0, commandInput)
                                        historyIndex = -1
                                        onExecuteCommand(commandInput)
                                        commandInput = ""
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("terminal_send_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = s.executeCommand, tint = CyanAccent)
                            }
                        }
                    }
                }
            }
        }
    }
}
