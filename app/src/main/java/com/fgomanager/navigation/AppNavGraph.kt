package com.fgomanager.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.fgomanager.ui.MainViewModel
import com.fgomanager.ui.screens.AccountFormScreen
import com.fgomanager.ui.screens.AdbSetupScreen
import com.fgomanager.ui.screens.HomeScreen

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object AdbSetup : Screen("adb_setup")
    object AddAccount : Screen("account_form")
    object EditAccount : Screen("account_form/{accountId}") {
        fun createRoute(id: String) = "account_form/$id"
    }
}

@Composable
fun AppNavGraph(navController: NavHostController, viewModel: MainViewModel) {
    NavHost(navController = navController, startDestination = Screen.Home.route) {

        composable(Screen.Home.route) {
            HomeScreen(
                viewModel = viewModel,
                onNavigateToAdbSetup = { navController.navigate(Screen.AdbSetup.route) },
                onAddAccount = { navController.navigate(Screen.AddAccount.route) },
                onEditAccount = { id -> navController.navigate(Screen.EditAccount.createRoute(id)) }
            )
        }

        composable(Screen.AdbSetup.route) {
            AdbSetupScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.AddAccount.route) {
            AccountFormScreen(
                accountId = null,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.EditAccount.route,
            arguments = listOf(navArgument("accountId") { type = NavType.StringType })
        ) { backStack ->
            AccountFormScreen(
                accountId = backStack.arguments?.getString("accountId"),
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
