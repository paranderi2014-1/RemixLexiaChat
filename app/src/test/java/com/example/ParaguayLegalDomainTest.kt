package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.catalog.DeadlineDayType
import com.example.data.catalog.ParaguayLegalCatalog
import com.example.data.domain.CitationVerificationService
import com.example.data.domain.CitationVerificationStatus
import com.example.data.domain.ParaguayDeadlineCalculator
import com.example.data.local.LegalVectorDatabase
import com.example.data.local.LegalVectorRepository
import com.example.data.remote.ClientLeadRecord
import com.example.data.remote.LegalCaseRecord
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParaguayLegalDomainTest {

    private lateinit var db: LegalVectorDatabase
    private lateinit var vectorRepo: LegalVectorRepository
    private val pyTz: TimeZone = TimeZone.getTimeZone("America/Asuncion")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LegalVectorDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        vectorRepo = LegalVectorRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun pyDateMs(year: Int, monthZeroBased: Int, day: Int): Long {
        return Calendar.getInstance(pyTz).apply {
            clear()
            set(year, monthZeroBased, day, 12, 0, 0)
        }.timeInMillis
    }

    @Test
    fun `deadline calculator skips weekends and Paraguayan independence holidays`() {
        // Base: Miércoles 13 de mayo de 2026
        // Días 14 y 15 de mayo son feriados nacionales; 16 y 17 son sábado y domingo.
        // 3 días hábiles desde el 13/05/2026:
        //   Día 1 = lunes 18/05, Día 2 = martes 19/05, Día 3 = miércoles 20/05.
        val baseMs = pyDateMs(2026, Calendar.MAY, 13)
        val result = ParaguayDeadlineCalculator.calculateCustomDeadline(
            title = "Contestación recurso",
            codeRef = "Art. 147 CPC",
            days = 3,
            dayType = DeadlineDayType.HABILES,
            baseDateEpochMs = baseMs,
            nowEpochMs = baseMs
        )

        val dueCal = Calendar.getInstance(pyTz).apply { timeInMillis = result.dueDateEpochMs }
        assertEquals(2026, dueCal.get(Calendar.YEAR))
        assertEquals(Calendar.MAY, dueCal.get(Calendar.MONTH))
        assertEquals(20, dueCal.get(Calendar.DAY_OF_MONTH))
        assertTrue(
            "Expected skipped May 14 and 15 holidays: ${result.skippedHolidaysAndWeekends}",
            result.skippedHolidaysAndWeekends.any { it.contains("Independencia Nacional") }
        )
        assertTrue(
            "Expected skipped weekend: ${result.skippedHolidaysAndWeekends}",
            result.skippedHolidaysAndWeekends.any { it.contains("Fin de semana") }
        )
    }

    @Test
    fun `deadline calculator skips Jueves y Viernes Santo`() {
        // En 2026 Pascua es domingo 5 de abril -> Jueves Santo 2 de abril, Viernes Santo 3 de abril.
        // Base: Miércoles 1 de abril de 2026, plazo 2 días hábiles -> Día 1 = Lunes 6/04, Día 2 = Martes 7/04.
        val baseMs = pyDateMs(2026, Calendar.APRIL, 1)
        val result = ParaguayDeadlineCalculator.calculateCustomDeadline(
            title = "Traslado incidente",
            codeRef = "CPC",
            days = 2,
            dayType = DeadlineDayType.HABILES,
            baseDateEpochMs = baseMs,
            nowEpochMs = baseMs
        )

        val dueCal = Calendar.getInstance(pyTz).apply { timeInMillis = result.dueDateEpochMs }
        assertEquals(Calendar.APRIL, dueCal.get(Calendar.MONTH))
        assertEquals(7, dueCal.get(Calendar.DAY_OF_MONTH))
        assertTrue(result.skippedHolidaysAndWeekends.any { it.contains("Jueves Santo") })
        assertTrue(result.skippedHolidaysAndWeekends.any { it.contains("Viernes Santo") })
    }

    @Test
    fun `calendar days deadline extends to next business day when falling on Dec 8 or weekend`() {
        // Base: 5 de diciembre de 2026 + 3 días corridos = martes 8 de diciembre (Virgen de Caacupé) -> prórroga al miércoles 9/12.
        val baseMs = pyDateMs(2026, Calendar.DECEMBER, 5)
        val result = ParaguayDeadlineCalculator.calculateCustomDeadline(
            title = "Plazo corrido de prueba",
            codeRef = "Art. 147 CPC",
            days = 3,
            dayType = DeadlineDayType.CORRIDOS,
            baseDateEpochMs = baseMs,
            nowEpochMs = baseMs
        )

        val dueCal = Calendar.getInstance(pyTz).apply { timeInMillis = result.dueDateEpochMs }
        assertEquals(Calendar.DECEMBER, dueCal.get(Calendar.MONTH))
        assertEquals(9, dueCal.get(Calendar.DAY_OF_MONTH))
        assertTrue(result.skippedHolidaysAndWeekends.any { it.contains("Virgen de Caacupé") })
    }

    @Test
    fun `citation verification classifies corpus match, modified norm, web official and unverified`() = runTest {
        val corpus = vectorRepo.getAllChunksOnce()
        assertTrue("Expected >= 20 official Paraguayan seed chunks", corpus.size >= 20)

        val responseText = """
            Conforme al Art. 137 de la Constitución Nacional y el Art. 245 del Código Procesal Penal (Ley 1286/98),
            también debe contrastarse la supuesta Ley 9999/25 para verificación.
        """.trimIndent()

        val items = CitationVerificationService.verifyCitations(
            responseText = responseText,
            groundingSources = listOf("Portal CSJ — https://www.csj.gov.py/jurisprudencia/"),
            corpusChunks = corpus
        )

        assertTrue(items.any { it.detectedReference.contains("137") && it.status == CitationVerificationStatus.VERIFICADA_CORPUS })
        assertTrue(items.any { it.detectedReference.contains("245") && it.status == CitationVerificationStatus.NORMA_CON_REFORMA })
        assertTrue(items.any { it.detectedReference.contains("9999/25") && it.status == CitationVerificationStatus.REQUIERE_VERIFICACION })
        assertTrue(items.any { it.officialUrl.contains("csj.gov.py") && it.status == CitationVerificationStatus.RESPALDO_WEB_OFICIAL })
    }

    @Test
    fun `vector repository enforces strict case isolation and vigencia filter`() = runTest {
        vectorRepo.indexCustomDocument(
            documentId = "doc_case_a",
            title = "Contrato Exclusivo Caso A",
            fuero = "Civil y Comercial",
            rawText = "Cláusula 1: Mutuo confidencial entre Alfa S.A. y Banco Regional por USD 120.000.",
            sourceLabel = "Expediente Caso A",
            caseId = "case_a",
            confidentialityLevel = "ESTRICTO"
        )
        vectorRepo.indexCustomDocument(
            documentId = "doc_case_b",
            title = "Contestación Privada Caso B",
            fuero = "Civil y Comercial",
            rawText = "Cláusula 1: Secreto comercial exclusivo de Beta S.R.L. sobre mutuo confidencial.",
            sourceLabel = "Expediente Caso B",
            caseId = "case_b",
            confidentialityLevel = "ESTRICTO"
        )

        val matchesForCaseA = vectorRepo.searchHybrid(
            query = "mutuo confidencial",
            onlyCustom = true,
            activeCaseId = "case_a"
        )
        assertTrue(matchesForCaseA.any { it.chunk.documentId == "doc_case_a" })
        assertFalse(matchesForCaseA.any { it.chunk.documentId == "doc_case_b" })

        val matchesWithNoActiveCase = vectorRepo.searchHybrid(
            query = "mutuo confidencial",
            onlyCustom = true,
            activeCaseId = null
        )
        assertTrue("Private case documents must not leak when no case is active", matchesWithNoActiveCase.isEmpty())

        val modifiedOnly = vectorRepo.searchHybrid(
            query = "",
            vigenciaFilter = "MODIFICADA",
            limit = 50
        )
        assertTrue(modifiedOnly.isNotEmpty())
        assertTrue(modifiedOnly.all { it.chunk.vigenciaStatus == "MODIFICADA" })

        vectorRepo.deleteCustomDocumentsByCase("case_a")
        val afterDeleteA = vectorRepo.searchHybrid(
            query = "mutuo",
            onlyCustom = true,
            activeCaseId = "case_a"
        )
        assertTrue(afterDeleteA.isEmpty())
    }

    @Test
    fun `conflict check and diff summary operate deterministically`() {
        val cases = listOf(
            LegalCaseRecord(
                id = "c1",
                caratula = "Juan Pérez c/ Constructora Sur S.A.",
                clientName = "Juan Pérez",
                counterparty = "Constructora Sur S.A.",
                status = "ACTIVO"
            ),
            LegalCaseRecord(
                id = "c_arch",
                caratula = "Archivado",
                clientName = "Empresa Vieja",
                counterparty = "Otro",
                status = "ARCHIVADO"
            )
        )
        val leads = listOf(
            ClientLeadRecord(id = "l1", clientName = "Constructora Sur S.A.", legalArea = "Civil", status = "NUEVO")
        )

        val conflict = CitationVerificationService.detectConflictOfInterest(
            proposedClient = "María Gómez",
            proposedCounterparty = "Juan Pérez",
            existingCases = cases,
            existingLeads = leads
        )
        assertTrue(conflict.hasConflict)
        assertTrue(conflict.warnings.any { it.contains("Juan Pérez") })

        val diff = CitationVerificationService.computeTextDiffSummary(
            versionA = "Cláusula Primera: Plazo 12 meses.\nCláusula Segunda: Mora automática.",
            versionB = "Cláusula Primera: Plazo 24 meses.\nCláusula Segunda: Mora automática.\nCláusula Tercera: Jurisdicción Asunción."
        )
        assertTrue(diff.any { it.changeType == "REMOVED" && it.lineText.contains("12 meses") })
        assertTrue(diff.any { it.changeType == "ADDED" && it.lineText.contains("24 meses") })
        assertTrue(diff.any { it.changeType == "ADDED" && it.lineText.contains("Jurisdicción Asunción") })
        assertTrue(diff.any { it.changeType == "UNCHANGED" && it.lineText.contains("Mora automática") })

        assertTrue("Catalog must contain at least 10 legal templates", ParaguayLegalCatalog.legalTemplates.size >= 10)
        assertTrue("Catalog must contain deadline rules", ParaguayLegalCatalog.deadlineRules.size >= 10)
    }
}
