package com.fgomanager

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
    val activeAccountId: String? = null,
    val isAdbConnected: Boolean = false,
    val isLoading: Boolean = false,
    val progressMessage: String = "",
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class MainViewModel(
    private val repo: AccountRepository,
    private val adbService: FgoAdbService
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repo.accounts.collect { accounts ->
                _uiState.update { it.copy(accounts = accounts) }
            }
        }
        viewModelScope.launch {
            repo.activeAccountId.collect { id ->
                _uiState.update { it.copy(activeAccountId = id) }
            }
        }
    }

    // ─── ADB ─────────────────────────────────────────────────────────────────

    fun connectAdb(host: String, port: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = adbService.connect(host, port)
            result.onSuccess {
                repo.saveAdbConfig(host, port)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isAdbConnected = true,
                        successMessage = "ADB berhasil terhubung di port $port"
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isAdbConnected = false,
                        errorMessage = "Gagal konek ADB: ${e.message}"
                    )
                }
            }
        }
    }

    fun pairAdb(host: String, pairingPort: Int, code: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = adbService.pairWithCode(host, pairingPort, code)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = "Pairing berhasil! Sekarang masukkan port koneksi."
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Pairing gagal: ${e.message}"
                    )
                }
            }
        }
    }

    fun disconnectAdb() {
        adbService.disconnect()
        _uiState.update { it.copy(isAdbConnected = false) }
    }

    // ─── Switch Account ───────────────────────────────────────────────────────

    fun switchAccount(targetAccount: Account) {
        viewModelScope.launch {
            val currentId = _uiState.value.activeAccountId
            val currentAccount = currentId?.let { repo.getAccountById(it) }

            _uiState.update { it.copy(isLoading = true, errorMessage = null, progressMessage = "") }

            val result = adbService.switchAccount(
                currentAccount = currentAccount,
                targetAccount = targetAccount,
                onProgress = { msg ->
                    _uiState.update { it.copy(progressMessage = msg) }
                }
            )

            result.onSuccess {
                repo.setActiveAccount(targetAccount.id)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        progressMessage = "",
                        successMessage = "Berhasil switch ke akun: ${targetAccount.name}"
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        progressMessage = "",
                        errorMessage = e.message ?: "Switch akun gagal"
                    )
                }
            }
        }
    }

    fun backupAccount(accountId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = adbService.backupCurrentAccount(accountId)
            result.onSuccess {
                _uiState.update {
                    it.copy(isLoading = false, successMessage = "Backup berhasil disimpan")
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Backup gagal: ${e.message}")
                }
            }
        }
    }

    // ─── Account CRUD ─────────────────────────────────────────────────────────

    fun addAccount(name: String, description: String) {
        val account = Account(name = name, description = description)
        repo.addAccount(account)
    }

    fun updateAccount(account: Account) = repo.updateAccount(account)

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            adbService.deleteBackup(accountId)
            repo.deleteAccount(accountId)
        }
    }

    // ─── Utility ─────────────────────────────────────────────────────────────

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    // ─── Factory ─────────────────────────────────────────────────────────────

    class Factory(
        private val repo: AccountRepository,
        private val adbService: FgoAdbService
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(repo, adbService) as T
    }
}
