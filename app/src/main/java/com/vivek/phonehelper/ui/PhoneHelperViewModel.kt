package com.vivek.phonehelper.ui

import android.app.Application
import android.content.IntentSender
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vivek.phonehelper.data.AppUsageEntry
import com.vivek.phonehelper.data.DeleteFileResult
import com.vivek.phonehelper.data.DeviceHealthInfo
import com.vivek.phonehelper.data.DeviceHealthRepository
import com.vivek.phonehelper.data.InstalledAppEntry
import com.vivek.phonehelper.data.OldStorageFile
import com.vivek.phonehelper.data.ShieldPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotificationSenderEntry(
    val packageName: String,
    val appName: String,
    val count: Int,
    val isVip: Boolean
)

data class PhoneHelperUiState(
    val health: DeviceHealthInfo? = null,
    val isShieldEnabled: Boolean = false,
    val blockedTotal: Int = 0,
    val topSenders: List<NotificationSenderEntry> = emptyList(),
    val heavyApps: List<AppUsageEntry> = emptyList(),
    val installedApps: List<InstalledAppEntry> = emptyList(),
    val oldFiles: List<OldStorageFile> = emptyList(),
    val isScanningFiles: Boolean = false,
    val hasScannedFiles: Boolean = false,
    val filePendingDelete: OldStorageFile? = null,
    val pendingDeleteSender: IntentSender? = null,
    val statusMessage: String? = null
)

class PhoneHelperViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = ShieldPreferences(application)
    private val repo = DeviceHealthRepository(application)

    private val _uiState = MutableStateFlow(PhoneHelperUiState())
    val uiState: StateFlow<PhoneHelperUiState> = _uiState.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch(Dispatchers.IO) {
            val health = repo.getDeviceHealth()
            val vipSet = prefs.getVipPackages()
            val heavyApps = repo.getHeavyAppsLast24Hours(vipSet)
            val installedApps = repo.getInstalledApps(vipSet)
            val topSenders = prefs.getTopNotificationCounts().map { (pkg, count) ->
                NotificationSenderEntry(
                    packageName = pkg,
                    appName = repo.resolveAppName(packageName = pkg),
                    count = count,
                    isVip = vipSet.contains(pkg)
                )
            }

            _uiState.update {
                it.copy(
                    health = health,
                    isShieldEnabled = prefs.isShieldEnabled,
                    blockedTotal = prefs.getBlockedTotal(),
                    topSenders = topSenders,
                    heavyApps = heavyApps,
                    installedApps = installedApps
                )
            }
        }
    }

    fun toggleShield(enabled: Boolean) {
        prefs.isShieldEnabled = enabled
        _uiState.update { it.copy(isShieldEnabled = enabled) }
    }

    fun toggleVip(packageName: String, makeVip: Boolean) {
        prefs.setVip(packageName, makeVip)
        refreshAll()
    }

    fun resetNotificationCounts() {
        prefs.resetNotificationCounts()
        refreshAll()
    }

    fun scanOldFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isScanningFiles = true) }
            val files = repo.scanOldFiles(minAgeDays = 60L)
            _uiState.update {
                it.copy(
                    oldFiles = files,
                    isScanningFiles = false,
                    hasScannedFiles = true
                )
            }
        }
    }

    fun requestDeleteFile(file: OldStorageFile) {
        _uiState.update { it.copy(filePendingDelete = file) }
    }

    fun cancelDeleteFile() {
        _uiState.update { it.copy(filePendingDelete = null) }
    }

    fun confirmDeleteFile() {
        val target = _uiState.value.filePendingDelete ?: return
        _uiState.update { it.copy(filePendingDelete = null) }
        viewModelScope.launch(Dispatchers.IO) {
            when (val result = repo.deleteFileSafely(target.uri)) {
                is DeleteFileResult.Deleted -> {
                    _uiState.update { state ->
                        state.copy(
                            oldFiles = state.oldFiles.filterNot { it.id == target.id },
                            statusMessage = "Deleted: ${target.name}"
                        )
                    }
                    refreshAll()
                }
                is DeleteFileResult.NeedsUserConfirmation -> {
                    _uiState.update { it.copy(pendingDeleteSender = result.intentSender) }
                }
                is DeleteFileResult.Failed -> {
                    _uiState.update { it.copy(statusMessage = result.reason) }
                }
            }
        }
    }

    fun onSystemDeleteConfirmed(success: Boolean) {
        _uiState.update {
            it.copy(
                pendingDeleteSender = null,
                statusMessage = if (success) "File deleted." else "Delete cancelled."
            )
        }
        if (success) {
            scanOldFiles()
            refreshAll()
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun openAppBatterySettings(packageName: String) {
        repo.openAppDetailsSettings(packageName)
    }

    fun openAppNotificationSettings(packageName: String) {
        repo.openAppNotificationSettings(packageName)
    }
}
