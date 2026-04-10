package com.fgomanager.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class AccountRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("fgo_manager_prefs", Context.MODE_PRIVATE)

    private val _accounts = MutableStateFlow<List<Account>>(emptyList())
    val accounts: StateFlow<List<Account>> = _accounts.asStateFlow()

    private val _activeAccountId = MutableStateFlow<String?>(null)
    val activeAccountId: StateFlow<String?> = _activeAccountId.asStateFlow()

    init {
        loadAccounts()
        _activeAccountId.value = prefs.getString(KEY_ACTIVE_ACCOUNT, null)
    }

    // ─── Account CRUD ────────────────────────────────────────────────────────

    private fun loadAccounts() {
        val json = prefs.getString(KEY_ACCOUNTS, "[]") ?: "[]"
        val arr = JSONArray(json)
        val list = mutableListOf<Account>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                Account(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    description = obj.optString("description", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }
        _accounts.value = list
    }

    private fun saveAccounts() {
        val arr = JSONArray()
        _accounts.value.forEach { acc ->
            arr.put(JSONObject().apply {
                put("id", acc.id)
                put("name", acc.name)
                put("description", acc.description)
                put("createdAt", acc.createdAt)
            })
        }
        prefs.edit().putString(KEY_ACCOUNTS, arr.toString()).apply()
    }

    fun addAccount(account: Account) {
        _accounts.value = _accounts.value + account
        saveAccounts()
    }

    fun updateAccount(account: Account) {
        _accounts.value = _accounts.value.map { if (it.id == account.id) account else it }
        saveAccounts()
    }

    fun deleteAccount(accountId: String) {
        _accounts.value = _accounts.value.filter { it.id != accountId }
        if (_activeAccountId.value == accountId) {
            setActiveAccount(null)
        }
        saveAccounts()
    }

    fun getAccountById(id: String): Account? = _accounts.value.find { it.id == id }

    fun setActiveAccount(accountId: String?) {
        _activeAccountId.value = accountId
        prefs.edit().putString(KEY_ACTIVE_ACCOUNT, accountId).apply()
    }

    // ─── ADB Keys ────────────────────────────────────────────────────────────

    fun getAdbPublicKey(): String? = prefs.getString(KEY_ADB_PUBLIC, null)
    fun getAdbPrivateKey(): String? = prefs.getString(KEY_ADB_PRIVATE, null)

    fun saveAdbKeys(publicKey: String, privateKey: String) {
        prefs.edit()
            .putString(KEY_ADB_PUBLIC, publicKey)
            .putString(KEY_ADB_PRIVATE, privateKey)
            .apply()
    }

    fun isAdbPaired(): Boolean = prefs.getBoolean(KEY_ADB_PAIRED, false)
    fun setAdbPaired(paired: Boolean) = prefs.edit().putBoolean(KEY_ADB_PAIRED, paired).apply()

    fun getAdbHost(): String = prefs.getString(KEY_ADB_HOST, "localhost") ?: "localhost"
    fun getAdbPort(): Int = prefs.getInt(KEY_ADB_PORT, 0)

    fun saveAdbConfig(host: String, port: Int) {
        prefs.edit()
            .putString(KEY_ADB_HOST, host)
            .putInt(KEY_ADB_PORT, port)
            .apply()
    }

    companion object {
        private const val KEY_ACCOUNTS = "accounts"
        private const val KEY_ACTIVE_ACCOUNT = "active_account"
        private const val KEY_ADB_PUBLIC = "adb_public_key"
        private const val KEY_ADB_PRIVATE = "adb_private_key"
        private const val KEY_ADB_PAIRED = "adb_paired"
        private const val KEY_ADB_HOST = "adb_host"
        private const val KEY_ADB_PORT = "adb_port"
    }
}
