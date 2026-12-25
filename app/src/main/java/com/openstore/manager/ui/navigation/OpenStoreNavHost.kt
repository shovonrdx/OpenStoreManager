package com.openstore.manager.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.openstore.manager.ui.dashboard.DashboardScreen
import com.openstore.manager.ui.dashboard.DashboardViewModel
import com.openstore.manager.ui.netmanager.NetManagerScreen
import com.openstore.manager.ui.netmanager.NetManagerViewModel
import com.openstore.manager.ui.openstore.OpenStoreScreen
import com.openstore.manager.ui.openstore.OpenStoreViewModel
import com.openstore.manager.ui.settings.SettingsScreen
import com.openstore.manager.ui.settings.SettingsViewModel
import java.io.File

enum class OpenStoreTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "Dashboard", Icons.Outlined.Dashboard),
    OPENSTORE("openstore", "OpenStore", Icons.Outlined.Apps),
    NET_MANAGER("net_manager", "Net Manager", Icons.Outlined.Dns),
    SETTINGS("settings", "Settings", Icons.Outlined.Tune)
}

@Composable
fun OpenStoreNavHost(
    dashboardViewModel: DashboardViewModel,
    openStoreViewModel: OpenStoreViewModel,
    netManagerViewModel: NetManagerViewModel,
    settingsViewModel: SettingsViewModel,
    onOpenShizukuGuide: () -> Unit,
    onManualInstallApk: (File) -> Unit,
    onRequestRoleManually: (String) -> Unit,
    onToggleLocalVpn: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            androidx.compose.foundation.layout.Column {
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    OpenStoreTab.entries.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = OpenStoreTab.DASHBOARD.route
            ) {
                composable(OpenStoreTab.DASHBOARD.route) {
                    DashboardScreen(
                        viewModel = dashboardViewModel,
                        onOpenShizukuGuide = onOpenShizukuGuide
                    )
                }
                composable(OpenStoreTab.OPENSTORE.route) {
                    OpenStoreScreen(
                        viewModel = openStoreViewModel,
                        onOpenShizukuGuide = onOpenShizukuGuide,
                        onManualInstallApk = onManualInstallApk,
                        onRequestRoleManually = onRequestRoleManually
                    )
                }
                composable(OpenStoreTab.NET_MANAGER.route) {
                    NetManagerScreen(
                        viewModel = netManagerViewModel,
                        onOpenShizukuGuide = onOpenShizukuGuide,
                        onToggleLocalVpn = onToggleLocalVpn
                    )
                }
                composable(OpenStoreTab.SETTINGS.route) {
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        onOpenShizukuGuide = onOpenShizukuGuide
                    )
                }
            }
        }
    }
}
