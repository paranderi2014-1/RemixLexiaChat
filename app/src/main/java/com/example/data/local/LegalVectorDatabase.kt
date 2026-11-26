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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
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
    val createdAtEpochMs: Long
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

    @Query("SELECT COUNT(*) FROM legal_chunks")
    suspend fun countChunks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(chunks: List<LegalChunkEntity>)

    @Query("DELETE FROM legal_chunks WHERE documentId = :documentId AND customDoc = 1")
    suspend fun deleteCustomDocument(documentId: String)
}

@Database(entities = [LegalChunkEntity::class], version = 1, exportSchema = false)
abstract class LegalVectorDatabase : RoomDatabase() {
    abstract fun legalChunkDao(): LegalChunkDao

    companion object {
        @Volatile
        private var INSTANCE: LegalVectorDatabase? = null

        fun getInstance(context: Context): LegalVectorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LegalVectorDatabase::class.java,
                    "lexiapy_vector_db"
                ).build().also { INSTANCE = it }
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
}

class LegalVectorRepository(private val database: LegalVectorDatabase) {
    private val dao = database.legalChunkDao()

    fun observeAllChunks(): Flow<List<LegalChunkEntity>> = dao.observeAllChunks()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (dao.countChunks() == 0) {
            dao.insertAll(buildSeedCorpus())
        }
    }

    suspend fun searchHybrid(
        query: String,
        expandedTerms: String = "",
        fueroFilter: String = "Todos",
        onlyCustom: Boolean = false,
        limit: Int = 12
    ): List<VectorSearchMatch> = withContext(Dispatchers.IO) {
        ensureSeeded()
        val all = dao.getAllChunksOnce().filter { chunk ->
            val fueroOk = fueroFilter == "Todos" || chunk.fuero.equals(fueroFilter, ignoreCase = true)
            val customOk = !onlyCustom || chunk.customDoc
            fueroOk && customOk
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

            val searchable = VectorMath.normalizeText("${chunk.documentTitle} ${chunk.articleRef} ${chunk.content}")
            val exactPhraseBoost = if (searchable.contains(normalizedQuery)) 0.35f else 0f
            val overlapCount = queryTokens.count { searchable.contains(it) }
            val lexicalScore = if (queryTokens.isNotEmpty()) overlapCount.toFloat() / queryTokens.size else 0f

            val totalScore = (cosine * 0.58f + lexicalScore * 0.32f + exactPhraseBoost).coerceIn(0f, 1f)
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
        sourceLabel: String = "Documento del Usuario"
    ): Int = withContext(Dispatchers.IO) {
        val cleanText = rawText.trim()
        require(cleanText.isNotEmpty()) { "El documento no contiene texto legible." }

        val blocks = splitIntoLegalChunks(cleanText)
        val now = System.currentTimeMillis()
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
                createdAtEpochMs = now + idx
            )
        }
        dao.insertAll(entities)
        entities.size
    }

    suspend fun deleteCustomDocument(documentId: String) = withContext(Dispatchers.IO) {
        dao.deleteCustomDocument(documentId)
    }

    private fun splitIntoLegalChunks(text: String): List<Pair<String, String>> {
        // Detect article boundaries ("Art. 12", "Artículo 12", "CAPÍTULO", or paragraph splits)
        val normalized = text.replace("\r\n", "\n")
        val articleRegex = Regex("(?m)(?=^(?:Art(?:ículo|\\.)?\\s*\\d+[^\\n]*|CAP[ÍI]TULO[^\\n]*|SECCI[ÓO]N[^\\n]*))", RegexOption.IGNORE_CASE)
        val rawSections = normalized.split(articleRegex).map { it.trim() }.filter { it.isNotEmpty() }

        val chunks = mutableListOf<Pair<String, String>>()
        val targetMaxChars = 650
        for (section in rawSections) {
            val firstLine = section.lineSequence().firstOrNull().orEmpty().trim()
            val header = if (firstLine.length <= 64 && firstLine.contains(Regex("Art|Cap|Sec|Ley|Acordada", RegexOption.IGNORE_CASE))) {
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
            val content: String
        )

        val seeds = listOf(
            SeedSpec(
                "cn_137", "cn_1992", "Constitución Nacional de la República del Paraguay (1992)",
                "Constitucional", "Art. 137 — De la supremacía de la Constitución",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "La ley suprema de la República es la Constitución. Esta, los tratados, convenios y acuerdos internacionales aprobados y ratificados, las leyes dictadas por el Congreso y otras disposiciones jurídicas de inferior jerarquía, sancionadas en consecuencia, integran el derecho positivo nacional en el orden de prelación enunciado. Carecen de validez todas las disposiciones o actos de autoridad opuestos a lo establecido en esta Constitución."
            ),
            SeedSpec(
                "cn_134", "cn_1992", "Constitución Nacional de la República del Paraguay (1992)",
                "Constitucional", "Art. 134 — Del Amparo",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Toda persona que por un acto u omisión, manifiestamente ilegítimo, de una autoridad o de un particular, se considere lesionada gravemente, o en peligro inminente de serlo en derechos o garantías consagrados en esta Constitución o en la ley, y que debido a la urgencia del caso no pudiera remediarse por la vía ordinaria, puede promover amparo ante el magistrado competente. El procedimiento será breve, sumario, gratuito, y de acción popular para los casos previstos en la ley."
            ),
            SeedSpec(
                "cn_132", "cn_1992", "Constitución Nacional de la República del Paraguay (1992)",
                "Constitucional", "Art. 132 — De la inconstitucionalidad",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "La Corte Suprema de Justicia tiene facultad para declarar la inconstitucionalidad de las normas jurídicas y de las resoluciones judiciales, en la forma y con los alcances establecidos en esta Constitución y en la ley."
            ),
            SeedSpec(
                "cn_16", "cn_1992", "Constitución Nacional de la República del Paraguay (1992)",
                "Constitucional", "Art. 16 — De la defensa en juicio",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "La defensa en juicio de las personas y de sus derechos es inviolable. Toda persona tiene derecho a ser juzgada por tribunales y jueces competentes, independientes e imparciales."
            ),
            SeedSpec(
                "cc_1989", "ley_1183_85", "Código Civil Paraguayo (Ley N° 1183/85)",
                "Civil y Comercial", "Art. 1989 — Prescripción adquisitiva larga (Usucapión)",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "El que poseyere ininterrumpidamente un inmueble durante veinte años sin oposición y sin distinción entre presentes y ausentes, adquiere el dominio de él sin necesidad de título ni de buena fe, la que en este caso se presume. Podrá pedir al juez que así lo declare por sentencia, la que servirá de título de propiedad para su inscripción en el Registro de Inmuebles."
            ),
            SeedSpec(
                "cc_1990", "ley_1183_85", "Código Civil Paraguayo (Ley N° 1183/85)",
                "Civil y Comercial", "Art. 1990 — Prescripción adquisitiva corta",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Quien hubiere adquirido un inmueble de buena fe y con justo título, obtendrá el dominio del mismo por la posesión continua de diez años."
            ),
            SeedSpec(
                "cc_1833", "ley_1183_85", "Código Civil Paraguayo (Ley N° 1183/85)",
                "Civil y Comercial", "Art. 1833 — Responsabilidad civil por hecho ilícito",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "El que comete un acto ilícito queda obligado a resarcir el daño. Si no mediare culpa, se debe igualmente indemnización en los casos previstos por la ley, directa o indirectamente."
            ),
            SeedSpec(
                "cpc_215", "ley_1337_88", "Código Procesal Civil (Ley N° 1337/88)",
                "Civil y Comercial", "Art. 215 — Requisitos de la demanda",
                "CSJ Legislación", "https://www.csj.gov.py/legislacion/",
                "La demanda será deducida por escrito y contendrá: el nombre y domicilio real del demandante; el nombre y domicilio del demandado; la cosa demandada, designándola con exactitud; los hechos en que se funde, explicados claramente; el derecho expuesto sucintamente; y la petición en términos claros y positivos."
            ),
            SeedSpec(
                "cpc_550", "ley_1337_88", "Código Procesal Civil (Ley N° 1337/88)",
                "Constitucional", "Art. 550 — Impugnación de inconstitucionalidad ante la CSJ",
                "CSJ Jurisprudencia", "https://www.csj.gov.py/jurisprudencia/",
                "Toda persona lesionada en sus legítimos derechos por leyes, decretos, reglamentos, ordenanzas municipales, resoluciones u otros actos administrativos que infrinjan en su aplicación los principios o normas de la Constitución, tendrá facultad de promover ante la Corte Suprema de Justicia la acción de inconstitucionalidad en el modo establecido por las disposiciones de este Capítulo."
            ),
            SeedSpec(
                "cp_14", "ley_1160_97", "Código Penal Paraguayo (Ley N° 1160/97)",
                "Penal", "Art. 14 — Definiciones legales y hecho punible",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Son crímenes los hechos punibles cuya sanción legal sea pena privativa de libertad mayor de cinco años. Son delitos los hechos punibles cuya sanción legal sea pena privativa de libertad de hasta cinco años, o multa. Para esta clasificación no se considerarán las circunstancias agravantes o atenuantes."
            ),
            SeedSpec(
                "cpp_301", "ley_1286_98", "Código Procesal Penal (Ley N° 1286/98)",
                "Penal", "Art. 301 — Acta de imputación del Ministerio Público",
                "Poder Judicial PY", "https://www.pj.gov.py/",
                "Cuando existan suficientes sospechas sobre la existencia del hecho y la participación del imputado, el representante del Ministerio Público formulará la imputación en un acta por la cual se informará al juez penal competente los datos del imputado, la relación sucinta del hecho que se le atribuye, los elementos de convicción existentes y el tiempo que estima necesario para formular acusación."
            ),
            SeedSpec(
                "ct_81", "ley_213_93", "Código del Trabajo del Paraguay (Ley N° 213/93)",
                "Laboral", "Art. 81 — Causas justificadas de despido por el empleador",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Enumera las causas justificadas de terminación del contrato por voluntad unilateral del empleador, entre ellas el engaño mediante certificados falsos, hurto o robo, actos de violencia contra el empleador o compañeros, daño material intencional y abandono o inasistencia injustificada consecutiva conforme al régimen legal."
            ),
            SeedSpec(
                "cna_3", "ley_1680_01", "Código de la Niñez y la Adolescencia (Ley N° 1680/01)",
                "Niñez y Adolescencia", "Art. 3 — Principio del Interés Superior",
                "BACN Leyes Paraguayas", "https://www.bacn.gov.py/leyes-paraguayas",
                "Toda medida que se adopte respecto al niño o adolescente estará fundada en su interés superior. Este principio estará dirigido a asegurar el desarrollo integral del niño o adolescente, así como el ejercicio y disfrute pleno de sus derechos y garantías."
            ),
            SeedSpec(
                "csj_exp_elec", "acordada_csj_eje", "Acordadas CSJ — Expediente y Trámite Judicial Electrónico",
                "Administrativo", "Acordada Reglamentaria — Notificaciones y Presentaciones Electrónicas",
                "CSJ Gestión", "https://www.csj.gov.py/gestion/",
                "El sistema de gestión electrónica de la Corte Suprema de Justicia habilita la presentación de escritos digitales, cédulas de notificación electrónica y liquidación de tasas a través del Portal de Gestión y Aplicaciones CSJ, garantizando trazabilidad horaria e integridad documental."
            )
        )

        return seeds.mapIndexed { idx, s ->
            val vec = VectorMath.embed("${s.docTitle} ${s.fuero} ${s.articleRef} ${s.content}")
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
                createdAtEpochMs = now + idx
            )
        }
    }
}
