package com.fgomanager.data

import java.util.UUID

/**
 * Model data untuk satu akun FGO.
 * @param id           UUID unik, dipakai sebagai nama folder backup
 * @param name         Label bebas (misal: "Main Acc", "Reroll 1")
 * @param transferCode Kode transfer/bind dari game
 * @param password     Password akun (4+ karakter)
 * @param notes        Catatan bebas (Servant terbaik, dll.)
 * @param hasBackup    True jika folder D731 sudah pernah di-backup
 * @param lastBackup   Timestamp backup terakhir (ms)
 * @param isActive     Akun yang sedang aktif di device
 */
data class Account(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val transferCode: String = "",
    val password: String = "",
    val notes: String = "",
    val hasBackup: Boolean = false,
    val lastBackup: Long = 0L,
    val isActive: Boolean = false
)
