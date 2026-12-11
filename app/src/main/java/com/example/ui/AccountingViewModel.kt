package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AdminEntity
import com.example.data.local.AppSettingsEntity
import com.example.data.local.AuditLogEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentAllocationEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.PaymentMode
import com.example.data.local.PurchaseBillEntity
import com.example.data.repository.AccountingRepository
import com.example.data.repository.AccountingSnapshot
import com.example.util.BackupRestoreManager
import com.example.util.BillAllocationDraft
import com.example.util.BillOcrProcessor
import com.example.util.OcrBillResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed class AuthUiState {
    data object Loading : AuthUiState()
    data object NeedsInitialAdminSetup : AuthUiState()
    data class Locked(val admin: AdminEntity) : AuthUiState()
    data class Authenticated(val admin: AdminEntity) : AuthUiState()
}

@OptIn(ExperimentalCoroutinesApi::class)
class AccountingViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AccountingRepository(application.applicationContext)

    private val dbReloadTrigger = MutableStateFlow(0)

    private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.Loading)
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    val settings: StateFlow<AppSettingsEntity> = dbReloadTrigger
        .flatMapLatest { repository.observeSettings() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettingsEntity())

    val snapshot: StateFlow<AccountingSnapshot> = dbReloadTrigger
        .flatMapLatest { repository.observeSnapshot() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountingSnapshot())

    val auditLogs: StateFlow<List<AuditLogEntity>> = dbReloadTrigger
        .flatMapLatest { repository.observeAuditLogs() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        loadAdminState()
    }

    private fun loadAdminState() {
        viewModelScope.launch {
            val admin = repository.getAdmin()
            _authState.value = if (admin == null) {
                AuthUiState.NeedsInitialAdminSetup
            } else {
                AuthUiState.Locked(admin)
            }
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun setupAdmin(username: String, password: String, confirmPassword: String, optionalPin: String) {
        viewModelScope.launch {
            _authError.value = null
            if (username.isBlank()) {
                _authError.value = "Admin username is required."
                return@launch
            }
            if (password.length < 4) {
                _authError.value = "Password must be at least 4 characters."
                return@launch
            }
            if (password != confirmPassword) {
                _authError.value = "Passwords do not match."
                return@launch
            }
            if (optionalPin.isNotBlank() && (optionalPin.length != 4 || !optionalPin.all { it.isDigit() })) {
                _authError.value = "PIN must be exactly 4 digits."
                return@launch
            }
            val res = repository.createInitialAdmin(username, password, optionalPin.ifBlank { null })
            if (res.isSuccess) {
                val admin = repository.getAdmin()
                if (admin != null) {
                    _authState.value = AuthUiState.Authenticated(admin)
                }
            } else {
                _authError.value = res.exceptionOrNull()?.message ?: "Failed to create admin account."
            }
        }
    }

    fun loginWithPassword(username: String, password: String) {
        viewModelScope.launch {
            _authError.value = null
            val ok = repository.verifyAdminLogin(username, password)
            if (ok) {
                val admin = repository.getAdmin()
                if (admin != null) {
                    _authState.value = AuthUiState.Authenticated(admin)
                }
            } else {
                _authError.value = "Invalid admin username or password."
            }
        }
    }

    fun loginWithPin(pin: String) {
        viewModelScope.launch {
            _authError.value = null
            val ok = repository.verifyAdminPin(pin)
            if (ok) {
                val admin = repository.getAdmin()
                if (admin != null) {
                    _authState.value = AuthUiState.Authenticated(admin)
                }
            } else {
                _authError.value = "Incorrect 4-digit PIN."
            }
        }
    }

    fun loginWithBiometricSuccess() {
        viewModelScope.launch {
            _authError.value = null
            repository.recordBiometricUnlock()
            val admin = repository.getAdmin()
            if (admin != null) {
                _authState.value = AuthUiState.Authenticated(admin)
            }
        }
    }

    fun lockApp() {
        viewModelScope.launch {
            val admin = repository.getAdmin()
            _authError.value = null
            _authState.value = if (admin != null) AuthUiState.Locked(admin) else AuthUiState.NeedsInitialAdminSetup
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmNewPassword: String, onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            if (newPassword != confirmNewPassword) {
                onDone(false, "New passwords do not match.")
                return@launch
            }
            val result = repository.changeAdminPassword(currentPassword, newPassword)
            if (result.isSuccess) {
                refreshAuthenticatedAdmin()
                _messages.emit("Admin password updated successfully.")
                onDone(true, "Password updated.")
            } else {
                onDone(false, result.exceptionOrNull()?.message ?: "Could not update password.")
            }
        }
    }

    fun updatePin(newPin: String?, enabled: Boolean, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val result = repository.updatePin(newPin, enabled)
            if (result.isSuccess) {
                refreshAuthenticatedAdmin()
                _messages.emit(if (enabled) "App PIN lock enabled." else "App PIN lock disabled.")
                onDone(true, "Updated")
            } else {
                val msg = result.exceptionOrNull()?.message ?: "Could not update PIN."
                _messages.emit(msg)
                onDone(false, msg)
            }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBiometricEnabled(enabled)
            refreshAuthenticatedAdmin()
            _messages.emit(if (enabled) "Biometric unlock enabled." else "Biometric unlock disabled.")
        }
    }

    private suspend fun refreshAuthenticatedAdmin() {
        val admin = repository.getAdmin()
        if (admin != null && _authState.value is AuthUiState.Authenticated) {
            _authState.value = AuthUiState.Authenticated(admin)
        }
    }

    // --- Settings ---

    fun setLanguage(languageCode: String) {
        viewModelScope.launch {
            repository.updateLanguage(languageCode)
        }
    }

    fun setThemeMode(themeMode: String) {
        viewModelScope.launch {
            repository.updateThemeMode(themeMode)
        }
    }

    // --- Parties ---

    fun saveParty(party: PartyEntity, onSuccess: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.saveParty(party)
            if (res.isSuccess) {
                val id = res.getOrThrow()
                _messages.emit(if (party.id == 0L) "Party added." else "Party updated.")
                onSuccess(id)
            } else {
                _messages.emit(res.exceptionOrNull()?.message ?: "Could not save party.")
            }
        }
    }

    fun deleteParty(party: PartyEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.deleteParty(party)
            if (res.isSuccess) {
                _messages.emit("Party deleted.")
                onDeleted()
            } else {
                _messages.emit(res.exceptionOrNull()?.message ?: "Cannot delete party.")
            }
        }
    }

    // --- Purchase Bills & OCR ---

    suspend fun runOcrOnFile(file: File): Result<OcrBillResult> {
        return BillOcrProcessor.extractBillFromImageFile(
            context = getApplication(),
            imageFile = file,
            existingParties = snapshot.value.parties
        )
    }

    fun savePurchaseBill(
        bill: PurchaseBillEntity,
        initialPaidPaise: Long = 0L,
        initialPaymentMode: String = PaymentMode.CASH,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.savePurchaseBill(bill, initialPaidPaise, initialPaymentMode)
            if (res.isSuccess) {
                _messages.emit(if (bill.id == 0L) "Purchase bill saved." else "Purchase bill updated.")
                onSuccess()
            } else {
                _messages.emit(res.exceptionOrNull()?.message ?: "Could not save purchase bill.")
            }
        }
    }

    fun deletePurchaseBill(bill: PurchaseBillEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.deletePurchaseBill(bill)
            if (res.isSuccess) {
                _messages.emit("Purchase bill deleted.")
                onDeleted()
            } else {
                _messages.emit(res.exceptionOrNull()?.message ?: "Could not delete purchase bill.")
            }
        }
    }

    // --- Payments & Allocations ---

    suspend fun loadAllocationsForPayment(paymentId: Long): List<PaymentAllocationEntity> {
        return repository.getAllocationsForPayment(paymentId)
    }

    fun savePayment(
        payment: PaymentEntity,
        allocations: List<BillAllocationDraft>,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.savePaymentWithAllocations(payment, allocations)
            if (res.isSuccess) {
                _messages.emit(if (payment.id == 0L) "Payment saved." else "Payment updated.")
                onSuccess()
            } else {
                _messages.emit(res.exceptionOrNull()?.message ?: "Could not save payment.")
            }
        }
    }

    fun deletePayment(payment: PaymentEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.deletePayment(payment)
            if (res.isSuccess) {
                _messages.emit("Payment deleted.")
                onDeleted()
            } else {
                _messages.emit(res.exceptionOrNull()?.message ?: "Could not delete payment.")
            }
        }
    }

    // --- Backup & Restore ---

    fun exportBackup(destinationUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = BackupRestoreManager.createBackupZip(getApplication(), destinationUri)
            if (res.isSuccess) {
                val info = res.getOrThrow()
                repository.updateLastBackupTimestamp(info.timestamp, "BACKUP")
                dbReloadTrigger.value++
                _messages.emit("Backup exported successfully (${info.filesIncluded} files).")
            } else {
                _messages.emit(res.exceptionOrNull()?.message ?: "Backup export failed.")
            }
            _isBusy.value = false
        }
    }

    fun restoreBackup(sourceUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = BackupRestoreManager.restoreBackupZip(getApplication(), sourceUri)
            if (res.isSuccess) {
                val info = res.getOrThrow()
                repository.updateLastBackupTimestamp(info.timestamp, "RESTORE")
                dbReloadTrigger.value++
                refreshAuthenticatedAdmin()
                _messages.emit("Database & images restored (${info.filesIncluded} files).")
            } else {
                _messages.emit(res.exceptionOrNull()?.message ?: "Restore failed.")
            }
            _isBusy.value = false
        }
    }

    fun emitMessage(message: String) {
        viewModelScope.launch {
            _messages.emit(message)
        }
    }
}
