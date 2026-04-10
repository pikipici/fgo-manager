package com.fgomanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.fgomanager.adb.FgoAdbService
import com.fgomanager.data.AccountRepository
import com.fgomanager.navigation.AppNavGraph
import com.fgomanager.ui.theme.FgoManagerTheme

class MainActivity : ComponentActivity() {

    private val repo by lazy { AccountRepository(applicationContext) }
    private val adbService by lazy { FgoAdbService(repo) }

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(repo, adbService)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FgoManagerTheme {
                AppNavGraph(viewModel = viewModel)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        adbService.disconnect()
    }
}
