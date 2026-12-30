package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DiagnosticHistoryEntity
import com.example.data.local.RaioXDatabase
import com.example.data.repository.HistoryRepository
import com.example.data.repository.ReportRepository
import com.example.diagnostics.DemoDataProvider
import com.example.reports.ReportExporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RaioXDatabaseRobolectricTest {

    private lateinit var db: RaioXDatabase
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, RaioXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `history repository records filters and deletes entries`() = runTest {
        val repo = HistoryRepository(db.diagnosticHistoryDao())
        val id = repo.record(
            testType = "TCP",
            target = "cloudflare.com:443",
            protocol = "TCP",
            resultSummary = "Porta acessível",
            latencyMs = 42L,
            status = "ACCESSIBLE",
            notes = "DNS=12ms",
        )
        val items = repo.allHistory.first()
        assertEquals(1, items.size)
        assertEquals("cloudflare.com:443", items.first().target)
        assertEquals(42L, items.first().latencyMs)

        repo.deleteById(id)
        assertTrue(repo.allHistory.first().isEmpty())
    }

    @Test
    fun `report repository persists and exports json and csv`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ReportRepository(db.radiografiaReportDao(), json)
        val demoReport = DemoDataProvider.demoReport()
        val id = repo.saveReport(demoReport)

        val saved = repo.allReports.first()
        assertEquals(1, saved.size)
        assertEquals(id, saved.first().id)
        assertTrue(saved.first().isDemo)

        val exporter = ReportExporter(context, json)
        val csv = exporter.buildCsv(saved.first())
        assertTrue(csv.contains("pontuacao_total,92"))
        assertTrue(csv.contains("DEMO_SIMULADO"))

        val jsonStr = exporter.buildJson(saved.first())
        assertTrue(jsonStr.contains("\"totalScore\""))
    }
}
