package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.text.Normalizer
import kotlin.math.sqrt

@Entity(tableName = "legal_chunks")
data class LegalChunkEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val documentTitle: String,
    val fuero: String,
    val articleRef: String,
    val sourceName: String,
    val sourceUrl: String,
    val content: String,
    val customDoc: Boolean,
    val embeddingSerialized: String,
    val createdAtEpochMs: Long,
    val normNumber: String = "",
    val normDate: String = "",
    val organo: String = "",
    val vigenciaStatus: String = "VIGENTE",
    val normType: String = "LEY",
    val relatedNorms: String = "",
    val documentHash: String = "",
    val caseId: String = "",
    val confidentialityLevel: String = "ESTANDAR"
)

data class VectorSearchMatch(
    val chunk: LegalChunkEntity,
    val score: Float
)

@Dao
interface LegalChunkDao {
    @Query("SELECT * FROM legal_chunks ORDER BY customDoc DESC, createdAtEpochMs DESC")
    fun observeAllChunks(): Flow<List<LegalChunkEntity>>

    @Query("SELECT * FROM legal_chunks")
    suspend fun getAllChunksOnce(): List<LegalChunkEntity>

    @Query("SELECT id FROM legal_chunks WHERE customDoc = 0")
    suspend fun getSeedIds(): List<String>

    @Query("SELECT COUNT(*) FROM legal_chunks")
    suspend fun countChunks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(chunks: List<LegalChunkEntity>)

    @Query("DELETE FROM legal_chunks WHERE documentId = :documentId AND customDoc = 1")
    suspend fun deleteCustomDocument(documentId: String)

    @Query("DELETE FROM legal_chunks WHERE caseId = :caseId AND customDoc = 1")
    suspend fun deleteCustomDocumentsByCase(caseId: String)

    @Query("DELETE FROM legal_chunks WHERE customDoc = 1")
    suspend fun purgeAllCustomDocuments()
}

@Database(entities = [LegalChunkEntity::class], version = 2, exportSchema = false)
abstract class LegalVectorDatabase : RoomDatabase() {
    abstract fun legalChunkDao(): LegalChunkDao

    companion object {
        @Volatile
        private var INSTANCE: LegalVectorDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE legal_chunks ADD COLUMN normNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE legal_chunks ADD COLUMN normDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE legal_chunks ADD COLUMN organo TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE legal_chunks ADD COLUMN vigenciaStatus TEXT NOT NULL DEFAULT 'VIGENTE'")
                db.execSQL("ALTER TABLE legal_chunks ADD COLUMN normType TEXT NOT NULL DEFAULT 'LEY'")
                db.execSQL("ALTER TABLE legal_chunks ADD COLUMN relatedNorms TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE legal_chunks ADD COLUMN documentHash TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE legal_chunks ADD COLUMN caseId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE legal_chunks ADD COLUMN confidentialityLevel TEXT NOT NULL DEFAULT 'ESTANDAR'")
            }
        }

        fun getInstance(context: Context): LegalVectorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LegalVectorDatabase::class.java,
                    "lexiapy_vector_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object VectorMath {
    private const val DIMENSIONS = 128

    private val stopWords = setOf(
        "el", "la", "los", "las", "de", "del", "en", "y", "o", "a", "un", "una",
        "por", "para", "con", "sin", "sobre", "entre", "que", "se", "su", "sus",
        "al", "lo", "como", "mas", "pero", "si", "no", "es", "son", "ser", "esta"
    )

    fun normalizeText(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    fun tokenize(input: String): List<String> {
        return normalizeText(input)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && it !in stopWords }
    }

    fun embed(text: String): FloatArray {
        val vec = FloatArray(DIMENSIONS)
        val tokens = tokenize(text)
        if (tokens.isEmpty()) return vec

        // Unigram + character trigram + bigram semantic hashing for Spanish legal morphology
        for (i in tokens.indices) {
            val token = tokens[i]
            addHashedFeature(vec, token, 1.5f)
            if (token.length >= 5) {
                for (j in 0..token.length - 3) {
                    val trigram = token.substring(j, j + 3)
                    addHashedFeature(vec, trigram, 0.45f)
                }
            }
            if (i + 1 < tokens.size) {
                addHashedFeature(vec, "${token}_${tokens[i + 1]}", 1.2f)
            }
        }

        var norm = 0f
        for (v in vec) norm += v * v
        val denom = sqrt(norm)
        if (denom > 1e-6f) {
            for (i in vec.indices) vec[i] /= denom
        }
        return vec
    }

    private fun addHashedFeature(vec: FloatArray, feature: String, weight: Float) {
        val h1 = feature.hashCode()
        val idx = ((h1 and 0x7FFFFFFF) % DIMENSIONS)
        val sign = if ((h1 ushr 31) == 0) 1f else -1f
        vec[idx] += sign * weight
    }

    fun serialize(vec: FloatArray): String = vec.joinToString(",") { "%.5f".format(it) }

    fun deserialize(raw: String): FloatArray {
        if (raw.isBlank()) return FloatArray(DIMENSIONS)
        val parts = raw.split(",")
        return FloatArray(DIMENSIONS) { idx ->
            parts.getOrNull(idx)?.toFloatOrNull() ?: 0f
        }
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        val len = minOf(a.size, b.size)
        var dot = 0f
        for (i in 0 until len) dot += a[i] * b[i]
        return dot.coerceIn(-1f, 1f)
    }

    fun sha256Short(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}

class LegalVectorRepository(private val database: LegalVectorDatabase) {
    private val dao = database.legalChunkDao()

    fun observeAllChunks(): Flow<List<LegalChunkEntity>> = dao.observeAllChunks()

    suspend fun getAllChunksOnce(): List<LegalChunkEntity> = withContext(Dispatchers.IO) {
        ensureSeeded()
        dao.getAllChunksOnce()
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val seedCorpus = buildSeedCorpus()
        val existingSeedIds = dao.getSeedIds().toSet()
        val missingOrUpgraded = seedCorpus.filter { it.id !in existingSeedIds }
        if (missingOrUpgraded.isNotEmpty() || existingSeedIds.size < seedCorpus.size) {
            // Actualiza metadatos de vigencia en semillas oficiales sin tocar customDoc = 1
            dao.insertAll(seedCorpus)
        }
    }

    suspend fun searchHybrid(
        query: String,
        expandedTerms: String = "",
        fueroFilter: String = "Todos",
        onlyCustom: Boolean = false,
        vigenciaFilter: String = "Todas",
        sourceCategoryFilter: String = "Todas",
        activeCaseId: String? = null,
        limit: Int = 12
    ): List<VectorSearchMatch> = withContext(Dispatchers.IO) {
        ensureSeeded()
        val all = dao.getAllChunksOnce().filter { chunk ->
            val fueroOk = fueroFilter == "Todos" || chunk.fuero.equals(fueroFilter, ignoreCase = true)
            val customOk = !onlyCustom || chunk.customDoc
            val vigenciaOk = vigenciaFilter == "Todas" || chunk.vigenciaStatus.equals(vigenciaFilter, ignoreCase = true)
            val sourceOk = when (sourceCategoryFilter) {
                "Todas" -> true
                "BACN" -> chunk.sourceName.contains("BACN", ignoreCase = true)
                "CSJ" -> chunk.sourceName.contains("CSJ", ignoreCase = true)
                "Poder Judicial" -> chunk.sourceName.contains("Poder Judicial", ignoreCase = true) || chunk.sourceName.contains("PJ", ignoreCase = true)
                "Propios" -> chunk.customDoc
                else -> true
            }
            // Aislamiento estricto por expediente: documentos de un caso privado solo se recuperan si el caso está activo
            val caseIsolationOk = chunk.caseId.isBlank() || (!activeCaseId.isNullOrBlank() && chunk.caseId == activeCaseId)
            fueroOk && customOk && vigenciaOk && sourceOk && caseIsolationOk
        }

        if (query.isBlank()) {
            return@withContext all.take(limit).map { VectorSearchMatch(it, 1.0f) }
        }

        val combinedQuery = if (expandedTerms.isBlank()) query else "$query $expandedTerms"
        val queryVec = VectorMath.embed(combinedQuery)
        val queryTokens = VectorMath.tokenize(query).toSet()
        val normalizedQuery = VectorMath.normalizeText(query)

        all.map { chunk ->
            val chunkVec = VectorMath.deserialize(chunk.embeddingSerialized)
            val cosine = VectorMath.cosineSimilarity(queryVec, chunkVec).coerceAtLeast(0f)

            val searchable = VectorMath.normalizeText(
                "${chunk.documentTitle} ${chunk.articleRef} ${chunk.normNumber} ${chunk.relatedNorms} ${chunk.content}"
            )
            val exactPhraseBoost = if (searchable.contains(normalizedQuery)) 0.35f else 0f
            val overlapCount = queryTokens.count { searchable.contains(it) }
            val lexicalScore = if (queryTokens.isNotEmpty()) overlapCount.toFloat() / queryTokens.size else 0f
            val caseBoost = if (!activeCaseId.isNullOrBlank() && chunk.caseId == activeCaseId) 0.12f else 0f

            val totalScore = (cosine * 0.55f + lexicalScore * 0.30f + exactPhraseBoost + caseBoost).coerceIn(0f, 1f)
            VectorSearchMatch(chunk, totalScore)
        }
            .filter { it.score > 0.08f }
            .sortedByDescending { it.score }
            .take(limit)
    }

    suspend fun indexCustomDocument(
        documentId: String,
        title: String,
        fuero: String,
        rawText: String,
        sourceLabel: String = "Documento del Usuario",
        caseId: String = "",
        confidentialityLevel: String = "ESTANDAR"
    ): Int = withContext(Dispatchers.IO) {
        val cleanText = rawText.trim()
        require(cleanText.isNotEmpty()) { "El documento no contiene texto legible." }

        val blocks = splitIntoLegalChunks(cleanText)
        val now = System.currentTimeMillis()
        val docHash = VectorMath.sha256Short(cleanText)
        val entities = blocks.mapIndexed { idx, (articleHint, chunkBody) ->
            val embedSource = "$title $fuero $articleHint $chunkBody"
            val vec = VectorMath.embed(embedSource)
            LegalChunkEntity(
                id = "${documentId}_chunk_${idx + 1}",
                documentId = documentId,
                documentTitle = title,
                fuero = fuero,
                articleRef = articleHint.ifBlank { "Sección ${idx + 1}" },
                sourceName = sourceLabel,
                sourceUrl = "local://document/$documentId",
                content = chunkBody,
                customDoc = true,
                embeddingSerialized = VectorMath.serialize(vec),
                createdAtEpochMs = now + idx,
                normNumber = "",
                normDate = "",
                organo = sourceLabel,
                vigenciaStatus = "VIGENTE",
                normType = if (caseId.isNotBlank()) "EXPEDIENTE" else "DOCUMENTO_PROPIO",
                relatedNorms = if (caseId.isNotBlank()) "Vinculado al expediente $caseId" else "",
                documentHash = docHash,
                caseId = caseId,
                confidentialityLevel = confidentialityLevel
            )
        }
        dao.insertAll(entities)
        entities.size
    }

    suspend fun deleteCustomDocument(documentId: String) = withContext(Dispatchers.IO) {
        dao.deleteCustomDocument(documentId)
    }

    suspend fun deleteCustomDocumentsByCase(caseId: String) = withContext(Dispatchers.IO) {
        dao.deleteCustomDocumentsByCase(caseId)
    }

    suspend fun purgeAllCustomDocuments() = withContext(Dispatchers.IO) {
        dao.purgeAllCustomDocuments()
    }

    private fun splitIntoLegalChunks(text: String): List<Pair<String, String>> {
        val normalized = text.replace("\r\n", "\n")
        val articleRegex = Regex(
            "(?m)(?=^(?:Art(?:ículo|\\.)?\\s*\\d+[^\\n]*|CAP[ÍI]TULO[^\\n]*|SECCI[ÓO]N[^\\n]*|CL[ÁA]USULA[^\\n]*))",
            RegexOption.IGNORE_CASE
        )
        val rawSections = normalized.split(articleRegex).map { it.trim() }.filter { it.isNotEmpty() }

        val chunks = mutableListOf<Pair<String, String>>()
        val targetMaxChars = 650
        for (section in rawSections) {
            val firstLine = section.lineSequence().firstOrNull().orEmpty().trim()
            val header = if (firstLine.length <= 68 && firstLine.contains(Regex("Art|Cap|Sec|Ley|Acordada|Cláusula|Clausula", RegexOption.IGNORE_CASE))) {
                firstLine
            } else {
                ""
            }
            if (section.length <= targetMaxChars) {
                chunks.add(header to section)
            } else {
                val paragraphs = section.split(Regex("\n{2,}"))
                val buffer = StringBuilder()
                for (p in paragraphs) {
                    if (buffer.length + p.length + 2 > targetMaxChars && buffer.isNotEmpty()) {
                        chunks.add(header to buffer.toString().trim())
                        buffer.clear()
                    }
                    if (buffer.isNotEmpty()) buffer.append("\n\n")
                    buffer.append(p.trim())
                }
                if (buffer.isNotEmpty()) {
                    chunks.add(header to buffer.toString().trim())
                }
            }
        }
        return chunks.take(500)
    }

    private fun buildSeedCorpus(): List<LegalChunkEntity> {
        val now = 1700000000000L
        data class SeedSpec(
            val id: String,
            val docId: String,
            val docTitle: String,
            val fuero: String,
            val articleRef: String,
            val sourceName: String,
            val sourceUrl: String,
            val content: String,
            val normNumber: String = "",
            val normDate: String = "",
            val organo: String = "",
            val vigenciaStatus: String = "VIGENTE",
            val normType: String = "LEY",
            val relatedNorms: String = ""
        )

        val seeds = listOf(
            SeedSpec(
                "cn_137", "cn_1992", "Constitución Nacional de la República del Paraguay (1992)",
                "Constitucional", "Art. 137 — De la supremacía de la Constitución",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "La ley suprema de la República es la Constitución. Esta, los tratados, convenios y acuerdos internacionales aprobados y ratificados, las leyes dictadas por el Congreso y otras disposiciones jurídicas de inferior jerarquía, sancionadas en consecuencia, integran el derecho positivo nacional en el orden de prelación enunciado. Carecen de validez todas las disposiciones o actos de autoridad opuestos a lo establecido en esta Constitución.",
                normNumber = "Constitución 1992", normDate = "20/06/1992", organo = "Convención Nacional Constituyente",
                vigenciaStatus = "VIGENTE", normType = "CONSTITUCION", relatedNorms = "Art. 132 CN, Art. 260 CN"
            ),
            SeedSpec(
                "cn_134", "cn_1992", "Constitución Nacional de la República del Paraguay (1992)",
                "Constitucional", "Art. 134 — Del Amparo",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Toda persona que por un acto u omisión, manifiestamente ilegítimo, de una autoridad o de un particular, se considere lesionada gravemente, o en peligro inminente de serlo en derechos o garantías consagrados en esta Constitución o en la ley, y que debido a la urgencia del caso no pudiera remediarse por la vía ordinaria, puede promover amparo ante el magistrado competente. El procedimiento será breve, sumario, gratuito, y de acción popular para los casos previstos en la ley.",
                normNumber = "Constitución 1992", normDate = "20/06/1992", organo = "Convención Nacional Constituyente",
                vigenciaStatus = "REGLAMENTADA", normType = "CONSTITUCION", relatedNorms = "Reglamentada por Arts. 565–588 CPC"
            ),
            SeedSpec(
                "cn_132", "cn_1992", "Constitución Nacional de la República del Paraguay (1992)",
                "Constitucional", "Art. 132 — De la inconstitucionalidad",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "La Corte Suprema de Justicia tiene facultad para declarar la inconstitucionalidad de las normas jurídicas y de las resoluciones judiciales, en la forma y con los alcances establecidos en esta Constitución y en la ley.",
                normNumber = "Constitución 1992", normDate = "20/06/1992", organo = "Convención Nacional Constituyente",
                vigenciaStatus = "REGLAMENTADA", normType = "CONSTITUCION", relatedNorms = "Arts. 259, 260 CN; Ley N° 609/95; Arts. 550–564 CPC"
            ),
            SeedSpec(
                "cn_16", "cn_1992", "Constitución Nacional de la República del Paraguay (1992)",
                "Constitucional", "Art. 16 — De la defensa en juicio",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "La defensa en juicio de las personas y de sus derechos es inviolable. Toda persona tiene derecho a ser juzgada por tribunales y jueces competentes, independientes e imparciales.",
                normNumber = "Constitución 1992", normDate = "20/06/1992", organo = "Convención Nacional Constituyente",
                vigenciaStatus = "VIGENTE", normType = "CONSTITUCION", relatedNorms = "Art. 17 CN (Derechos procesales)"
            ),
            SeedSpec(
                "cn_256", "cn_1992", "Constitución Nacional de la República del Paraguay (1992)",
                "Constitucional", "Art. 256 — De la forma de los juicios y fundamentación",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Los juicios podrán ser orales y públicos, en la forma y en la medida que la ley determine. Toda sentencia judicial debe estar fundada en esta Constitución y en la ley. La crítica a los fallos es libre.",
                normNumber = "Constitución 1992", normDate = "20/06/1992", organo = "Convención Nacional Constituyente",
                vigenciaStatus = "VIGENTE", normType = "CONSTITUCION", relatedNorms = "Art. 15 CPC (Deber de fundar)"
            ),
            SeedSpec(
                "ley_609_95", "ley_609_95", "Ley N° 609/95 — Que organiza la Corte Suprema de Justicia",
                "Constitucional", "Arts. 11–14 — Competencia de la Sala Constitucional",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Corresponde a la Sala Constitucional conocer y resolver sobre la inconstitucionalidad de las leyes y otros instrumentos normativos, así como declarar la inconstitucionalidad de resoluciones judiciales por vía de acción o excepción, con efecto inter partes salvo derogación legislativa.",
                normNumber = "Ley N° 609/95", normDate = "23/06/1995", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "LEY", relatedNorms = "Arts. 259, 260 CN; Arts. 550–564 CPC"
            ),
            SeedSpec(
                "cc_1989", "ley_1183_85", "Código Civil Paraguayo (Ley N° 1183/85)",
                "Civil y Comercial", "Art. 1989 — Prescripción adquisitiva larga (Usucapión)",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "El que poseyere ininterrumpidamente un inmueble durante veinte años sin oposición y sin distinción entre presentes y ausentes, adquiere el dominio de él sin necesidad de título ni de buena fe, la que en este caso se presume. Podrá pedir al juez que así lo declare por sentencia, la que servirá de título de propiedad para su inscripción en el Registro de Inmuebles.",
                normNumber = "Ley N° 1183/85", normDate = "18/12/1985", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Art. 1990 CC; Art. 1992 CC"
            ),
            SeedSpec(
                "cc_1990", "ley_1183_85", "Código Civil Paraguayo (Ley N° 1183/85)",
                "Civil y Comercial", "Art. 1990 — Prescripción adquisitiva corta",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Quien hubiere adquirido un inmueble de buena fe y con justo título, obtendrá el dominio del mismo por la posesión continua de diez años.",
                normNumber = "Ley N° 1183/85", normDate = "18/12/1985", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Art. 1989 CC"
            ),
            SeedSpec(
                "cc_1833", "ley_1183_85", "Código Civil Paraguayo (Ley N° 1183/85)",
                "Civil y Comercial", "Art. 1833 — Responsabilidad civil por hecho ilícito",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "El que comete un acto ilícito queda obligado a resarcir el daño. Si no mediare culpa, se debe igualmente indemnización en los casos previstos por la ley, directa o indirectamente.",
                normNumber = "Ley N° 1183/85", normDate = "18/12/1985", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Arts. 1834–1856 CC; Art. 1846 responsabilidad objetiva"
            ),
            SeedSpec(
                "cc_715", "ley_1183_85", "Código Civil Paraguayo (Ley N° 1183/85)",
                "Civil y Comercial", "Art. 715 — Fuerza obligatoria de los contratos y buena fe",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Las convenciones hechas en los contratos forman para las partes una regla a la cual deben someterse como a la ley misma, y deben ser cumplidas de buena fe. Ellas obligan a lo que esté expresado, y a todas las consecuencias virtualmente comprendidas.",
                normNumber = "Ley N° 1183/85", normDate = "18/12/1985", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Art. 689 CC (autonomía de la voluntad); Art. 372 CC"
            ),
            SeedSpec(
                "cc_424", "ley_1183_85", "Código Civil Paraguayo (Ley N° 1183/85)",
                "Civil y Comercial", "Art. 424 — Constitución en mora del deudor",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "En las obligaciones a plazo la mora se produce por el solo vencimiento de aquel. Si el plazo no estuviere expresamente convenido, pero resultare de la naturaleza y circunstancias de la obligación, el acreedor deberá interpelar al deudor para constituirlo en mora.",
                normNumber = "Ley N° 1183/85", normDate = "18/12/1985", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Art. 423 CC; Art. 475 CC intereses moratorios"
            ),
            SeedSpec(
                "cpc_215", "ley_1337_88", "Código Procesal Civil (Ley N° 1337/88)",
                "Civil y Comercial", "Art. 215 — Requisitos de la demanda",
                "CSJ Legislación", "https://www.csj.gov.py/legislacion/",
                "La demanda será deducida por escrito y contendrá: el nombre y domicilio real del demandante; el nombre y domicilio del demandado; la cosa demandada, designándola con exactitud; los hechos en que se funde, explicados claramente; el derecho expuesto sucintamente; y la petición en términos claros y positivos.",
                normNumber = "Ley N° 1337/88", normDate = "04/11/1988", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Art. 219 CPC (agregación documental)"
            ),
            SeedSpec(
                "cpc_222", "ley_1337_88", "Código Procesal Civil (Ley N° 1337/88)",
                "Civil y Comercial", "Art. 222 — Traslado de la demanda ordinaria (18 días)",
                "CSJ Legislación", "https://www.csj.gov.py/legislacion/",
                "Presentada la demanda en la forma prescripta, el juez dará traslado de ella al demandado, citándolo y emplazándolo para que la conteste dentro del plazo de diez y ocho días.",
                normNumber = "Ley N° 1337/88", normDate = "04/11/1988", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Art. 147 CPC (cómputo); Art. 235 CPC (contestación)"
            ),
            SeedSpec(
                "cpc_147", "ley_1337_88", "Código Procesal Civil (Ley N° 1337/88)",
                "Civil y Comercial", "Art. 147 — Cómputo de los plazos procesales",
                "CSJ Legislación", "https://www.csj.gov.py/legislacion/",
                "Los plazos procesales comenzarán a correr desde el día siguiente hábil al de la notificación, salvo disposición en contrario. Solo se computarán los días hábiles judiciales, excluyendo sábados, domingos y feriados nacionales o asuetos decretados por la Corte Suprema de Justicia.",
                normNumber = "Ley N° 1337/88", normDate = "04/11/1988", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Art. 145 CPC (perentoriedad); Art. 149 CPC (ampliación)"
            ),
            SeedSpec(
                "cpc_439", "ley_1337_88", "Código Procesal Civil (Ley N° 1337/88)",
                "Civil y Comercial", "Art. 439 — Procedencia y títulos del Juicio Ejecutivo",
                "CSJ Legislación", "https://www.csj.gov.py/legislacion/",
                "Procederá la ejecución siempre que en virtud de un título que traiga aparejada ejecución se demande por obligación exigible de dar cantidad líquida de dinero. Traen aparejada ejecución los instrumentos públicos, instrumentos privados reconocidos, letras de cambio, pagarés y cheques rechazados.",
                normNumber = "Ley N° 1337/88", normDate = "04/11/1988", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Arts. 448, 460, 462 CPC (excepciones ejecutivas)"
            ),
            SeedSpec(
                "cpc_550", "ley_1337_88", "Código Procesal Civil (Ley N° 1337/88)",
                "Constitucional", "Art. 550 — Impugnación de inconstitucionalidad ante la CSJ",
                "CSJ Jurisprudencia", "https://www.csj.gov.py/jurisprudencia/",
                "Toda persona lesionada en sus legítimos derechos por leyes, decretos, reglamentos, ordenanzas municipales, resoluciones u otros actos administrativos que infrinjan en su aplicación los principios o normas de la Constitución, tendrá facultad de promover ante la Corte Suprema de Justicia la acción de inconstitucionalidad en el modo establecido por las disposiciones de este Capítulo.",
                normNumber = "Ley N° 1337/88", normDate = "04/11/1988", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Art. 557 CPC (plazo 9 días); Art. 132 CN"
            ),
            SeedSpec(
                "cp_14", "ley_1160_97", "Código Penal Paraguayo (Ley N° 1160/97)",
                "Penal", "Art. 14 — Definiciones legales y clasificación de hechos punibles",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Son crímenes los hechos punibles cuya sanción legal sea pena privativa de libertad mayor de cinco años. Son delitos los hechos punibles cuya sanción legal sea pena privativa de libertad de hasta cinco años, o multa. Para esta clasificación no se considerarán las circunstancias agravantes o atenuantes.",
                normNumber = "Ley N° 1160/97", normDate = "26/11/1997", organo = "Congreso Nacional",
                vigenciaStatus = "MODIFICADA", normType = "CODIGO", relatedNorms = "Modificado parcialmente por Ley N° 3440/08 en tipos penales específicos"
            ),
            SeedSpec(
                "cpp_301", "ley_1286_98", "Código Procesal Penal (Ley N° 1286/98)",
                "Penal", "Art. 301 — Acta de imputación del Ministerio Público",
                "Poder Judicial PY", "https://www.pj.gov.py/",
                "Cuando existan suficientes sospechas sobre la existencia del hecho y la participación del imputado, el representante del Ministerio Público formulará la imputación en un acta por la cual se informará al juez penal competente los datos del imputado, la relación sucinta del hecho que se le atribuye, los elementos de convicción existentes y el tiempo que estima necesario para formular acusación.",
                normNumber = "Ley N° 1286/98", normDate = "08/07/1998", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Art. 302 CPP; Art. 242 CPP (audiencia imposición de medidas)"
            ),
            SeedSpec(
                "cpp_245", "ley_1286_98", "Código Procesal Penal (Ley N° 1286/98)",
                "Penal", "Art. 245 — Medidas alternativas o sustitutivas a la prisión preventiva",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Siempre que el peligro de fuga o de obstrucción pueda ser evitado por la aplicación de otra medida menos gravosa para la libertad del imputado, el juez impondrá arresto domiciliario, obligación de presentarse periódicamente, prohibición de salir del país o caución real o personal.",
                normNumber = "Ley N° 1286/98", normDate = "08/07/1998", organo = "Congreso Nacional",
                vigenciaStatus = "MODIFICADA", normType = "CODIGO", relatedNorms = "Modificado por Ley N° 4431/11 y Ley N° 6350/19 (criterios de aplicación)"
            ),
            SeedSpec(
                "ct_81", "ley_213_93", "Código del Trabajo del Paraguay (Ley N° 213/93)",
                "Laboral", "Art. 81 — Causas justificadas de despido por el empleador",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Enumera las causas justificadas de terminación del contrato por voluntad unilateral del empleador, entre ellas el engaño mediante certificados falsos, hurto o robo, actos de violencia contra el empleador o compañeros, daño material intencional y abandono o inasistencia injustificada consecutiva conforme al régimen legal.",
                normNumber = "Ley N° 213/93", normDate = "29/10/1993", organo = "Congreso Nacional",
                vigenciaStatus = "MODIFICADA", normType = "CODIGO", relatedNorms = "Modificado y complementado por Ley N° 496/95; Art. 91 CT (indemnización)"
            ),
            SeedSpec(
                "ct_91", "ley_213_93", "Código del Trabajo del Paraguay (Ley N° 213/93)",
                "Laboral", "Art. 91 — Indemnización por despido injustificado",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "En caso de despido sin justa causa dispuesto por el empleador, habiendo o no mediado preaviso, éste deberá abonar al trabajador una indemnización equivalente a quince salarios diarios por cada año de servicio o fracción superior a seis meses, calculada sobre el promedio de salarios de los últimos seis meses.",
                normNumber = "Ley N° 213/93", normDate = "29/10/1993", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Art. 87 CT (preaviso); Art. 95 CT (estabilidad a los 10 años)"
            ),
            SeedSpec(
                "cna_3", "ley_1680_01", "Código de la Niñez y la Adolescencia (Ley N° 1680/01)",
                "Niñez y Adolescencia", "Art. 3 — Principio del Interés Superior",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Toda medida que se adopte respecto al niño o adolescente estará fundada en su interés superior. Este principio estará dirigido a asegurar el desarrollo integral del niño o adolescente, así como el ejercicio y disfrute pleno de sus derechos y garantías.",
                normNumber = "Ley N° 1680/01", normDate = "30/05/2001", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "CODIGO", relatedNorms = "Art. 54 CN; Art. 185 CNA (asistencia alimenticia)"
            ),
            SeedSpec(
                "ley_6822_21", "ley_6822_21", "Ley N° 6822/21 — De los Servicios de Confianza y Transacciones Electrónicas",
                "Civil y Comercial", "Arts. 20–24 — Firma Electrónica Cualificada y Valor Probatorio",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "La firma electrónica cualificada tendrá el mismo valor jurídico y probatorio que la firma manuscrita respecto de los datos consignados en forma electrónica, siempre que cumpla los requisitos de autenticidad e integridad emitidos por un prestador acreditado.",
                normNumber = "Ley N° 6822/21", normDate = "30/12/2021", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "LEY", relatedNorms = "Deroga Ley N° 4017/10; Art. 375 CC; Acordadas CSJ sobre expediente electrónico"
            ),
            SeedSpec(
                "ley_6534_20", "ley_6534_20", "Ley N° 6534/20 — De Protección de Datos Personales Crediticios",
                "Administrativo", "Arts. 4–10 — Consentimiento, Confidencialidad y Derecho al Olvido",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Toda persona tiene derecho a conocer, actualizar, rectificar o suprimir sus datos personales crediticios y a exigir reserva y finalidad lícita en el tratamiento automatizado de información sensible.",
                normNumber = "Ley N° 6534/20", normDate = "27/10/2020", organo = "Congreso Nacional",
                vigenciaStatus = "VIGENTE", normType = "LEY", relatedNorms = "Art. 135 CN (Habeas Data)"
            ),
            SeedSpec(
                "csj_exp_elec", "acordada_csj_eje", "Acordadas CSJ — Expediente y Trámite Judicial Electrónico",
                "Administrativo", "Acordada Reglamentaria — Notificaciones y Presentaciones Electrónicas",
                "CSJ Gestión", "https://www.csj.gov.py/gestion/",
                "El sistema de gestión electrónica de la Corte Suprema de Justicia habilita la presentación de escritos digitales, cédulas de notificación electrónica y liquidación de tasas a través del Portal de Gestión y Aplicaciones CSJ, garantizando trazabilidad horaria e integridad documental.",
                normNumber = "Acordadas EJE CSJ", normDate = "2020-2025", organo = "Corte Suprema de Justicia",
                vigenciaStatus = "REGLAMENTADA", normType = "ACORDADA", relatedNorms = "Ley N° 6822/21; Portal apps.csj.gov.py"
            ),
            SeedSpec(
                "csj_jur_sent_256", "csj_jur_const", "Jurisprudencia CSJ — Sala Constitucional sobre Sentencia Arbitraria",
                "Constitucional", "Doctrina CSJ — Motivación suficiente y congruencia (Art. 256 CN)",
                "CSJ Jurisprudencia", "https://www.csj.gov.py/jurisprudencia/",
                "La Sala Constitucional de la Corte Suprema de Justicia sostiene de manera reiterada que deviene arbitraria toda resolución judicial que prescinde de pruebas decisivas incorporadas válidamente al proceso, omite pronunciarse sobre defensas conducentes o carece de fundamentación normativa suficiente conforme al Art. 256 de la Constitución Nacional.",
                normNumber = "Criterio Jurisprudencial CSJ", normDate = "Doctrina consolidada", organo = "Sala Constitucional CSJ",
                vigenciaStatus = "VIGENTE", normType = "JURISPRUDENCIA", relatedNorms = "Art. 256 CN; Art. 15 CPC"
            )
        )

        return seeds.mapIndexed { idx, s ->
            val vec = VectorMath.embed("${s.docTitle} ${s.fuero} ${s.articleRef} ${s.normNumber} ${s.content}")
            LegalChunkEntity(
                id = s.id,
                documentId = s.docId,
                documentTitle = s.docTitle,
                fuero = s.fuero,
                articleRef = s.articleRef,
                sourceName = s.sourceName,
                sourceUrl = s.sourceUrl,
                content = s.content,
                customDoc = false,
                embeddingSerialized = VectorMath.serialize(vec),
                createdAtEpochMs = now + idx,
                normNumber = s.normNumber,
                normDate = s.normDate,
                organo = s.organo,
                vigenciaStatus = s.vigenciaStatus,
                normType = s.normType,
                relatedNorms = s.relatedNorms,
                documentHash = VectorMath.sha256Short(s.content),
                caseId = "",
                confidentialityLevel = "ESTANDAR"
            )
        }
    }
}
