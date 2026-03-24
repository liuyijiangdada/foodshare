package com.caipin.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.caipin.CaipinApplication
import com.caipin.ui.edit.DishEditScreen
import com.caipin.ui.edit.DishEditViewModel
import com.caipin.ui.importer.ImportScreen
import com.caipin.ui.importer.ImportViewModel
import com.caipin.ui.list.DishListScreen
import com.caipin.ui.list.DishListViewModel

@Composable
fun CaipinNavHost() {
    val navController = rememberNavController()
    val app = LocalContext.current.applicationContext as CaipinApplication
    NavHost(
        navController = navController,
        startDestination = Routes.List,
    ) {
        composable(Routes.List) {
            val vm: DishListViewModel = viewModel(factory = DishListViewModel.factory(app))
            DishListScreen(
                viewModel = vm,
                onOpenEdit = { id -> navController.navigate(Routes.edit(id)) },
                onOpenImport = { navController.navigate(Routes.Import) },
            )
        }
        composable(
            route = Routes.Edit,
            arguments =
                listOf(
                    navArgument("dishId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                ),
        ) { entry ->
            // Navigation 写入的是 arguments Bundle；SavedStateHandle.get<Long>("dishId") 常为 null
            val dishIdFromRoute = entry.arguments?.getLong("dishId") ?: -1L
            val vm: DishEditViewModel =
                viewModel(
                    viewModelStoreOwner = entry,
                    key = "edit_dish_$dishIdFromRoute",
                    factory = DishEditViewModel.factory(app, dishIdFromRoute),
                )
            DishEditScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.Import) {
            val vm: ImportViewModel = viewModel(factory = ImportViewModel.factory(app))
            ImportScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onImported = { navController.popBackStack() },
            )
        }
    }
}
