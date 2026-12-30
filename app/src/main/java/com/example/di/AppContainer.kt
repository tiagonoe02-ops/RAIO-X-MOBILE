package com.example.di

import android.content.Context
import com.example.data.local.RaioXDatabase
import com.example.data.local.RaioXPreferences
import com.example.data.repository.CarrierRepository
import com.example.data.repository.HistoryRepository
import com.example.data.repository.MonitoringRepository
import com.example.data.repository.ReportRepository
import com.example.data.repository.VpnRepository
import com.example.data.security.KeystoreSecretStore
import com.example.diagnostics.DnsDensityEngine
import com.example.diagnostics.FullRadiografiaRunner
import com.example.diagnostics.MtuAnalyzerEngine
import com.example.diagnostics.NetworkInfoProvider
import com.example.diagnostics.PayloadLabEngine
import com.example.diagnostics.SpeedLatencyEngine
import com.example.diagnostics.TcpDiagnosticsEngine
import com.example.diagnostics.TlsContrastEngine
import com.example.diagnostics.UdpDiagnosticsEngine
import com.example.reports.ReportExporter
import com.example.vpn.EndpointProbe
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Clean constructor-injected dependency graph for RAIO-X.
 * Keeps UI, repositories, engines, storage, and security strictly separated.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val json: Json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val database: RaioXDatabase = RaioXDatabase.build(appContext)
    val preferences: RaioXPreferences = RaioXPreferences(appContext)
    val secretStore: KeystoreSecretStore = KeystoreSecretStore()

    // Repositories
    val historyRepository: HistoryRepository = HistoryRepository(database.diagnosticHistoryDao())
    val vpnRepository: VpnRepository = VpnRepository(database.vpnProfileDao(), secretStore)
    val carrierRepository: CarrierRepository = CarrierRepository(database.carrierBenchmarkDao())
    val monitoringRepository: MonitoringRepository = MonitoringRepository(database.monitoringEventDao())
    val reportRepository: ReportRepository = ReportRepository(database.radiografiaReportDao(), json)

    // Diagnostics Engines
    val networkInfoProvider: NetworkInfoProvider = NetworkInfoProvider(appContext)
    val tcpEngine: TcpDiagnosticsEngine = TcpDiagnosticsEngine()
    val udpEngine: UdpDiagnosticsEngine = UdpDiagnosticsEngine(tcpEngine)
    val payloadLabEngine: PayloadLabEngine = PayloadLabEngine(httpClient)
    val dnsEngine: DnsDensityEngine = DnsDensityEngine(httpClient, networkInfoProvider, udpEngine, json)
    val tlsEngine: TlsContrastEngine = TlsContrastEngine(httpClient)
    val mtuEngine: MtuAnalyzerEngine = MtuAnalyzerEngine(networkInfoProvider, httpClient, udpEngine)
    val speedLatencyEngine: SpeedLatencyEngine = SpeedLatencyEngine(httpClient, json)
    val fullRadiografiaRunner: FullRadiografiaRunner = FullRadiografiaRunner(
        networkInfoProvider = networkInfoProvider,
        speedLatencyEngine = speedLatencyEngine,
        tcpEngine = tcpEngine,
        udpEngine = udpEngine,
        dnsEngine = dnsEngine,
        tlsEngine = tlsEngine,
        mtuEngine = mtuEngine,
    )

    // VPN & Reports
    val vpnEndpointProbe: EndpointProbe = EndpointProbe(tcpEngine, udpEngine)
    val reportExporter: ReportExporter = ReportExporter(appContext, json)
}
