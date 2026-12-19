package com.example.taskorganizer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

/**
 * Short-lived UI state: it survives a configuration change, but is deliberately not persisted
 * when Android terminates the process. This keeps the PIN protection effective after a real app
 * restart while avoiding an unnecessary lock screen after rotating the phone.
 */
class UiSessionViewModel(hasPin: Boolean) : ViewModel() {
    var isUnlocked by mutableStateOf(!hasPin)
    var showOpening by mutableStateOf(true)
    internal var tomorrowReminder by mutableStateOf<TomorrowReminderRequest?>(null)
    private var pendingBackupExportPassword: CharArray? = null
    var pendingBackupImportProfile: String? = null
    var pendingBackupExportProfile: String? = null
    var pendingWorkCsvProfile: String? = null
    /** Survives the rotation that can happen while the document picker is open. */
    var pendingWorkCsv: Pair<String, String>? = null

    fun unlock() {
        isUnlocked = true
    }

    fun lock() {
        isUnlocked = false
    }

    fun setBackupExportPassword(password: CharArray) {
        pendingBackupExportPassword?.fill('\u0000')
        pendingBackupExportPassword = password
    }

    fun takeBackupExportPassword(): CharArray? = pendingBackupExportPassword.also {
        pendingBackupExportPassword = null
    }

    fun clearBackupExportPassword() {
        pendingBackupExportPassword?.fill('\u0000')
        pendingBackupExportPassword = null
    }

    override fun onCleared() {
        clearBackupExportPassword()
        super.onCleared()
    }
}

class UiSessionViewModelFactory(private val hasPin: Boolean) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        check(modelClass.isAssignableFrom(UiSessionViewModel::class.java))
        return UiSessionViewModel(hasPin) as T
    }
}
