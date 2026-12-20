package app.mashhad.player.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.mashhad.player.ui.library.LibraryScreen
import app.mashhad.player.ui.player.PlayerScreen

@Composable
fun MashhadNav() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "library") {
        composable("library") {
            LibraryScreen(onOpen = { mediaId -> navController.navigate("player/$mediaId") })
        }
        composable(
            route = "player/{mediaId}",
            arguments = listOf(navArgument("mediaId") { type = NavType.LongType }),
        ) { entry ->
            val mediaId = entry.arguments?.getLong("mediaId") ?: 0L
            PlayerScreen(mediaId = mediaId, onBack = { navController.popBackStack() })
        }
    }
}
