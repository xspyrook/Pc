package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.model.AppLanguage
import com.example.ui.screens.ApplicationsScreen
import com.example.ui.screens.DesktopScreen
import com.example.ui.screens.DevToolsScreen
import com.example.ui.screens.FileManagerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.screens.VmManagerScreen
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PCEmulatorTheme
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val VMS = "vms"
    const val DESKTOP = "desktop"
    const val APPS = "apps"
    const val FILES = "files"
    const val TERMINAL = "terminal"
    const val DEVTOOLS = "devtools"
    const val SETTINGS = "settings"
}

private data class NavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(viewModel: AppViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val vms by viewModel.vms.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshots.collectAsStateWithLifecycle()
    val packages by viewModel.packages.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
    val metrics by viewModel.metrics.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val terminalTargetVmId by viewModel.terminalTargetVmId.collectAsStateWithLifecycle()
    val terminalCwd by viewModel.terminalCwd.collectAsStateWithLifecycle()
    val terminalLines by viewModel.terminalLines.collectAsStateWithLifecycle()
    val terminalBusy by viewModel.terminalBusy.collectAsStateWithLifecycle()
    val fileCurrentDir by viewModel.fileCurrentDir.collectAsStateWithLifecycle()
    val fileNodes by viewModel.fileNodes.collectAsStateWithLifecycle()
    val inspectedBinary by viewModel.inspectedBinary.collectAsStateWithLifecycle()
    val desktopWindows by viewModel.desktopWindows.collectAsStateWithLifecycle()
    val vncState by viewModel.vncState.collectAsStateWithLifecycle()
    val vncBitmap by viewModel.vncBitmap.collectAsStateWithLifecycle()
    val workspaceFiles by viewModel.workspaceFiles.collectAsStateWithLifecycle()
    val editorFileName by viewModel.editorFileName.collectAsStateWithLifecycle()
    val editorContent by viewModel.editorContent.collectAsStateWithLifecycle()
    val editorOutput by viewModel.editorOutput.collectAsStateWithLifecycle()
    val isRunningCode by viewModel.isRunningCode.collectAsStateWithLifecycle()

    val appStrings = remember(settings.language) { stringsFor(settings.language) }
    val layoutDirection = if (settings.language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    var isDesktopFullscreen by remember { mutableStateOf(false) }

    PCEmulatorTheme(highContrastBlack = settings.pureBlackTheme) {
        CompositionLocalProvider(
            LocalAppStrings provides appStrings,
            LocalLayoutDirection provides layoutDirection
        ) {
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
            val drawerState = rememberDrawerState(DrawerValue.Closed)
            val scope = rememberCoroutineScope()

            val allNavItems = listOf(
                NavItem(Routes.HOME, appStrings.navHome, Icons.Default.Home),
                NavItem(Routes.VMS, appStrings.navVms, Icons.Default.Computer),
                NavItem(Routes.DESKTOP, appStrings.navDesktop, Icons.Default.DesktopWindows),
                NavItem(Routes.APPS, appStrings.navApps, Icons.Default.Apps),
                NavItem(Routes.FILES, appStrings.navFiles, Icons.Default.FolderOpen),
                NavItem(Routes.TERMINAL, appStrings.navTerminal, Icons.Default.Terminal),
                NavItem(Routes.DEVTOOLS, appStrings.navDevTools, Icons.Default.Code),
                NavItem(Routes.SETTINGS, appStrings.navSettings, Icons.Default.Settings)
            )

            val primaryBottomItems = listOf(
                allNavItems[0], // Home
                allNavItems[1], // VMs
                allNavItems[2], // Desktop
                allNavItems[5], // Terminal
                allNavItems[6]  // DevTools
            )

            fun navigateTo(route: String) {
                if (route != Routes.DESKTOP) isDesktopFullscreen = false
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            fun startVmWithNotifCheck(vm: com.example.model.VirtualMachine) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                viewModel.startVm(vm)
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 680.dp

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = !isWideScreen && currentRoute != Routes.DESKTOP,
                    drawerContent = {
                        ModalDrawerSheet(drawerContainerColor = CharcoalBase) {
                            Text(
                                text = appStrings.appTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = CyanAccent,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                            )
                            allNavItems.forEach { item ->
                                NavigationDrawerItem(
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label) },
                                    selected = currentRoute == item.route,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        navigateTo(item.route)
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                ) {
                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        containerColor = ObsidianBlack,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            if (!isDesktopFullscreen) {
                                TopAppBar(
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = CharcoalBase,
                                        titleContentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    navigationIcon = {
                                        if (!isWideScreen) {
                                            IconButton(
                                                onClick = { scope.launch { drawerState.open() } },
                                                modifier = Modifier.testTag("nav_drawer_btn")
                                            ) {
                                                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = CyanAccent)
                                            }
                                        }
                                    },
                                    title = {
                                        val title = allNavItems.firstOrNull { it.route == currentRoute }?.label ?: appStrings.appTitle
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    actions = {
                                        TextButton(
                                            onClick = {
                                                val next = if (settings.language == AppLanguage.ARABIC) {
                                                    AppLanguage.ENGLISH
                                                } else {
                                                    AppLanguage.ARABIC
                                                }
                                                viewModel.setLanguage(next)
                                            },
                                            modifier = Modifier.testTag("lang_toggle_btn")
                                        ) {
                                            Text(
                                                text = appStrings.languageToggleLabel,
                                                color = CyanAccent,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        IconButton(onClick = { navigateTo(Routes.SETTINGS) }) {
                                            Icon(Icons.Default.Settings, contentDescription = appStrings.navSettings)
                                        }
                                    }
                                )
                            }
                        },
                        bottomBar = {
                            if (!isWideScreen && !isDesktopFullscreen) {
                                NavigationBar(containerColor = CharcoalBase) {
                                    primaryBottomItems.forEach { item ->
                                        NavigationBarItem(
                                            selected = currentRoute == item.route,
                                            onClick = { navigateTo(item.route) },
                                            icon = { Icon(item.icon, contentDescription = item.label) },
                                            label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (isWideScreen && !isDesktopFullscreen) {
                                NavigationRail(
                                    containerColor = CharcoalBase,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    allNavItems.forEach { item ->
                                        NavigationRailItem(
                                            selected = currentRoute == item.route,
                                            onClick = { navigateTo(item.route) },
                                            icon = { Icon(item.icon, contentDescription = item.label) },
                                            label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                        )
                                    }
                                }
                            }

                            NavHost(
                                navController = navController,
                                startDestination = Routes.HOME,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            ) {
                                composable(Routes.HOME) {
                                    HomeScreen(
                                        language = settings.language,
                                        capabilities = capabilities,
                                        metrics = metrics,
                                        vms = vms,
                                        onNavigate = ::navigateTo,
                                        onStartVm = ::startVmWithNotifCheck,
                                        onStopVm = viewModel::stopVm
                                    )
                                }
                                composable(Routes.VMS) {
                                    VmManagerScreen(
                                        language = settings.language,
                                        vms = vms,
                                        snapshots = snapshots,
                                        capabilities = capabilities,
                                        buildCliPreview = viewModel::buildQemuCliPreview,
                                        onCreateVm = viewModel::createVirtualMachine,
                                        onAttachIso = viewModel::attachIsoToVm,
                                        onStartVm = ::startVmWithNotifCheck,
                                        onPauseVm = viewModel::pauseVm,
                                        onResumeVm = viewModel::resumeVm,
                                        onRestartVm = viewModel::restartVm,
                                        onStopVm = viewModel::stopVm,
                                        onDeleteVm = viewModel::deleteVm,
                                        onCreateSnapshot = viewModel::createSnapshot,
                                        onRestoreSnapshot = viewModel::restoreSnapshot,
                                        onDeleteSnapshot = viewModel::deleteSnapshot,
                                        onExportConfig = viewModel::exportVmConfig,
                                        onImportConfig = viewModel::importVmConfig,
                                        onCopyCli = { cli ->
                                            viewModel.copyToClipboard("QEMU CLI", cli)
                                            viewModel.showBanner(appStrings.copiedToClipboard)
                                        }
                                    )
                                }
                                composable(Routes.DESKTOP) {
                                    DesktopScreen(
                                        language = settings.language,
                                        windows = desktopWindows,
                                        terminalLines = terminalLines,
                                        fileNodes = fileNodes,
                                        metrics = metrics,
                                        editorFileName = editorFileName,
                                        editorContent = editorContent,
                                        editorOutput = editorOutput,
                                        vncState = vncState,
                                        vncBitmap = vncBitmap,
                                        vncHost = settings.defaultVncHost,
                                        vncPort = settings.defaultVncPort,
                                        isFullscreen = isDesktopFullscreen,
                                        onToggleFullscreen = { isDesktopFullscreen = !isDesktopFullscreen },
                                        onOpenWindow = viewModel::openDesktopWindow,
                                        onFocusWindow = viewModel::focusDesktopWindow,
                                        onMinimizeWindow = viewModel::minimizeDesktopWindow,
                                        onMaximizeWindow = viewModel::toggleMaximizeDesktopWindow,
                                        onCloseWindow = viewModel::closeDesktopWindow,
                                        onCloseAllWindows = viewModel::closeAllDesktopWindows,
                                        onMoveWindow = viewModel::moveDesktopWindow,
                                        onResizeWindow = viewModel::resizeDesktopWindow,
                                        onExecuteTerminalCommand = viewModel::executeTerminalCommand,
                                        onNavigateDir = viewModel::navigateToDirectory,
                                        onSaveAndRunCode = { viewModel.saveAndRunWorkspaceFile(runAfterSave = true) },
                                        onUpdateEditorContent = viewModel::updateEditorContent,
                                        onConnectVnc = { viewModel.connectVnc() },
                                        onDisconnectVnc = viewModel::disconnectVnc,
                                        onVncPointer = { x, y, mask -> viewModel.vncClient.sendPointerEvent(x, y, mask) },
                                        onVncKey = { sym, down -> viewModel.vncClient.sendKeyEvent(sym, down) },
                                        onSyncClipboard = {
                                            val text = viewModel.readClipboardText()
                                            if (text.isNotEmpty()) {
                                                viewModel.showBanner("Clipboard ready (${text.length} chars)")
                                            }
                                        }
                                    )
                                }
                                composable(Routes.APPS) {
                                    ApplicationsScreen(
                                        capabilities = capabilities,
                                        packages = packages,
                                        inspectedBinary = inspectedBinary,
                                        onImportPackage = viewModel::importAndRegisterPackage,
                                        onDeletePackage = viewModel::deletePackageItem,
                                        onInspectPath = viewModel::inspectBinary,
                                        onLaunchDesktopApp = { type ->
                                            viewModel.openDesktopWindow(type)
                                            navigateTo(Routes.DESKTOP)
                                        }
                                    )
                                }
                                composable(Routes.FILES) {
                                    FileManagerScreen(
                                        currentDir = fileCurrentDir,
                                        nodes = fileNodes,
                                        sharedFolderUri = settings.sharedFolderUri,
                                        inspectedBinary = inspectedBinary,
                                        onNavigateDir = viewModel::navigateToDirectory,
                                        onNavigateUp = viewModel::navigateUpDirectory,
                                        onCreateFolder = viewModel::createDirectory,
                                        onCreateOrUpdateFile = viewModel::createOrUpdateFile,
                                        onDeleteNode = viewModel::deleteFileNode,
                                        onReadFileText = viewModel::readFileText,
                                        onImportFile = viewModel::importFileToCurrentDir,
                                        onExportFile = viewModel::exportFileFromPath,
                                        onConfigureSharedDir = viewModel::setSharedFolderUri,
                                        onInspectBinary = viewModel::inspectBinary
                                    )
                                }
                                composable(Routes.TERMINAL) {
                                    TerminalScreen(
                                        vms = vms,
                                        selectedVmId = terminalTargetVmId,
                                        cwd = terminalCwd,
                                        lines = terminalLines,
                                        isBusy = terminalBusy,
                                        onSelectVm = viewModel::selectTerminalTarget,
                                        onExecuteCommand = viewModel::executeTerminalCommand,
                                        onClear = viewModel::clearTerminal
                                    )
                                }
                                composable(Routes.DEVTOOLS) {
                                    DevToolsScreen(
                                        capabilities = capabilities,
                                        metrics = metrics,
                                        workspaceFiles = workspaceFiles,
                                        editorFileName = editorFileName,
                                        editorContent = editorContent,
                                        editorOutput = editorOutput,
                                        isRunningCode = isRunningCode,
                                        logs = logs,
                                        inspectedBinary = inspectedBinary,
                                        onSelectWorkspaceFile = viewModel::loadWorkspaceFile,
                                        onUpdateFileName = viewModel::updateEditorFileName,
                                        onUpdateContent = viewModel::updateEditorContent,
                                        onSaveCode = { viewModel.saveAndRunWorkspaceFile(runAfterSave = false) },
                                        onRunCode = { viewModel.saveAndRunWorkspaceFile(runAfterSave = true) },
                                        onClearLogs = viewModel::clearLogs,
                                        onExportLogs = viewModel::exportLogsToUri,
                                        onInspectUri = viewModel::inspectExternalUri
                                    )
                                }
                                composable(Routes.SETTINGS) {
                                    SettingsScreen(
                                        settings = settings,
                                        capabilities = capabilities,
                                        onSetLanguage = viewModel::setLanguage,
                                        onSetPureBlack = viewModel::setPureBlackTheme,
                                        onSetProfile = viewModel::setPerformanceProfile,
                                        onSetNetworkMode = viewModel::setNetworkMode,
                                        onImportQemuBinary = viewModel::importQemuBinary,
                                        onSaveVncEndpoint = viewModel::setVncEndpoint,
                                        onConfigureSharedDir = viewModel::setSharedFolderUri,
                                        onRefreshCapabilities = viewModel::refreshCapabilities
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
