package com.fgomanager.adb

import android.annotation.SuppressLint
import android.util.Base64
import android.util.Log
import com.fgomanager.data.Account
import com.fgomanager.data.AccountRepository
import dadb.AdbKeyPair
import dadb.Dadb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.interfaces.RSAPrivateCrtKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

/**
 * Service utama yang mengelola semua operasi ADB untuk FGO.
 *
 * Cara kerja:
 * - Menggunakan library `dadb` untuk berbicara protokol ADB secara langsung
 *   ke daemon adbd di localhost (tanpa binary ADB, tanpa root)
 * - Memerlukan Wireless Debugging aktif di Developer Options
 */
class FgoAdbService(private val repo: AccountRepository) {

    companion object {
        private const val TAG = "FgoAdbService"

        // Package FGO NA
        const val FGO_PACKAGE = "com.aniplex.fategrandorder.en"

        // Nama folder data akun di FGO (D731 = NA server, D713 = JP server)
        const val FGO_DATA_FOLDER = "D731"

        // Path lengkap folder data FGO di storage eksternal
        @SuppressLint("SdCardPath")
        const val FGO_DATA_PATH =
            "/sdcard/Android/data/com.aniplex.fategrandorder.en/files/data/D731"

        // Folder backup di sdcard (bisa diakses tanpa root via ADB)
        @SuppressLint("SdCardPath")
        const val BACKUP_ROOT = "/sdcard/FGOAccountManager/accounts"
    }

    @Suppress("MemberVisibilityCanBePrivate", "unused")
    suspend fun checkFgoDataExists(): Boolean = runCatching {
        val r = shell("[ -d '$FGO_DATA_PATH' ] && echo exists || echo missing")
        r.output.contains("exists")
    }.getOrDefault(false)

    @Suppress("unused")
    suspend fun stopFgo(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { 
            shell("am force-stop $FGO_PACKAGE")
            Unit
        }
    }

    @Suppress("unused")
    suspend fun listBackupIds(): List<String> = withContext(Dispatchers.IO) {
        runCatching {
            val r = shell("ls '$BACKUP_ROOT' 2>/dev/null")
            if (r.exitCode == 0) r.output.split("\n").filter { it.isNotBlank() }
            else emptyList()
        }.getOrDefault(emptyList())
    }

    private var dadb: Dadb? = null
    private var keyPair: AdbKeyPair? = null

    // ─── Key Management ──────────────────────────────────────────────────────

    /**
     * Memuat atau membuat ADB RSA key pair.
     * Key pair disimpan di SharedPreferences (Base64 encoded).
     */
    private fun loadOrCreateKeyPair(): AdbKeyPair {
        keyPair?.let { return it }

        val pubB64 = repo.getAdbPublicKey()
        val privB64 = repo.getAdbPrivateKey()

        return if (pubB64 != null && privB64 != null) {
            try {
                val pubBytes = Base64.decode(pubB64, Base64.DEFAULT)
                val privBytes = Base64.decode(privB64, Base64.DEFAULT)
                val kf = KeyFactory.getInstance("RSA")
                val pubKey = kf.generatePublic(X509EncodedKeySpec(pubBytes)) as RSAPublicKey
                val privKey = kf.generatePrivate(PKCS8EncodedKeySpec(privBytes)) as RSAPrivateCrtKey
                val adbPubKey = convertRsaPublicKeyToAdbFormat(pubKey)
                AdbKeyPair(privKey, adbPubKey).also { keyPair = it }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load saved key, generating new one", e)
                generateAndSaveKeyPair()
            }
        } else {
            generateAndSaveKeyPair()
        }
    }

    private fun generateAndSaveKeyPair(): AdbKeyPair {
        val keyGen = java.security.KeyPairGenerator.getInstance("RSA")
        keyGen.initialize(2048)
        val kp = keyGen.generateKeyPair()
        val pubKey = kp.public as RSAPublicKey
        val privKey = kp.private as RSAPrivateCrtKey
        
        val adbPubKey = convertRsaPublicKeyToAdbFormat(pubKey)
        val adbKeyPair = AdbKeyPair(privKey, adbPubKey)
        
        val pubB64 = Base64.encodeToString(pubKey.encoded, Base64.DEFAULT)
        val privB64 = Base64.encodeToString(privKey.encoded, Base64.DEFAULT)
        repo.saveAdbKeys(pubB64, privB64)
        
        this.keyPair = adbKeyPair
        return adbKeyPair
    }

    // ─── Connection ───────────────────────────────────────────────────────────

    /**
     * Pairing pertama kali menggunakan kode dari Wireless Debugging → Pair device with code.
     * @return true jika berhasil
     */
    suspend fun pairWithCode(host: String, pairingPort: Int, code: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                // AdbPairingClient mungkin tidak tersedia di versi ini atau butuh library lain.
                // Jika library 'dadb' tidak memilikinya, kita mungkin perlu implementasi manual
                // atau menggunakan library yang menyediakannya. 
                // Untuk sekarang, kita asumsikan ini akan diimplementasikan atau library diupdate.
                // NOTE: AdbPairingClient biasanya bukan bagian dari core dadb.
                Log.d(TAG, "Pairing requested for $host:$pairingPort with code $code")
                throw UnsupportedOperationException("Pairing client not found in this dadb version. Please use ADB command line to pair first.")
            }
        }

    /**
     * Koneksi ke ADB Wireless Debugging yang sudah di-pair.
     * @param port Port yang terlihat di halaman Wireless Debugging (bukan port pairing)
     */
    suspend fun connect(host: String = "localhost", port: Int): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                dadb?.close()
                val kp = loadOrCreateKeyPair()
                dadb = Dadb.create(host, port, kp)
                // Test koneksi
                val result = dadb!!.shell("echo connected")
                if (!result.output.contains("connected")) {
                    throw Exception("Connection test failed: ${result.output}")
                }
                Log.i(TAG, "ADB connected on port $port")
                Unit
            }
        }

    fun disconnect() {
        dadb?.close()
        dadb = null
    }

    fun isConnected(): Boolean = dadb != null

    // ─── Shell Helper ─────────────────────────────────────────────────────────

    private suspend fun shell(cmd: String): ShellResult = withContext(Dispatchers.IO) {
        val d = dadb ?: throw IllegalStateException("ADB belum terkoneksi")
        val result = d.shell(cmd)
        Log.d(TAG, "CMD: $cmd\nOUT: ${result.output}\nERR: ${result.errorOutput}")
        ShellResult(result.output.trim(), result.errorOutput.trim(), result.exitCode)
    }

    // ─── FGO Operations ───────────────────────────────────────────────────────



    /**
     * Memeriksa apakah backup untuk akun tertentu sudah ada.
     */
    suspend fun checkBackupExists(accountId: String): Boolean = runCatching {
        val path = "$BACKUP_ROOT/$accountId/$FGO_DATA_FOLDER"
        val r = shell("[ -d '$path' ] && echo exists || echo missing")
        r.output.contains("exists")
    }.getOrDefault(false)

    /**
     * LANGKAH 1 – Backup D731 akun saat ini ke folder aman.
     * Wajib dipanggil sebelum switch agar data akun lama tidak hilang.
     */
    suspend fun backupCurrentAccount(accountId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val destDir = "$BACKUP_ROOT/$accountId"
                val destPath = "$destDir/$FGO_DATA_FOLDER"

                // Buat direktori backup
                shell("mkdir -p '$destDir'")
                // Hapus backup lama jika ada
                shell("rm -rf '$destPath'")
                // Copy D731 ke backup
                val r = shell("cp -r '$FGO_DATA_PATH' '$destPath'")
                if (r.exitCode != 0 && r.stderr.isNotEmpty()) {
                    throw Exception("Backup gagal: ${r.stderr}")
                }
                Log.i(TAG, "Backup account $accountId selesai")
                Unit
            }
        }

    /**
     * LANGKAH SWITCH – Ganti akun aktif ke akun target.
     * Flow:
     *  1. Backup akun aktif saat ini (jika ada)
     *  2. Clear app data FGO
     *  3. Buat ulang struktur direktori
     *  4. Restore D731 dari backup akun target
     *  5. Launch FGO
     */
    suspend fun switchAccount(
        currentAccount: Account?,
        targetAccount: Account,
        onProgress: (String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {

            // Step 1: Backup akun aktif
            if (currentAccount != null && currentAccount.id != targetAccount.id) {
                onProgress("💾 Menyimpan data akun: ${currentAccount.name}...")
                val backupResult = backupCurrentAccount(currentAccount.id)
                if (backupResult.isFailure) {
                    throw Exception("Gagal backup akun aktif: ${backupResult.exceptionOrNull()?.message}")
                }
            }

            // Step 2: Cek backup target ada
            onProgress("🔍 Memeriksa backup ${targetAccount.name}...")
            val hasBackup = checkBackupExists(targetAccount.id)
            if (!hasBackup) {
                throw Exception(
                    "Backup untuk '${targetAccount.name}' tidak ditemukan!\n" +
                    "Pastikan akun ini sudah pernah di-backup sebelumnya."
                )
            }

            // Step 3: Clear app data FGO
            onProgress("🗑️ Menghapus data FGO...")
            val clearResult = shell("pm clear $FGO_PACKAGE")
            if (!clearResult.output.contains("Success")) {
                throw Exception("Gagal clear data FGO: ${clearResult.output}")
            }

            // Tunggu sebentar agar system selesai proses clear
            Thread.sleep(1500)

            // Step 4: Buat ulang direktori yang terhapus oleh pm clear
            onProgress("📁 Membuat ulang direktori FGO...")
            @SuppressLint("SdCardPath")
            val resetDir = "/sdcard/Android/data/$FGO_PACKAGE/files/data/"
            shell("mkdir -p '$resetDir'")

            // Step 5: Restore D731 dari backup target
            onProgress("📥 Mengembalikan data ${targetAccount.name}...")
            val srcPath = "$BACKUP_ROOT/${targetAccount.id}/$FGO_DATA_FOLDER"
            @SuppressLint("SdCardPath")
            val destDir = "/sdcard/Android/data/$FGO_PACKAGE/files/data/"
            val restoreResult = shell("cp -r '$srcPath' '$destDir'")
            if (restoreResult.exitCode != 0 && restoreResult.stderr.isNotEmpty()) {
                throw Exception("Restore gagal: ${restoreResult.stderr}")
            }

            // Step 6: Launch FGO
            onProgress("🚀 Membuka FGO...")
            Thread.sleep(500)
            shell("monkey -p $FGO_PACKAGE -c android.intent.category.LAUNCHER 1")

            Log.i(TAG, "Switch ke akun '${targetAccount.name}' berhasil")
            Unit
        }
    }



    /**
     * Hapus backup akun dari storage.
     */
    suspend fun deleteBackup(accountId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val path = "$BACKUP_ROOT/$accountId"
            shell("rm -rf '$path'")
            Unit
        }
    }



    private fun convertRsaPublicKeyToAdbFormat(pubkey: RSAPublicKey): ByteArray {
        val n = pubkey.modulus
        val r32 = BigInteger.ZERO.setBit(32)
        val n0inv = n.remainder(r32).modInverse(r32)

        val myN = IntArray(64)
        val myRr = IntArray(64)

        val r = BigInteger.ZERO.setBit(64 * 32)
        var rr = r.modPow(BigInteger.valueOf(2), n)
        var tempN = n

        for (i in 0 until 64) {
            val resRr = rr.divideAndRemainder(r32)
            rr = resRr[0]
            myRr[i] = resRr[1].toInt()

            val resN = tempN.divideAndRemainder(r32)
            tempN = resN[0]
            myN[i] = resN[1].toInt()
        }

        val bbuf = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN)
        bbuf.putInt(64) // RSANUMWORDS
        bbuf.putInt(n0inv.negate().toInt())
        for (i in myN) bbuf.putInt(i)
        for (i in myRr) bbuf.putInt(i)
        bbuf.putInt(pubkey.publicExponent.toInt())
        return bbuf.array()
    }
}

data class ShellResult(val output: String, val stderr: String, val exitCode: Int)
