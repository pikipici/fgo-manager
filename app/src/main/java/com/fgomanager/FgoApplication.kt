package com.fgomanager

import android.app.Application

class FgoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Tidak perlu manipulasi BouncyCastle provider
        // dadb 1.2.10 sudah menangani ini secara internal
    }
}