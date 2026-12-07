package com.vivek.phonehelper.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vivek.phonehelper.data.DeviceHealthInfo
import com.vivek.phonehelper.data.OldStorageFile
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneHelperApp(viewModel: PhoneHelperViewModel) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    state.filePendingDelete?.let { file ->
        DeleteWarningDialog(
            file = file,
            onConfirm = { viewModel.confirmDeleteFile() },
            onDismiss = { viewModel.cancelDeleteFile() }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (selectedTab) {
                            0 -> "Phone Health"
                            1 -> "Notification Shield"
                            2 -> "Heavy Apps"
                            else -> "Safe Storage (60+ Days)"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    IconButton(onClick = { viewModel.refreshAll() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.HealthAndSafety, contentDescription = null) },
                    label = { Text("Health") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Shield, contentDescription = null) },
                    label = { Text("Shield") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Apps, contentDescription = null) },
                    label = { Text("Apps") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.CleaningServices, contentDescription = null) },
                    label = { Text("Storage") }
                )
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> HealthTab(
                modifier = Modifier.padding(innerPadding),
                state = state,
                onToggleShield = viewModel::toggleShield,
                onOpenTab = { selectedTab = it }
            )
            1 -> ShieldTab(
                modifier = Modifier.padding(innerPadding),
                state = state,
                onToggleShield = viewModel::toggleShield,
                onToggleVip = viewModel::toggleVip,
                onResetCounts = viewModel::resetNotificationCounts,
                onOpenNotifSettings = viewModel::openAppNotificationSettings
            )
            2 -> HeavyAppsTab(
                modifier = Modifier.padding(innerPadding),
                state = state,
                onOpenBatterySettings = viewModel::openAppBatterySettings,
                onOpenNotifSettings = viewModel::openAppNotificationSettings
            )
            else -> StorageTab(
                modifier = Modifier.padding(innerPadding),
                state = state,
                onScan = viewModel::scanOldFiles,
                onDeleteClick = viewModel::requestDeleteFile
            )
        }
    }
}

@Composable
private fun HealthTab(
    modifier: Modifier = Modifier,
    state: PhoneHelperUiState,
    onToggleShield: (Boolean) -> Unit,
    onOpenTab: (Int) -> Unit
) {
    val health = state.health
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ShieldBannerCard(
                enabled = state.isShieldEnabled,
                blockedTotal = state.blockedTotal,
                hasAccess = health?.hasNotificationAccess == true,
                onToggle = onToggleShield,
                onManageVip = { onOpenTab(1) }
            )
        }

        if (health != null) {
            if (health.needsReboot) {
                item {
                    AlertCard(
                        icon = Icons.Rounded.RestartAlt,
                        title = "Reboot Recommended",
                        body = "Your phone has been running for ${health.uptimeDays}d ${health.uptimeHours}h without a restart. A quick reboot clears memory swap and improves smoothness."
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Memory,
                        title = "Free RAM",
                        value = "${health.availableRamMb} MB",
                        subtitle = "${health.ramUsedPercent}% used of ${health.totalRamMb / 1024} GB",
                        progress = health.ramUsedPercent / 100f
                    )
                    MetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Storage,
                        title = "Free Storage",
                        value = String.format(Locale.US, "%.1f GB", health.freeStorageGb),
                        subtitle = "${health.storageUsedPercent}% used of ${String.format(Locale.US, "%.0f", health.totalStorageGb)} GB",
                        progress = health.storageUsedPercent / 100f
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Battery",
                        value = "${health.batteryLevel}%",
                        subtitle = String.format(Locale.US, "%.1f°C • %s", health.batteryTempC, if (health.isCharging) "Charging" else "On battery"),
                        progress = health.batteryLevel / 100f
                    )
                    MetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.RestartAlt,
                        title = "Uptime",
                        value = "${health.uptimeDays}d ${health.uptimeHours}h",
                        subtitle = if (health.needsReboot) "Restart due" else "Running fresh",
                        progress = (health.uptimeDays.coerceAtMost(10) / 10f)
                    )
                }
            }

            item {
                ChecklistCard(
                    health = health,
                    onOpenApps = { onOpenTab(2) },
                    onOpenStorage = { onOpenTab(3) }
                )
            }
        }
    }
}

@Composable
private fun ShieldBannerCard(
    enabled: Boolean,
    blockedTotal: Int,
    hasAccess: Boolean,
    onToggle: (Boolean) -> Unit,
    onManageVip: () -> Unit
) {
    val context = LocalContext.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (enabled) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (enabled) "Quiet Shield: ON" else "Quiet Shield: OFF",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (enabled) "Only VIP apps (Calls, WhatsApp, SMS) notify • $blockedTotal filtered"
                            else "All notifications are allowed right now",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!hasAccess) {
                    Button(onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }) {
                        Text("Grant Notification Access")
                    }
                }
                OutlinedButton(onClick = onManageVip) {
                    Text("Manage VIP Apps")
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    value: String,
    subtitle: String,
    progress: Float
) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AlertCard(icon: ImageVector, title: String, body: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(body, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ChecklistCard(
    health: DeviceHealthInfo,
    onOpenApps: () -> Unit,
    onOpenStorage: () -> Unit
) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("What's Remaining", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            ChecklistRow(
                ok = health.storageUsedPercent < 85,
                text = if (health.storageUsedPercent >= 85) "Storage is ${health.storageUsedPercent}% full — clean old 60+ day files"
                else "Storage looks healthy (${health.storageUsedPercent}% used)",
                actionLabel = if (health.storageUsedPercent >= 85) "Clean" else null,
                onAction = onOpenStorage
            )
            ChecklistRow(
                ok = !health.needsReboot,
                text = if (health.needsReboot) "Phone hasn't been restarted in ${health.uptimeDays} days"
                else "Uptime is fresh (${health.uptimeDays}d)",
                actionLabel = null,
                onAction = {}
            )
            ChecklistRow(
                ok = health.hasUsageAccess,
                text = if (health.hasUsageAccess) "Heavy app tracking is active"
                else "Grant Usage Access to see heavy background apps",
                actionLabel = if (!health.hasUsageAccess) "Check" else null,
                onAction = onOpenApps
            )
        }
    }
}

@Composable
private fun ChecklistRow(ok: Boolean, text: String, actionLabel: String?, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
        if (actionLabel != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun ShieldTab(
    modifier: Modifier = Modifier,
    state: PhoneHelperUiState,
    onToggleShield: (Boolean) -> Unit,
    onToggleVip: (String, Boolean) -> Unit,
    onResetCounts: () -> Unit,
    onOpenNotifSettings: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filteredApps = remember(state.installedApps, query) {
        if (query.isBlank()) state.installedApps
        else state.installedApps.filter {
            it.appName.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ShieldBannerCard(
                enabled = state.isShieldEnabled,
                blockedTotal = state.blockedTotal,
                hasAccess = state.health?.hasNotificationAccess == true,
                onToggle = onToggleShield,
                onManageVip = {}
            )
        }

        if (state.topSenders.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Top Notification Senders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onResetCounts) { Text("Reset") }
                }
            }
            items(state.topSenders.take(6), key = { "sender_${it.packageName}" }) { sender ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sender.appName, fontWeight = FontWeight.Medium)
                            Text("${sender.count} notifications", style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { onOpenNotifSettings(sender.packageName) }) {
                            Text("Settings")
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("VIP Allowed Apps", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "VIP apps always ring & show notifications even when Quiet Shield is ON.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search installed apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true
            )
        }

        items(filteredApps, key = { "vip_${it.packageName}" }) { app ->
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.appName, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(app.packageName, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(
                        checked = app.isVip,
                        onCheckedChange = { onToggleVip(app.packageName, it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeavyAppsTab(
    modifier: Modifier = Modifier,
    state: PhoneHelperUiState,
    onOpenBatterySettings: (String) -> Unit,
    onOpenNotifSettings: (String) -> Unit
) {
    val context = LocalContext.current
    val hasAccess = state.health?.hasUsageAccess == true

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasAccess) {
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Usage Access Needed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Allow Usage Access so Phone Helper can list your heaviest apps from the last 24 hours.")
                        Button(onClick = {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }) {
                            Text("Grant Usage Access")
                        }
                    }
                }
            }
        } else {
            item {
                Text(
                    "Most Active Apps (Last 24 Hours)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(state.heavyApps, key = { it.packageName }) { app ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.appName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${app.foregroundMinutes} min active", style = MaterialTheme.typography.bodySmall)
                            }
                            if (app.isVip) {
                                Text("VIP", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { onOpenBatterySettings(app.packageName) }) {
                                Text("Battery / App Info")
                            }
                            OutlinedButton(onClick = { onOpenNotifSettings(app.packageName) }) {
                                Text("Notifications")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageTab(
    modifier: Modifier = Modifier,
    state: PhoneHelperUiState,
    onScan: () -> Unit,
    onDeleteClick: (OldStorageFile) -> Unit
) {
    val permissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_AUDIO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onScan()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Safe Storage Finder (60+ Days Old)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Finds files older than 60 days (>1 MB or .apk installers). Nothing is ever deleted automatically — you always confirm with a warning first.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = { permLauncher.launch(permissions) },
                        enabled = !state.isScanningFiles
                    ) {
                        if (state.isScanningFiles) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (state.isScanningFiles) "Scanning..." else "Scan 60+ Day Old Files")
                    }
                }
            }
        }

        if (state.hasScannedFiles && state.oldFiles.isEmpty()) {
            item {
                Text("No files older than 60 days (>1 MB) were found.", style = MaterialTheme.typography.bodyMedium)
            }
        }

        items(state.oldFiles, key = { it.id }) { file ->
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val sizeMb = file.sizeBytes / (1024f * 1024f)
                        Text(
                            String.format(Locale.US, "%.1f MB • %d days old • %s", sizeMb, file.ageDays, file.relativePath),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onDeleteClick(file) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeleteWarningDialog(
    file: OldStorageFile,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val sizeMb = file.sizeBytes / (1024f * 1024f)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Delete this old file?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("File: ${file.name}", fontWeight = FontWeight.SemiBold)
                Text(String.format(Locale.US, "Size: %.1f MB • Age: %d days old", sizeMb, file.ageDays))
                if (file.relativePath.isNotBlank()) {
                    Text("Folder: ${file.relativePath}", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Warning: Once deleted, this file cannot be recovered.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
