package com.example.mc_prototype

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.mc_prototype.sync.SyncScheduler
import com.example.mc_prototype.ui.theme.MCPrototypeTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Pick up ingredients left PENDING by an earlier sync; null = a new start, not a rotation.
        if (savedInstanceState == null) SyncScheduler.enqueue(this)
        enableEdgeToEdge()
        setContent {
            MCPrototypeTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(
    recipeViewModel: RecipeViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val recipes by recipeViewModel.recipes.collectAsStateWithLifecycle()

    // POST_NOTIFICATIONS (Lab 7): needed on Android 13+ so the background sync worker can post
    // a "synced" notification. Requested once on launch; if denied, the sync still runs fine,
    // it just stays silent (see SyncNotifications).
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* no-op: the notification is a courtesy, nothing in the app depends on the result */ }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    NavHost(
        navController = navController,
        startDestination = Home,
    ) {
        composable<Home> {
            HomeScreen(
                onNavigateToAddRecipe = { navController.navigate(AddRecipe) },
                onNavigateToMyRecipes = { navController.navigate(MyRecipes) },
            )
        }
        composable<AddRecipe> {
            AddRecipeRoute(
                onBack = { navController.popBackStack() },
                onRecipeSaved = { newRecipe ->
                    recipeViewModel.addRecipe(newRecipe)
                    navController.navigate(MyRecipes) {
                        popUpTo<AddRecipe> { inclusive = true }
                    }
                },
            )
        }
        composable<MyRecipes> {
            MyRecipesScreen(
                recipes = recipes,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
