package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.VpnLock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.RaioXBackground
import com.example.ui.screens.CarriersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DnsDensityScreen
import com.example.ui.screens.FeixeTcpUdpScreen
import com.example.ui.screens.LabHubScreen
import com.example.ui.screens.MtuAnalyzerScreen
import com.example.ui.screens.PayloadLabScreen
import com.example.ui.screens.PortsProtocolsScreen
import com.example.ui.screens.ReportsHistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TlsContrastScreen
import com.example.ui.screens.TunnelVpnScreen
import com.example.ui.viewmodel.CarrierReportsViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.DiagnosticsViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.VpnViewModel
import kotlinx.serialization.Serializable

@Serializable data object DashboardRoute
@Serializable data object LabHubRoute
@Serializable data object TunnelVpnRoute
@Serializable data object CarriersRoute
@Serializable data object ReportsRoute
@Serializable data object SettingsRoute
@Serializable data object FeixeTcpUdpRoute
@Serializable data object PayloadLabRoute
@Serializable data object DnsDensityRoute
@Serializable data object TlsContrastRoute
@Serializable data object MtuAnalyzerRoute
@Serializable data object PortsProtocolsRoute

private data class TopDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val topDestinations = listOf(
    TopDestination(DashboardRoute, "Início", Icons.Filled.Radar, Icons.Outlined.Radar),
    TopDestination(LabHubRoute, "Lab", Icons.Filled.Science, Icons.Outlined.Science),
    TopDestination(TunnelVpnRoute, "Túnel", Icons.Filled.VpnLock, Icons.Outlined.VpnLock),
    TopDestination(CarriersRoute, "Triplo", Icons.Filled.CellTower, Icons.Outlined.CellTower),
    TopDestination(ReportsRoute, "Relatórios", Icons.Filled.Assessment, Icons.Outlined.Assessment),
)

@Composable
fun RaioXAppHost(
    dashboardVm: DashboardViewModel,
    diagnosticsVm: DiagnosticsViewModel,
    vpnVm: VpnViewModel,
    carrierReportsVm: CarrierReportsViewModel,
    settingsVm: SettingsViewModel,
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentDest = backStack?.destination

    val showBottomOrRail = topDestinations.any { dest ->
        currentDest?.hasRoute(dest.route::class) == true
    }

    val navigateTop: (Any) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    RaioXBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (showBottomOrRail && !useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            topDestinations.forEach { dest ->
                                val selected = currentDest?.hasRoute(dest.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTop(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (showBottomOrRail && useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        ) {
                            topDestinations.forEach { dest ->
                                val selected = currentDest?.hasRoute(dest.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTop(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = DashboardRoute,
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    ) {
                        composable<DashboardRoute> {
                            DashboardScreen(
                                viewModel = dashboardVm,
                                onOpenSettings = { navController.navigate(SettingsRoute) },
                                onOpenReports = { navigateTop(ReportsRoute) },
                                onOpenLab = { navigateTop(LabHubRoute) },
                            )
                        }
                        composable<LabHubRoute> {
                            LabHubScreen(
                                onOpenFeixeTcpUdp = { navController.navigate(FeixeTcpUdpRoute) },
                                onOpenPayloadLab = { navController.navigate(PayloadLabRoute) },
                                onOpenDnsDensity = { navController.navigate(DnsDensityRoute) },
                                onOpenTlsContrast = { navController.navigate(TlsContrastRoute) },
                                onOpenMtuAnalyzer = { navController.navigate(MtuAnalyzerRoute) },
                                onOpenPortsProtocols = { navController.navigate(PortsProtocolsRoute) },
                            )
                        }
                        composable<FeixeTcpUdpRoute> {
                            FeixeTcpUdpScreen(
                                viewModel = diagnosticsVm,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<PayloadLabRoute> {
                            PayloadLabScreen(
                                viewModel = diagnosticsVm,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<DnsDensityRoute> {
                            DnsDensityScreen(
                                viewModel = diagnosticsVm,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<TlsContrastRoute> {
                            TlsContrastScreen(
                                viewModel = diagnosticsVm,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<MtuAnalyzerRoute> {
                            MtuAnalyzerScreen(
                                viewModel = diagnosticsVm,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<PortsProtocolsRoute> {
                            PortsProtocolsScreen(
                                onTestPort = { host, port, proto ->
                                    if (proto.equals("TCP", ignoreCase = true)) {
                                        diagnosticsVm.runTcpProbe(host, port)
                                    } else {
                                        diagnosticsVm.runUdpProbe(host, port)
                                    }
                                    navController.navigate(FeixeTcpUdpRoute)
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<TunnelVpnRoute> {
                            TunnelVpnScreen(viewModel = vpnVm)
                        }
                        composable<CarriersRoute> {
                            CarriersScreen(viewModel = carrierReportsVm)
                        }
                        composable<ReportsRoute> {
                            ReportsHistoryScreen(viewModel = carrierReportsVm)
                        }
                        composable<SettingsRoute> {
                            SettingsScreen(
                                viewModel = settingsVm,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}
