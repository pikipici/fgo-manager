package com.fgomanager

import android.app.Application
import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.security.Security

class FgoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Pasang BouncyCastle provider untuk operasi RSA key dadb
        // Harus sebelum Security.getProviders() dipanggil oleh dadb
        Security.removeProvider("BC")
        Security.insertProviderAt(BouncyCastleProvider(), 1)
    }
}
