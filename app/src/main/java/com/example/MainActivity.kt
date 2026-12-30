package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.RaioXAppHost
import com.example.ui.theme.RaioXTheme
import com.example.ui.viewmodel.CarrierReportsViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.DiagnosticsViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.VpnViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val container = (application as RaioXApplication).container

        setContent {
            val settingsVm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(container, this))
            val dashboardVm: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory(container))
            val diagnosticsVm: DiagnosticsViewModel = viewModel(factory = DiagnosticsViewModel.Factory(container))
            val vpnVm: VpnViewModel = viewModel(factory = VpnViewModel.Factory(container))
            val carrierReportsVm: CarrierReportsViewModel = viewModel(factory = CarrierReportsViewModel.Factory(container))

            val settings by settingsVm.settings.collectAsStateWithLifecycle()

            RaioXTheme(darkTheme = settings.darkTheme) {
                RaioXAppHost(
                    dashboardVm = dashboardVm,
                    diagnosticsVm = diagnosticsVm,
                    vpnVm = vpnVm,
                    carrierReportsVm = carrierReportsVm,
                    settingsVm = settingsVm,
                )
            }
        }
    }
}
