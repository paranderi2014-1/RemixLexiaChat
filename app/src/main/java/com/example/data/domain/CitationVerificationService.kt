package com.example.data.domain

import com.example.data.catalog.ParaguayLegalCatalog
import com.example.data.local.LegalChunkEntity
import com.example.data.remote.ClientLeadRecord
import com.example.data.remote.LegalCaseRecord
import java.text.Normalizer

enum class CitationVerificationStatus(val label: String) {
    VERIFICADA_CORPUS("Verificada en Corpus"),
    RESPALDO_WEB_OFICIAL("Respaldo Web Oficial"),
    NORMA_CON_REFORMA("Vigente con Reforma / Atención"),
    REQUIERE_VERIFICACION("Requiere Verificación Manual")
}

data class VerifiedCitationItem(
    val detectedReference: String,
    val status: CitationVerificationStatus,
    val matchedDocumentTitle: String,
    val matchedArticle: String,
    val vigenciaStatus: String,
    val officialUrl: String,
    val excerpt: String,
    val diagnosticNote: String
)

data class DiffSegment(
    val changeType: String, // ADDED, REMOVED, UNCHANGED
    val lineText: String
)

data class ConflictCheckResult(
    val hasConflict: Boolean,
    val warnings: List<String>
)

object CitationVerificationService {

    private val articleRegex = Regex(
        """Art(?:ículo|\.)?\s*\d+[°º]?(?:\s+(?:de\s+la|del)\s+(?:Constituci[oó]n(?:\s+Nacional)?|C[oó]digo\s+(?:Civil(?:\s+Paraguayo)?|Penal(?:\s+Paraguayo)?|Procesal\s+Civil|Procesal\s+Penal|del\s+Trabajo|de\s+la\s+Ni[ñn]ez(?:\s+y\s+la\s+Adolescencia)?|Electoral|Aduanero|Sanitario|de\s+Organizaci[oó]n\s+Judicial)|Ley\s*(?:N[°º]?\s*)?\d{2,5}/\d{2,4}|CPC|CPP|CPT|CC|CP|CT|CN|CNA))?""",
        RegexOption.IGNORE_CASE
    )
    private val lawRegex = Regex(
        """Ley\s*(?:N[°º]?\s*)?\d{2,5}/\d{2,4}""",
        RegexOption.IGNORE_CASE
    )
    private val acordadaRegex = Regex(
        """Acordada\s*(?:N[°º]?\s*)?\d{2,5}""",
        RegexOption.IGNORE_CASE
    )
    private val urlRegex = Regex("""https?://[^\s)\]>]+""")

    fun verifyCitations(
        responseText: String,
        groundingSources: List<String>,
        corpusChunks: List<LegalChunkEntity>
    ): List<VerifiedCitationItem> {
        val candidates = linkedSetOf<String>()

        lawRegex.findAll(responseText).forEach { candidates.add(it.value.trim()) }
        articleRegex.findAll(responseText).forEach { candidates.add(it.value.trim()) }
        acordadaRegex.findAll(responseText).forEach { candidates.add(it.value.trim()) }
        groundingSources.forEach { src ->
            if (src.isNotBlank()) candidates.add(src.trim())
        }

        if (candidates.isEmpty()) {
            return listOf(
                VerifiedCitationItem(
                    detectedReference = "Texto sin cita normativa explícita",
                    status = CitationVerificationStatus.REQUIERE_VERIFICACION,
                    matchedDocumentTitle = "Sin coincidencia directa",
                    matchedArticle = "-",
                    vigenciaStatus = "REQUIERE_VERIFICACION",
                    officialUrl = "https://www.bacn.gov.py/leyes-paraguayas",
                    excerpt = "No se detectaron artículos ni leyes numeradas en esta respuesta. Contrastá manualmente en BACN o CSJ.",
                    diagnosticNote = "Cautela académica: validá norma aplicable antes de usar en escritos."
                )
            )
        }

        return candidates.take(12).map { ref ->
            val normRef = normalize(ref)
            val extractedNum = Regex("""\d{1,5}(?:/\d{2,4})?""").find(normRef)?.value

            val bestChunk = corpusChunks.maxByOrNull { chunk ->
                val chunkSearch = normalize("${chunk.documentTitle} ${chunk.articleRef} ${chunk.normNumber} ${chunk.content}")
                var score = 0
                if (normRef.isNotBlank() && chunkSearch.contains(normRef)) score += 10
                if (extractedNum != null && chunkSearch.contains(extractedNum)) score += 6
                val words = normRef.split(" ").filter { it.length >= 4 }
                score += words.count { chunkSearch.contains(it) } * 2
                score
            }?.takeIf { chunk ->
                val chunkSearch = normalize("${chunk.documentTitle} ${chunk.articleRef} ${chunk.normNumber}")
                (extractedNum != null && chunkSearch.contains(extractedNum)) ||
                    (normRef.length >= 6 && chunkSearch.contains(normRef))
            }

            val detectedUrl = urlRegex.find(ref)?.value

            val isOfficialDomain = (detectedUrl ?: bestChunk?.sourceUrl.orEmpty()).let { url ->
                ParaguayLegalCatalog.officialDomains.any { dom -> url.contains(dom, ignoreCase = true) }
            }

            when {
                bestChunk != null && bestChunk.vigenciaStatus in listOf("MODIFICADA", "DEROGADA") -> {
                    VerifiedCitationItem(
                        detectedReference = ref,
                        status = CitationVerificationStatus.NORMA_CON_REFORMA,
                        matchedDocumentTitle = bestChunk.documentTitle,
                        matchedArticle = bestChunk.articleRef,
                        vigenciaStatus = bestChunk.vigenciaStatus,
                        officialUrl = bestChunk.sourceUrl,
                        excerpt = bestChunk.content.take(320),
                        diagnosticNote = "Atención de vigencia (${bestChunk.vigenciaStatus}): ${bestChunk.relatedNorms.ifBlank { "Revisar reformas en BACN" }}."
                    )
                }

                bestChunk != null -> {
                    VerifiedCitationItem(
                        detectedReference = ref,
                        status = CitationVerificationStatus.VERIFICADA_CORPUS,
                        matchedDocumentTitle = bestChunk.documentTitle,
                        matchedArticle = bestChunk.articleRef,
                        vigenciaStatus = bestChunk.vigenciaStatus,
                        officialUrl = bestChunk.sourceUrl,
                        excerpt = bestChunk.content.take(320),
                        diagnosticNote = "Coincidencia exacta con fragmento controlado (${bestChunk.sourceName})."
                    )
                }

                isOfficialDomain && detectedUrl != null -> {
                    VerifiedCitationItem(
                        detectedReference = ref,
                        status = CitationVerificationStatus.RESPALDO_WEB_OFICIAL,
                        matchedDocumentTitle = ref.substringBefore(" — "),
                        matchedArticle = "Fuente web oficial paraguaya",
                        vigenciaStatus = "VIGENTE",
                        officialUrl = detectedUrl,
                        excerpt = "Referenciada mediante búsqueda en dominio oficial del Paraguay ($detectedUrl).",
                        diagnosticNote = "Abrir enlace oficial para confirmar texto literal completo."
                    )
                }

                else -> {
                    VerifiedCitationItem(
                        detectedReference = ref,
                        status = CitationVerificationStatus.REQUIERE_VERIFICACION,
                        matchedDocumentTitle = "No localizada en índice local",
                        matchedArticle = ref,
                        vigenciaStatus = "REQUIERE_VERIFICACION",
                        officialUrl = "https://www.csj.gov.py/legislacion/",
                        excerpt = "Esta referencia no coincide literalmente con el corpus local ni con URL oficial adjunta.",
                        diagnosticNote = "Verificar en BACN o CSJ Legislación antes de presentar ante juzgado."
                    )
                }
            }
        }
    }

    fun computeTextDiffSummary(versionA: String, versionB: String): List<DiffSegment> {
        val linesA = versionA.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val linesB = versionB.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val setA = linesA.toSet()
        val setB = linesB.toSet()
        val result = mutableListOf<DiffSegment>()

        linesA.forEach { line ->
            if (line !in setB) {
                result.add(DiffSegment("REMOVED", line))
            }
        }
        linesB.forEach { line ->
            if (line in setA) {
                result.add(DiffSegment("UNCHANGED", line))
            } else {
                result.add(DiffSegment("ADDED", line))
            }
        }
        return result.take(80)
    }

    fun detectConflictOfInterest(
        proposedClient: String,
        proposedCounterparty: String,
        existingCases: List<LegalCaseRecord>,
        existingLeads: List<ClientLeadRecord>,
        ignoreCaseId: String? = null
    ): ConflictCheckResult {
        val normClient = normalize(proposedClient)
        val normCounter = normalize(proposedCounterparty)
        if (normClient.length < 3 && normCounter.length < 3) {
            return ConflictCheckResult(false, emptyList())
        }

        val warnings = mutableListOf<String>()
        existingCases.filter { it.id != ignoreCaseId && it.status != "ARCHIVADO" }.forEach { c ->
            val existingClient = normalize(c.clientName)
            val existingCounter = normalize(c.counterparty)
            if (normCounter.length >= 3 && existingClient.contains(normCounter)) {
                warnings.add("Posible conflicto: la contraparte propuesta ('$proposedCounterparty') figura como cliente activo en '${c.caratula}'.")
            }
            if (normClient.length >= 3 && existingCounter.length >= 3 && existingCounter.contains(normClient)) {
                warnings.add("Posible conflicto: el cliente propuesto ('$proposedClient') figura como contraparte en '${c.caratula}'.")
            }
        }

        existingLeads.filter { it.status != "DESCARTADO" }.forEach { l ->
            val leadName = normalize(l.clientName)
            if (normCounter.length >= 3 && leadName.contains(normCounter)) {
                warnings.add("Alerta en captación: '$proposedCounterparty' ya realizó una consulta previa (${l.legalArea}).")
            }
        }

        return ConflictCheckResult(
            hasConflict = warnings.isNotEmpty(),
            warnings = warnings.distinct()
        )
    }

    private fun normalize(raw: String): String {
        val decomposed = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").trim()
    }
}
