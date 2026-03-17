package com.example.englishconv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.englishconv.data.repository.DialogueRepository
import com.example.englishconv.ui.home.DialogueListScreen
import com.example.englishconv.ui.home.HomeScreen
import com.example.englishconv.ui.practice.PracticeScreen
import com.example.englishconv.ui.practice.PracticeViewModel
import com.example.englishconv.ui.result.ResultScreen
import com.example.englishconv.ui.theme.Background
import com.example.englishconv.ui.theme.SamEnglishTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SamEnglishTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Background
                ) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
private fun AppNavigation() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            val context = navController.context
            val repository = remember { DialogueRepository(context) }
            val dialogueCounts = remember {
                val all = repository.loadAllDialogues()
                all.groupBy { it.category }.mapValues { it.value.size }
            }

            HomeScreen(
                dialogueCounts = dialogueCounts,
                onCategoryClick = { category ->
                    navController.navigate("list/$category")
                }
            )
        }

        composable(
            route = "list/{category}",
            arguments = listOf(navArgument("category") { type = NavType.StringType })
        ) { backStackEntry ->
            val category = backStackEntry.arguments?.getString("category") ?: return@composable
            val context = navController.context
            val repository = remember { DialogueRepository(context) }
            val dialogues = remember { repository.loadByCategory(category) }

            val categoryTitles = mapOf(
                "daily" to "Daily Conversations",
                "movie" to "Movie & Drama Lines",
                "travel" to "Travel English",
                "business" to "Business Basic"
            )

            DialogueListScreen(
                categoryTitle = categoryTitles[category] ?: category,
                dialogues = dialogues,
                onDialogueClick = { dialogueId ->
                    navController.navigate("practice/$dialogueId")
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "practice/{dialogueId}",
            arguments = listOf(navArgument("dialogueId") { type = NavType.StringType })
        ) { backStackEntry ->
            val dialogueId = backStackEntry.arguments?.getString("dialogueId") ?: return@composable
            val practiceViewModel: PracticeViewModel = viewModel()

            PracticeScreen(
                viewModel = practiceViewModel,
                dialogueId = dialogueId,
                onBack = { navController.popBackStack() },
                onResult = { passed, score ->
                    navController.navigate("result/$passed/$score/$dialogueId") {
                        popUpTo("practice/$dialogueId") { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = "result/{passed}/{score}/{dialogueId}",
            arguments = listOf(
                navArgument("passed") { type = NavType.BoolType },
                navArgument("score") { type = NavType.FloatType },
                navArgument("dialogueId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val passed = backStackEntry.arguments?.getBoolean("passed") ?: false
            val score = backStackEntry.arguments?.getFloat("score") ?: 0f
            val dialogueId = backStackEntry.arguments?.getString("dialogueId") ?: ""

            ResultScreen(
                passed = passed,
                score = score,
                onRetry = {
                    navController.navigate("practice/$dialogueId") {
                        popUpTo("result/$passed/$score/$dialogueId") { inclusive = true }
                    }
                },
                onHome = {
                    navController.navigate("home") {
                        popUpTo("home") { inclusive = true }
                    }
                }
            )
        }
    }
}
