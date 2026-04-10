package com.fgomanager.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fgomanager.adb.FgoAdbService
import com.fgomanager.data.Account
import com.fgomanager.data.AccountRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val accounts: List<Account> = emptyList(),
    val isAdbConnected: Boolean = false,
    val isAdbPaired: Boolean = false,
    val savedAdbPort: Int = 0,
    val isLoading: Boolean = false,
    val loadingMessage: String = "",
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val switchProgressLog: List<String> = emptyList()
)

class MainViewModel(
    private val repo: AccountRepository,
    private val adb: FgoAdbService
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init { refresh() }

    // ─── Data ─────────────────────────────────────────────────────────────────

    fun refresh() {
        _uiState.update {
            it.copy(
                accounts = repo.getAll(),
                isAdbConnected = adb.isConnected(),
                isAdbPaired = repo.isAdbPaired(),
                savedAdbPort = repo.getAdbPort()
            )
        }
    }

    fun addAccount(account: Account) {
        repo.save(account)
        refresh()
    }

    fun updateAccount(account: Account) {
        repo.save(account)
        refresh()
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            if (adb.isConnected()) adb.deleteBackup(accountId)
            repo.delete(accountId)
            refresh()
        }
    }

    fun clearError() = _uiState.update { it.copy(errorMessage = null) }
    fun clearSuccess() = _uiState.update { it.copy(successMessage = null) }

    // ─── ADB ──────────────────────────────────────────────────────────────────

    fun pairAdb(host: String, pairingPort: Int, code: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadingMessage = "Pairing dengan ADB...") }
            val result = adb.pairWithCode(host, pairingPort, code)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isAdbPaired = result.isSuccess,
                    errorMessage = if (result.isFailure) "Pairing gagal: ${result.exceptionOrNull()?.message}" else null,
                    successMessage = if (result.isSuccess) "✅ Pairing berhasil!" else null
                )
            }
        }
    }

    fun connectAdb(port: Int) {
        repo.saveAdbPort(port)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadingMessage = "Menghubungkan ADB...") }
            val result = adb.connect(port = port)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isAdbConnected = result.isSuccess,
                    savedAdbPort = port,
                    errorMessage = if (result.isFailure) "Koneksi gagal: ${result.exceptionOrNull()?.message}" else null,
                    successMessage = if (result.isSuccess) "✅ ADB terkoneksi!" else null
                )
            }
        }
    }

    fun disconnectAdb() {
        adb.disconnect()
        _uiState.update { it.copy(isAdbConnected = false) }
    }

    // ─── Account Operations ───────────────────────────────────────────────────

    fun backupAccount(account: Account) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadingMessage = "Backup ${account.name}...") }
            val result = adb.backupCurrentAccount(account.id)
            if (result.isSuccess) {
                repo.markBackupDone(account.id)
                refresh()
                _uiState.update {
                    it.copy(isLoading = false, successMessage = "✅ Backup ${account.name} selesai!")
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "❌ Backup gagal: ${result.exceptionOrNull()?.message}"
                    )
                }
            }
        }
    }

    fun switchToAccount(targetAccount: Account) {
        val currentAccount = repo.getAll().find { it.isActive }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    switchProgressLog = listOf("🔄 Memulai proses switch akun...")
                )
            }

            val result = adb.switchAccount(
                currentAccount = currentAccount,
                targetAccount = targetAccount,
                onProgress = { msg ->
                    _uiState.update { state ->
                        state.copy(
                            loadingMessage = msg,
                            switchProgressLog = state.switchProgressLog + msg
                        )
                    }
                }
            )

            if (result.isSuccess) {
                repo.setActive(targetAccount.id)
                refresh()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = "✅ Switch ke '${targetAccount.name}' berhasil!",
                        switchProgressLog = it.switchProgressLog + "✅ Selesai!"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Switch gagal",
                        switchProgressLog = it.switchProgressLog + "❌ ${result.exceptionOrNull()?.message}"
                    )
                }
            }
        }
    }

    fun clearSwitchLog() = _uiState.update { it.copy(switchProgressLog = emptyList()) }

    // ─── Factory ──────────────────────────────────────────────────────────────

    class Factory(
        private val repo: AccountRepository,
        private val adb: FgoAdbService
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(repo, adb) as T
    }
}
