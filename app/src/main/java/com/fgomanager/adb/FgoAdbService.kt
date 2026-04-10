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
 *
 * CATATAN PAIRING:
 * - Library dadb tidak mendukung ADB pairing protocol (SPAKE2+TLS).
 * - Saat pertama kali connect, perangkat akan menampilkan popup
 *   "Izinkan debugging USB?" – klik OK untuk otorisasi permanen.
 * - Tombol Pair di UI hanya menyimpan status; otorisasi real terjadi saat connect.
 */
class FgoAdbService(private val repo: AccountRepository) {

    companion object {
        private const val TAG = "FgoAdbService"

        const val FGO_PACKAGE = "com.aniplex.fategrandorder.en"
        const val FGO_DATA_FOLDER = "D731"

        @SuppressLint("SdCardPath")
        const val FGO_DATA_PATH =
            "/sdcard/Android/data/$FGO_PACKAGE/files/data/$FGO_DATA_FOLDER"

        @SuppressLint("SdCardPath")
        const val BACKUP_ROOT = "/sdcard/FGOAccountManager/accounts"
    }

    private var dadb: Dadb? = null
    private var keyPair: AdbKeyPair? = null

    // ─── Key Management ──────────────────────────────────────────────────────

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
                Log.w(TAG, "Gagal load saved key, generate baru", e)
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
     * Pairing via kode 6 digit.
     * CATATAN: dadb tidak mengimplementasikan ADB pairing protocol (SPAKE2+TLS).
     * Fungsi ini menandai status paired di SharedPreferences.
     * Otorisasi asli terjadi saat connect pertama – device akan menampilkan popup.
     */
    suspend fun pairWithCode(host: String, pairingPort: Int, code: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                // dadb tidak support Dadb.pair() – pairing terjadi otomatis via popup saat connect.
                repo.setAdbPaired(true)
                Log.i(TAG, "Pair status saved for $host:$pairingPort (actual auth on connect)")
                Unit
            }
        }

    /**
     * Koneksi ke ADB Wireless Debugging.
     * @param port Port yang terlihat di Settings → Developer Options → Wireless Debugging
     */
    suspend fun connect(host: String = "localhost", port: Int): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                dadb?.close()
                val kp = loadOrCreateKeyPair()
                dadb = Dadb.create(host, port, kp)
                val result = dadb!!.shell("echo connected")
                if (!result.output.contains("connected")) {
                    throw Exception("Connection test failed: ${result.output}")
                }
                Log.i(TAG, "ADB connected on $host:$port")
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

    suspend fun checkFgoDataExists(): Boolean = runCatching {
        shell("[ -d '$FGO_DATA_PATH' ] && echo exists || echo missing")
            .output.contains("exists")
    }.getOrDefault(false)

    suspend fun checkBackupExists(accountId: String): Boolean = runCatching {
        val path = "$BACKUP_ROOT/$accountId/$FGO_DATA_FOLDER"
        shell("[ -d '$path' ] && echo exists || echo missing")
            .output.contains("exists")
    }.getOrDefault(false)

    suspend fun backupCurrentAccount(accountId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val destDir = "$BACKUP_ROOT/$accountId"
                val destPath = "$destDir/$FGO_DATA_FOLDER"
                shell("mkdir -p '$destDir'")
                shell("rm -rf '$destPath'")
                val r = shell("cp -r '$FGO_DATA_PATH' '$destPath'")
                if (r.exitCode != 0 && r.stderr.isNotEmpty()) {
                    throw Exception("Backup gagal: ${r.stderr}")
                }
                Log.i(TAG, "Backup account $accountId selesai")
                Unit
            }
        }

    suspend fun switchAccount(
        currentAccount: Account?,
        targetAccount: Account,
        onProgress: (String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            // Step 1: Backup akun aktif saat ini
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

            Thread.sleep(1500)

            // Step 4: Buat ulang direktori
            onProgress("📁 Membuat ulang direktori FGO...")
            shell("mkdir -p '/sdcard/Android/data/$FGO_PACKAGE/files/data/'")

            // Step 5: Restore D731 dari backup target
            onProgress("📥 Mengembalikan data ${targetAccount.name}...")
            val srcPath = "$BACKUP_ROOT/${targetAccount.id}/$FGO_DATA_FOLDER"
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

    suspend fun stopFgo(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            shell("am force-stop $FGO_PACKAGE")
            Unit
        }
    }

    suspend fun deleteBackup(accountId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            shell("rm -rf '$BACKUP_ROOT/$accountId'")
            Unit
        }
    }

    suspend fun listBackupIds(): List<String> = withContext(Dispatchers.IO) {
        runCatching {
            val r = shell("ls '$BACKUP_ROOT' 2>/dev/null")
            if (r.exitCode == 0) r.output.split("\n").filter { it.isNotBlank() }
            else emptyList()
        }.getOrDefault(emptyList())
    }

    // ─── RSA → ADB Key Format ─────────────────────────────────────────────────

    private fun convertRsaPublicKeyToAdbFormat(pubkey: RSAPublicKey): ByteArray {
        val r32 = BigInteger.ZERO.setBit(32)
        var n = pubkey.modulus
        val r = BigInteger.ZERO.setBit(64 * 32)
        var rr = r.modPow(BigInteger.valueOf(2), n)
        val n0inv = n.remainder(r32).modInverse(r32)

        val myN = IntArray(64)
        val myRr = IntArray(64)

        for (i in 0 until 64) {
            val resRr = rr.divideAndRemainder(r32)
            rr = resRr[0]
            myRr[i] = resRr[1].toInt()
            val resN = n.divideAndRemainder(r32)
            n = resN[0]
            myN[i] = resN[1].toInt()
        }

        val bbuf = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN)
        bbuf.putInt(64)
        bbuf.putInt(n0inv.negate().toInt())
        for (i in myN) bbuf.putInt(i)
        for (i in myRr) bbuf.putInt(i)
        bbuf.putInt(pubkey.publicExponent.toInt())
        return bbuf.array()
    }
}

data class ShellResult(val output: String, val stderr: String, val exitCode: Int)