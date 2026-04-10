package com.fgomanager.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.fgomanager.MainViewModel
import com.fgomanager.ui.screens.AccountFormScreen
import com.fgomanager.ui.screens.AdbSetupScreen
import com.fgomanager.ui.screens.HomeScreen

object Routes {
    const val HOME = "home"
    const val ADB_SETUP = "adb_setup"
    const val ACCOUNT_ADD = "account_add"
    const val ACCOUNT_EDIT = "account_edit/{accountId}"

    fun accountEdit(accountId: String) = "account_edit/$accountId"
}

@Composable
fun AppNavGraph(
    viewModel: MainViewModel,
    navController: NavHostController = rememberNavController()
) {
    NavHost(navController = navController, startDestination = Routes.HOME) {

        composable(Routes.HOME) {
            HomeScreen(
                viewModel = viewModel,
                onNavigateToAdbSetup = { navController.navigate(Routes.ADB_SETUP) },
                onNavigateToAddAccount = { navController.navigate(Routes.ACCOUNT_ADD) },
                onNavigateToEditAccount = { id ->
                    navController.navigate(Routes.accountEdit(id))
                }
            )
        }

        composable(Routes.ADB_SETUP) {
            AdbSetupScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.ACCOUNT_ADD) {
            AccountFormScreen(
                viewModel = viewModel,
                accountId = null,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.ACCOUNT_EDIT) { backStackEntry ->
            val accountId = backStackEntry.arguments?.getString("accountId")
            AccountFormScreen(
                viewModel = viewModel,
                accountId = accountId,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
