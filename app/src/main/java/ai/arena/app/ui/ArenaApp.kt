package ai.arena.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewmodel.compose.viewModel
import ai.arena.app.ArenaApplication
import ai.arena.app.ui.screens.ChatScreen
import ai.arena.app.ui.screens.CompareScreen
import ai.arena.app.ui.screens.CreateScreen
import ai.arena.app.ui.screens.ExploreScreen
import ai.arena.app.ui.screens.LibraryScreen
import ai.arena.app.ui.screens.SettingsScreen
import ai.arena.app.viewmodel.ArenaViewModel
import ai.arena.app.viewmodel.ArenaViewModelFactory

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

private val destinations = listOf(
    NavItem("chat", "Chat", Icons.Rounded.Chat),
    NavItem("compare", "Battle", Icons.Rounded.CompareArrows),
    NavItem("create", "Create", Icons.Rounded.AutoAwesome),
    NavItem("explore", "Explore", Icons.Rounded.Explore),
    NavItem("library", "Library", Icons.Rounded.History),
    NavItem("settings", "Settings", Icons.Rounded.Settings),
)

@Composable
fun ArenaApp() {
    val context = LocalContext.current
    val application = context.applicationContext as ArenaApplication
    val viewModel: ArenaViewModel = viewModel(
        factory = ArenaViewModelFactory(application.container.chat, application.container.settings),
    )
    val navController = rememberNavController()
    val currentRoute by navController.currentBackStackEntryAsState()
    val route = currentRoute?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                destinations.forEach { item ->
                    NavigationBarItem(
                        selected = route == item.route,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { androidx.compose.material3.Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "chat",
            modifier = androidx.compose.ui.Modifier.padding(padding),
        ) {
            composable("chat") {
                ChatScreen(
                    viewModel = viewModel,
                    onOpenSettings = { navController.navigate("settings") },
                    onOpenCompare = { navController.navigate("compare") },
                    onOpenExplore = { navController.navigate("explore") },
                )
            }
            composable("compare") { CompareScreen(viewModel) }
            composable("create") { CreateScreen(viewModel) }
            composable("explore") {
                ExploreScreen(viewModel, onOpenChat = { navController.navigate("chat") { launchSingleTop = true } })
            }
            composable("library") {
                LibraryScreen(viewModel, onOpenChat = { navController.navigate("chat") { launchSingleTop = true } })
            }
            composable("settings") { SettingsScreen(viewModel) }
        }
    }
}
