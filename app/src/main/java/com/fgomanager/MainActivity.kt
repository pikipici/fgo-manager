package com.fgomanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.fgomanager.adb.FgoAdbService
import com.fgomanager.data.AccountRepository
import com.fgomanager.navigation.AppNavGraph
import com.fgomanager.ui.MainViewModel
import com.fgomanager.ui.theme.FgoManagerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FgoManagerTheme(darkTheme = isSystemInDarkTheme()) {
                val repo = remember { AccountRepository(applicationContext) }
                val adbService = remember { FgoAdbService(repo) }
                val viewModel: MainViewModel = viewModel(
                    factory = MainViewModel.Factory(repo, adbService)
                )
                val navController = rememberNavController()
                AppNavGraph(navController = navController, viewModel = viewModel)
            }
        }
    }
}
