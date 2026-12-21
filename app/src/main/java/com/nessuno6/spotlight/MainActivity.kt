package com.nessuno6.spotlight

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nessuno6.spotlight.data.ShortcutPreset
import com.nessuno6.spotlight.data.SpotlightPreferences
import com.nessuno6.spotlight.overlay.SpotlightOverlayActivity
import com.nessuno6.spotlight.search.SystemIntelligenceProvider
import com.nessuno6.spotlight.service.SpotlightAccessibilityService
import com.nessuno6.spotlight.ui.oneui.OneUi
import com.nessuno6.spotlight.ui.oneui.OneUiAction
import com.nessuno6.spotlight.ui.oneui.OneUiCapsuleButton
import com.nessuno6.spotlight.ui.oneui.OneUiCardGroup
import com.nessuno6.spotlight.ui.oneui.OneUiDimens
import com.nessuno6.spotlight.ui.oneui.OneUiFloatingBottomBar
import com.nessuno6.spotlight.ui.oneui.OneUiHeroScaffold
import com.nessuno6.spotlight.ui.oneui.OneUiListRow
import com.nessuno6.spotlight.ui.oneui.OneUiNavIconMotion
import com.nessuno6.spotlight.ui.oneui.OneUiNavItem
import com.nessuno6.spotlight.ui.oneui.OneUiSectionLabel
import com.nessuno6.spotlight.ui.oneui.OneUiShapes
import com.nessuno6.spotlight.ui.oneui.OneUiStatTile
import com.nessuno6.spotlight.ui.oneui.OneUiTextButton
import com.nessuno6.spotlight.ui.oneui.OneUiTheme
import com.nessuno6.spotlight.ui.oneui.RecoilKind
import com.nessuno6.spotlight.ui.oneui.recoilClickable
import com.nessuno6.spotlight.update.GitHubUpdater
import com.nessuno6.spotlight.update.UpdateCheckWorker
import com.nessuno6.spotlight.update.UpdateInfo
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val openUpdates = intent?.getBooleanExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATES, false) == true

        setContent {
            OneUiTheme {
                SpotlightHubApp(initialTab = if (openUpdates) 2 else 0)
            }
        }
    }
}

private data class PermissionSnapshot(
    val accessibilityEnabled: Boolean,
    val writeSettingsGranted: Boolean,
    val contactsGranted: Boolean,
    val filesGranted: Boolean,
    val notificationsGranted: Boolean,
    val systemIntelligenceInstalled: Boolean,
    val systemIntelligenceGranted: Boolean,
)

@Composable
private fun SpotlightHubApp(initialTab: Int = 0) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember { SpotlightPreferences(context) }
    val settings by preferences.settings.collectAsState()
    val serviceRunning by SpotlightAccessibilityService.isRunning.collectAsState()

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var permTick by remember { mutableIntStateOf(0) }

    // Update state
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var downloadingProgress by remember { mutableFloatStateOf(-1f) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissions = remember(permTick, serviceRunning) {
        val writeSettings = Settings.System.canWrite(context)
        val contacts = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        val files = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager() ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED)
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val siProvider = SystemIntelligenceProvider(context)
        PermissionSnapshot(
            accessibilityEnabled = serviceRunning || isAccessibilityServiceEnabled(context),
            writeSettingsGranted = writeSettings,
            contactsGranted = contacts,
            filesGranted = files,
            notificationsGranted = notifications,
            systemIntelligenceInstalled = siProvider.isInstalled(),
            systemIntelligenceGranted = siProvider.hasPermission(),
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permTick++ }

    fun checkUpdates(manual: Boolean = false) {
        if (checkingUpdate) return
        scope.launch {
            checkingUpdate = true
            updateError = null
            val res = GitHubUpdater.checkForUpdate()
            preferences.setLastUpdateCheckMs(System.currentTimeMillis())
            res.onSuccess { info ->
                updateInfo = info
                if (manual && !info.isUpdateAvailable) {
                    Toast.makeText(context, "You're on the latest version (v${info.currentVersion})", Toast.LENGTH_SHORT).show()
                }
            }.onFailure { err ->
                updateError = err.message ?: "Failed to check updates"
            }
            checkingUpdate = false
        }
    }

    fun downloadAndInstall(info: UpdateInfo) {
        val url = info.apkDownloadUrl
        if (url == null) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.releasePageUrl)))
            }
            return
        }
        scope.launch {
            downloadingProgress = 0f
            val res = GitHubUpdater.downloadApk(context, url, info.latestVersion) { p ->
                downloadingProgress = p
            }
            downloadingProgress = -1f
            res.onSuccess { apk ->
                val started = GitHubUpdater.installApk(context, apk)
                if (!started) {
                    Toast.makeText(context, "Allow installing unknown apps, then tap Update again", Toast.LENGTH_LONG).show()
                }
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Download failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Check once on launch if >= 24 hours since last check
    LaunchedEffect(Unit) {
        val elapsed = System.currentTimeMillis() - settings.lastUpdateCheckMs
        if (elapsed >= 24L * 60L * 60L * 1000L) {
            checkUpdates(manual = false)
        }
    }

    fun launchSpotlight() {
        val intent = Intent(context, SpotlightOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        context.startActivity(intent)
    }

    val navItems = listOf(
        OneUiNavItem(
            label = "Home",
            icon = painterResource(R.drawable.oui_list_ic_keyboard),
            iconMotion = OneUiNavIconMotion.Pop,
        ),
        OneUiNavItem(
            label = "Providers",
            icon = painterResource(R.drawable.oui_subscreen_notification_icon_open_app),
            iconMotion = OneUiNavIconMotion.Tilt,
        ),
        OneUiNavItem(
            label = "Settings",
            icon = painterResource(R.drawable.oui_ic_quick_settings),
            iconMotion = OneUiNavIconMotion.Rotate,
        ),
    )

    val topActions = listOf(
        OneUiAction(
            icon = rememberVectorPainter(Icons.Rounded.Search), // ONEUI-FALLBACK: search
            label = "Launch Spotlight",
            onClick = ::launchSpotlight,
        ),
    )

    val hazeState = remember { HazeState() }
    val upIcon = rememberVectorPainter(Icons.Rounded.ExpandLess) // ONEUI-FALLBACK: expand_less

    val heroTitle = when (selectedTab) {
        0 -> "Spotlight"
        1 -> "Providers"
        else -> "Settings"
    }
    val heroSubtitle = when (selectedTab) {
        0 -> "Press ${settings.shortcut.label} anywhere to search"
        1 -> "Apps, contacts, files, math & system controls"
        else -> "Shortcut, auto-updates & app info"
    }

    val renderTabContent: LazyListScope.() -> Unit = {
        when (selectedTab) {
            0 -> homeTabContent(
                settingsShortcut = settings.shortcut,
                permissions = permissions,
                updateInfo = updateInfo,
                downloadingProgress = downloadingProgress,
                onLaunchSpotlight = ::launchSpotlight,
                onOpenAccessibility = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                },
                onOpenWriteSettings = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")),
                        )
                    }
                },
                onRequestContacts = {
                    permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                },
                onRequestFiles = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")),
                            )
                        }.onFailure {
                            context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                        }
                    } else {
                        permissionLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
                    }
                },
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                    }
                },
                onRequestSystemIntelligence = {
                    permissionLauncher.launch(arrayOf(SystemIntelligenceProvider.PERMISSION_ACCESS_INDEXED_FILES))
                },
                onInstallUpdate = ::downloadAndInstall,
            )

            1 -> providersTabContent(
                searchApps = settings.searchApps,
                searchContacts = settings.searchContacts,
                searchFiles = settings.searchFiles,
                searchCalculator = settings.searchCalculator,
                searchSystemControls = settings.searchSystemControls,
                searchSystemIntelligence = settings.searchSystemIntelligence,
                onToggleApps = preferences::setSearchApps,
                onToggleContacts = preferences::setSearchContacts,
                onToggleFiles = preferences::setSearchFiles,
                onToggleCalculator = preferences::setSearchCalculator,
                onToggleSystem = preferences::setSearchSystemControls,
                onToggleSystemIntelligence = preferences::setSearchSystemIntelligence,
            )

            else -> settingsTabContent(
                selectedShortcut = settings.shortcut,
                lastCheckMs = settings.lastUpdateCheckMs,
                updateInfo = updateInfo,
                checkingUpdate = checkingUpdate,
                updateError = updateError,
                downloadingProgress = downloadingProgress,
                onSelectShortcut = preferences::setShortcut,
                onCheckUpdates = { checkUpdates(manual = true) },
                onInstallUpdate = ::downloadAndInstall,
                onOpenRepo = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GitHubUpdater.REPO_URL))) }
                },
            )
        }
    }

    // Adaptive layout (One UI 9 Rule 12 & 13): >= 600dp switches bottom pill to a left navigation rail
    BoxWithConstraints(Modifier.fillMaxSize().background(OneUi.colors.background)) {
        val isWide = maxWidth >= 600.dp
        if (isWide) {
            Row(Modifier.fillMaxSize()) {
                AdaptiveSideRail(
                    items = navItems,
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                )
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    OneUiHeroScaffold(
                        title = heroTitle,
                        subtitle = heroSubtitle,
                        actions = topActions,
                        upIcon = upIcon,
                        hazeState = hazeState,
                        bottomBar = null,
                        content = renderTabContent,
                    )
                }
            }
        } else {
            OneUiHeroScaffold(
                title = heroTitle,
                subtitle = heroSubtitle,
                actions = topActions,
                upIcon = upIcon,
                hazeState = hazeState,
                bottomBar = { barModifier ->
                    OneUiFloatingBottomBar(
                        items = navItems,
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                        hazeState = hazeState,
                        modifier = barModifier,
                    )
                },
                content = renderTabContent,
            )
        }
    }
}

@Composable
private fun AdaptiveSideRail(
    items: List<OneUiNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val c = OneUi.colors
    Column(
        modifier = Modifier
            .width(104.dp)
            .fillMaxHeight()
            .background(c.background)
            .statusBarsPadding()
            .padding(top = 24.dp, start = 10.dp, end = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(OneUiShapes.TileSmall)
                    .background(if (selected) c.selectedCapsule else Color.Transparent)
                    .recoilClickable(RecoilKind.Button, OneUiShapes.TileSmall) { onSelect(index) }
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    painter = item.icon,
                    contentDescription = item.label,
                    tint = if (selected) c.onSurface else c.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.label,
                    style = OneUi.type.caption.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
                    color = if (selected) c.onSurface else c.onSurfaceVariant,
                )
            }
        }
    }
}

private fun LazyListScope.homeTabContent(
    settingsShortcut: ShortcutPreset,
    permissions: PermissionSnapshot,
    updateInfo: UpdateInfo?,
    downloadingProgress: Float,
    onLaunchSpotlight: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onRequestContacts: () -> Unit,
    onRequestFiles: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestSystemIntelligence: () -> Unit,
    onInstallUpdate: (UpdateInfo) -> Unit,
) {
    if (updateInfo != null && updateInfo.isUpdateAvailable) {
        item(key = "update-banner") {
            val c = OneUi.colors
            OneUiCardGroup {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        text = "Update Available — v${updateInfo.latestVersion}",
                        style = OneUi.type.sectionHeader,
                        color = c.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = updateInfo.releaseNotes,
                        style = OneUi.type.listSecondary,
                        color = c.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    if (downloadingProgress >= 0f) {
                        LinearProgressIndicator(
                            progress = { downloadingProgress },
                            modifier = Modifier.fillMaxWidth().clip(CircleShape),
                            color = c.accent,
                            trackColor = c.surfaceContainer,
                        )
                    } else {
                        OneUiCapsuleButton(
                            text = "Download & Install",
                            onClick = { onInstallUpdate(updateInfo) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    item(key = "quick-stats") {
        val c = OneUi.colors
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OneUiStatTile(
                caption = "Global Shortcut",
                value = settingsShortcut.label,
                status = if (permissions.accessibilityEnabled) "Active" else "Enable service",
                statusColor = if (permissions.accessibilityEnabled) c.positive else c.warning,
                modifier = Modifier.weight(1f),
                onClick = if (permissions.accessibilityEnabled) onLaunchSpotlight else onOpenAccessibility,
            )
            OneUiStatTile(
                caption = "Brightness Control",
                value = if (permissions.writeSettingsGranted) "Ready" else "Off",
                status = if (permissions.writeSettingsGranted) "Inline slider" else "Tap to grant",
                statusColor = if (permissions.writeSettingsGranted) c.positive else c.warning,
                modifier = Modifier.weight(1f),
                onClick = if (permissions.writeSettingsGranted) onLaunchSpotlight else onOpenWriteSettings,
            )
        }
        Spacer(Modifier.height(12.dp))
    }

    item(key = "launch-cta") {
        OneUiCardGroup {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Try Spotlight right now",
                    style = OneUi.type.sectionHeader,
                    color = OneUi.colors.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Search apps, contacts, files, calculate math, or type \"brightness 50\" and \"volume 30\".",
                    style = OneUi.type.listSecondary,
                    color = OneUi.colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                OneUiCapsuleButton(
                    text = "Launch Spotlight",
                    onClick = onLaunchSpotlight,
                )
            }
        }
    }

    item(key = "setup-label") {
        OneUiSectionLabel("Setup Checklist")
    }

    item(key = "setup-card") {
        val c = OneUi.colors
        OneUiCardGroup {
            OneUiListRow(
                title = "Keyboard Shortcut Service (${settingsShortcut.label})",
                summary = "Required to capture ${settingsShortcut.label} globally over any app",
                value = if (permissions.accessibilityEnabled) "Enabled" else "Tap to enable in Accessibility",
                leadingIcon = painterResource(R.drawable.oui_list_ic_keyboard),
                leadingCircleColor = if (permissions.accessibilityEnabled) c.positive else c.accent,
                onClick = onOpenAccessibility,
            )
            OneUiListRow(
                title = "Modify System Settings",
                summary = "Required for inline screen brightness slider and commands",
                value = if (permissions.writeSettingsGranted) "Granted" else "Tap to allow",
                leadingIcon = painterResource(R.drawable.oui_ic_quick_settings),
                leadingCircleColor = if (permissions.writeSettingsGranted) c.positive else c.warning,
                onClick = onOpenWriteSettings,
            )
            OneUiListRow(
                title = "Contacts Access",
                summary = "Search and dial contacts directly from Spotlight",
                value = if (permissions.contactsGranted) "Granted" else "Tap to allow",
                leadingIcon = painterResource(R.drawable.oui_list_ic_accessphonebook),
                leadingCircleColor = if (permissions.contactsGranted) c.positive else c.surfaceContainerHigh,
                onClick = onRequestContacts,
            )
            OneUiListRow(
                title = "Files Access",
                summary = "Search local documents, PDFs, and downloads",
                value = if (permissions.filesGranted) "Granted" else "Tap to allow",
                leadingIcon = painterResource(R.drawable.oui_subscreen_notification_icon_open_app),
                leadingCircleColor = if (permissions.filesGranted) c.positive else c.surfaceContainerHigh,
                onClick = onRequestFiles,
                showDivider = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                OneUiListRow(
                    title = "Update Notifications",
                    summary = "Alert when a new GitHub release is available",
                    value = if (permissions.notificationsGranted) "Granted" else "Tap to allow",
                    leadingIcon = painterResource(R.drawable.oui_ic_info),
                    leadingCircleColor = if (permissions.notificationsGranted) c.positive else c.surfaceContainerHigh,
                    showDivider = permissions.systemIntelligenceInstalled,
                    onClick = onRequestNotifications,
                )
            }
            if (permissions.systemIntelligenceInstalled) {
                OneUiListRow(
                    title = "System Intelligence Access",
                    summary = "Search AI-indexed photos, videos & files from System Intelligence",
                    value = if (permissions.systemIntelligenceGranted) "Granted" else "Tap to allow",
                    leadingIcon = painterResource(R.drawable.oui_subscreen_notification_icon_open_app),
                    leadingCircleColor = if (permissions.systemIntelligenceGranted) c.positive else c.accent,
                    showDivider = false,
                    onClick = onRequestSystemIntelligence,
                )
            }
        }
    }
}

private fun LazyListScope.providersTabContent(
    searchApps: Boolean,
    searchContacts: Boolean,
    searchFiles: Boolean,
    searchCalculator: Boolean,
    searchSystemControls: Boolean,
    searchSystemIntelligence: Boolean,
    onToggleApps: (Boolean) -> Unit,
    onToggleContacts: (Boolean) -> Unit,
    onToggleFiles: (Boolean) -> Unit,
    onToggleCalculator: (Boolean) -> Unit,
    onToggleSystem: (Boolean) -> Unit,
    onToggleSystemIntelligence: (Boolean) -> Unit,
) {
    item(key = "providers-label") {
        OneUiSectionLabel("Search Providers")
    }
    item(key = "providers-card") {
        val c = OneUi.colors
        val switchColors = SwitchDefaults.colors(
            checkedThumbColor = Color(0xFFFCFCFF),
            checkedTrackColor = c.accent,
        )
        OneUiCardGroup {
            OneUiListRow(
                title = "Applications",
                summary = "Fuzzy-match and launch installed apps",
                trailing = { Switch(checked = searchApps, onCheckedChange = onToggleApps, colors = switchColors) },
            )
            OneUiListRow(
                title = "Contacts",
                summary = "Find contacts by name or phone number",
                trailing = { Switch(checked = searchContacts, onCheckedChange = onToggleContacts, colors = switchColors) },
            )
            OneUiListRow(
                title = "Local Files",
                summary = "Search Downloads, Documents, and media files",
                trailing = { Switch(checked = searchFiles, onCheckedChange = onToggleFiles, colors = switchColors) },
            )
            OneUiListRow(
                title = "Calculator & Unit Converter",
                summary = "Math expressions and unit conversions (e.g. 100 km to mi)",
                trailing = { Switch(checked = searchCalculator, onCheckedChange = onToggleCalculator, colors = switchColors) },
            )
            OneUiListRow(
                title = "System Controls",
                summary = "Brightness, volume, flashlight, Wi-Fi, Bluetooth, lock screen",
                trailing = { Switch(checked = searchSystemControls, onCheckedChange = onToggleSystem, colors = switchColors) },
            )
            OneUiListRow(
                title = "System Intelligence (Photos & Semantic Index)",
                summary = "Query on-device NPU semantic index for photos, videos & files",
                showDivider = false,
                trailing = { Switch(checked = searchSystemIntelligence, onCheckedChange = onToggleSystemIntelligence, colors = switchColors) },
            )
        }
    }

    item(key = "commands-label") {
        OneUiSectionLabel("Built-in Command Examples")
    }
    item(key = "commands-card") {
        OneUiCardGroup {
            OneUiListRow(title = "call mom  /  text mom on my way", summary = "Call, SMS, WhatsApp, or email any contact")
            OneUiListRow(title = "timer 5m  /  alarm 7:30", summary = "Start countdown timers or set alarms in Clock")
            OneUiListRow(title = "maps Rome  /  yt lofi  /  play jazz", summary = "Navigate, search YouTube, play music, or open URLs")
            OneUiListRow(title = "brightness 50  /  volume 30", summary = "Adjust screen brightness or media volume directly")
            OneUiListRow(title = "flashlight  /  lock  /  screenshot", summary = "Toggle torch, lock device, or capture screen")
            OneUiListRow(title = "(245 * 18) / 3  /  72 f to c", summary = "Live math & unit conversions — Enter to copy", showDivider = false)
        }
    }
}

private fun LazyListScope.settingsTabContent(
    selectedShortcut: ShortcutPreset,
    lastCheckMs: Long,
    updateInfo: UpdateInfo?,
    checkingUpdate: Boolean,
    updateError: String?,
    downloadingProgress: Float,
    onSelectShortcut: (ShortcutPreset) -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: (UpdateInfo) -> Unit,
    onOpenRepo: () -> Unit,
) {
    item(key = "shortcut-label") {
        OneUiSectionLabel("Global Keyboard Shortcut")
    }
    item(key = "shortcut-card") {
        val c = OneUi.colors
        OneUiCardGroup {
            ShortcutPreset.entries.forEachIndexed { idx, preset ->
                val isSelected = preset == selectedShortcut
                OneUiListRow(
                    title = preset.label,
                    summary = preset.subtitle,
                    value = if (isSelected) "Active" else null,
                    showDivider = idx < ShortcutPreset.entries.lastIndex,
                    trailing = {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) c.accent else c.surfaceContainerHigh),
                        )
                    },
                    onClick = { onSelectShortcut(preset) },
                )
            }
        }
    }

    item(key = "updates-label") {
        OneUiSectionLabel("App Updates (Auto-checks every 24h)")
    }
    item(key = "updates-card") {
        val c = OneUi.colors
        val lastCheckedText = remember(lastCheckMs) {
            if (lastCheckMs <= 0L) "Not checked yet"
            else "Last checked: " + SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(lastCheckMs))
        }
        OneUiCardGroup {
            OneUiListRow(
                title = "Spotlight v${BuildConfig.VERSION_NAME}",
                summary = updateError ?: when {
                    checkingUpdate -> "Checking GitHub Releases…"
                    updateInfo?.isUpdateAvailable == true -> "New version v${updateInfo.latestVersion} available"
                    else -> lastCheckedText
                },
                trailing = {
                    OneUiTextButton(
                        text = if (checkingUpdate) "Checking…" else "Check now",
                        onClick = onCheckUpdates,
                    )
                },
                showDivider = updateInfo?.isUpdateAvailable == true,
            )
            if (updateInfo?.isUpdateAvailable == true) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = updateInfo.releaseNotes,
                        style = OneUi.type.listSecondary,
                        color = c.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    if (downloadingProgress >= 0f) {
                        LinearProgressIndicator(
                            progress = { downloadingProgress },
                            modifier = Modifier.fillMaxWidth().clip(CircleShape),
                            color = c.accent,
                            trackColor = c.surfaceContainer,
                        )
                    } else {
                        OneUiCapsuleButton(
                            text = "Download & Install v${updateInfo.latestVersion}",
                            onClick = { onInstallUpdate(updateInfo) },
                        )
                    }
                }
            }
        }
    }

    item(key = "about-label") {
        OneUiSectionLabel("About")
    }
    item(key = "about-card") {
        OneUiCardGroup {
            OneUiListRow(
                title = "Open-Source Repository",
                summary = GitHubUpdater.REPO_URL,
                leadingIcon = painterResource(R.drawable.oui_ic_info),
                leadingCircleColor = OneUi.colors.accent,
                showDivider = false,
                onClick = onOpenRepo,
            )
        }
    }
}

private fun isAccessibilityServiceEnabled(context: android.content.Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    val expected = "${context.packageName}/${SpotlightAccessibilityService::class.java.name}"
    val expectedShort = "${context.packageName}/.service.SpotlightAccessibilityService"
    return enabled.split(':').any { it.equals(expected, ignoreCase = true) || it.equals(expectedShort, ignoreCase = true) }
}
