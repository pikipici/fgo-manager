package com.fgomanager.data

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Penyimpanan akun berbasis SharedPreferences + Gson.
 * Tidak memerlukan Room/SQLite untuk use case sederhana ini.
 */
class AccountRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("fgo_accounts", Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        private const val KEY_ACCOUNTS = "accounts_list"
        private const val KEY_ACTIVE_ID = "active_account_id"
        private const val KEY_ADB_PORT = "adb_port"
        private const val KEY_ADB_PAIRED = "adb_is_paired"
        private const val KEY_ADB_PUBLIC_KEY = "adb_public_key"
        private const val KEY_ADB_PRIVATE_KEY = "adb_private_key"
    }

    // ─── CRUD Akun ────────────────────────────────────────────────────────────

    fun getAll(): List<Account> {
        val json = prefs.getString(KEY_ACCOUNTS, "[]") ?: "[]"
        val type = object : TypeToken<List<Account>>() {}.type
        return gson.fromJson(json, type) ?: emptyList()
    }

    fun getById(id: String): Account? = getAll().find { it.id == id }

    fun save(account: Account) {
        val list = getAll().toMutableList()
        val idx = list.indexOfFirst { it.id == account.id }
        if (idx >= 0) list[idx] = account else list.add(account)
        persist(list)
    }

    fun delete(id: String) {
        persist(getAll().filter { it.id != id })
        if (getActiveId() == id) clearActive()
    }

    fun setActive(id: String) {
        // tandai isActive di semua akun
        val list = getAll().map { it.copy(isActive = it.id == id) }
        persist(list)
        prefs.edit().putString(KEY_ACTIVE_ID, id).apply()
    }

    fun getActiveId(): String? = prefs.getString(KEY_ACTIVE_ID, null)

    fun markBackupDone(id: String) {
        getById(id)?.let { save(it.copy(hasBackup = true, lastBackup = System.currentTimeMillis())) }
    }

    private fun clearActive() {
        prefs.edit().remove(KEY_ACTIVE_ID).apply()
        persist(getAll().map { it.copy(isActive = false) })
    }

    private fun persist(list: List<Account>) {
        prefs.edit().putString(KEY_ACCOUNTS, gson.toJson(list)).apply()
    }

    // ─── Pengaturan ADB ───────────────────────────────────────────────────────

    fun saveAdbPort(port: Int) = prefs.edit().putInt(KEY_ADB_PORT, port).apply()
    fun getAdbPort(): Int = prefs.getInt(KEY_ADB_PORT, 0)

    fun setAdbPaired(paired: Boolean) = prefs.edit().putBoolean(KEY_ADB_PAIRED, paired).apply()
    fun isAdbPaired(): Boolean = prefs.getBoolean(KEY_ADB_PAIRED, false)

    fun saveAdbKeys(publicKey: String, privateKey: String) {
        prefs.edit()
            .putString(KEY_ADB_PUBLIC_KEY, publicKey)
            .putString(KEY_ADB_PRIVATE_KEY, privateKey)
            .apply()
    }

    fun getAdbPublicKey(): String? = prefs.getString(KEY_ADB_PUBLIC_KEY, null)
    fun getAdbPrivateKey(): String? = prefs.getString(KEY_ADB_PRIVATE_KEY, null)

    fun resetAdb() {
        prefs.edit()
            .remove(KEY_ADB_PORT)
            .remove(KEY_ADB_PAIRED)
            .remove(KEY_ADB_PUBLIC_KEY)
            .remove(KEY_ADB_PRIVATE_KEY)
            .apply()
    }
}
