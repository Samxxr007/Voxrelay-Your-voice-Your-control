package com.voxrelay.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.voxrelay.app.ui.screens.activity.ActivityScreen
import com.voxrelay.app.ui.screens.devices.DevicesScreen
import com.voxrelay.app.ui.screens.diagnostics.DiagnosticsScreen
import com.voxrelay.app.ui.screens.home.HomeScreen
import com.voxrelay.app.ui.screens.settings.SettingsScreen
import com.voxrelay.app.ui.screens.setup.SetupScreen
import com.voxrelay.app.ui.screens.voice.VoiceScreen
import com.voxrelay.app.ui.theme.VoxTheme

sealed class Screen(val route: String) {
    data object Setup : Screen("setup")
    data object Home : Screen("home")
    data object Devices : Screen("devices")
    data object Activity : Screen("activity")
    data object Settings : Screen("settings")
    data object Voice : Screen("voice")
    data object Diagnostics : Screen("diagnostics")
}

private data class BottomNavItem(
    val screen: Screen,
    val label: String,
    val icon: ImageVector
)

private val bottomNavItems = listOf(
    BottomNavItem(Screen.Home, "Home", Icons.Outlined.Home),
    BottomNavItem(Screen.Devices, "Devices", Icons.Outlined.Bluetooth),
    BottomNavItem(Screen.Activity, "Activity", Icons.Outlined.History),
    BottomNavItem(Screen.Settings, "Settings", Icons.Outlined.Settings)
)

@Composable
fun AppNavigation(
    showSetupInitially: Boolean
) {
    val navController = rememberNavController()
    val colors = VoxTheme.colors
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showBottomBar = currentRoute in setOf(
        Screen.Home.route,
        Screen.Devices.route,
        Screen.Activity.route,
        Screen.Settings.route
    )

    val startDestination = remember {
        if (showSetupInitially) Screen.Setup.route else Screen.Home.route
    }

    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = colors.secondaryBackground,
                    contentColor = colors.textPrimary
                ) {
                    bottomNavItems.forEach { item ->
                        val selected = currentRoute == item.screen.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label
                                )
                            },
                            label = { Text(item.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.accent,
                                selectedTextColor = colors.accent,
                                unselectedIconColor = colors.textSecondary,
                                unselectedTextColor = colors.textSecondary,
                                indicatorColor = colors.accent.copy(alpha = 0.14f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Setup.route) {
                SetupScreen(
                    onSetupComplete = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.Setup.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.Home.route) {
                HomeScreen(
                    onNavigateToVoice = { navController.navigate(Screen.Voice.route) },
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                    onNavigateToActivity = { navController.navigate(Screen.Activity.route) },
                    onNavigateToDevices = { navController.navigate(Screen.Devices.route) }
                )
            }
            composable(Screen.Devices.route) {
                DevicesScreen()
            }
            composable(Screen.Activity.route) {
                ActivityScreen()
            }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onOpenDiagnostics = { navController.navigate(Screen.Diagnostics.route) }
                )
            }
            composable(Screen.Voice.route) {
                VoiceScreen(
                    onClose = { navController.popBackStack() }
                )
            }
            composable(Screen.Diagnostics.route) {
                DiagnosticsScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
