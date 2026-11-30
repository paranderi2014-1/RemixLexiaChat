package com.example.config

import android.util.Log
import com.example.BuildConfig
import com.example.data.remote.LexiaBackendClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

/**
 * Configuración centralizada y segura para acceder a parámetros de compilación
 * ([BuildConfig]) e inicializar los clientes de red de LexIAPY.
 */
object AppConfig {

    private const val TAG = "AppConfig"
    private const val CONNECT_TIMEOUT_SECONDS = 15L
    private const val READ_TIMEOUT_SECONDS = 60L
    private const val WRITE_TIMEOUT_SECONDS = 30L

    private val LOCAL_DEV_HOSTS = setOf("10.0.2.2", "localhost", "127.0.0.1")

    val isDebugBuild: Boolean
        get() = BuildConfig.DEBUG

    /**
     * Resultado de validar la URL configurada en `BuildConfig.FASTAPI_BASE_URL`.
     * Nunca lanza excepciones si la variable está vacía o mal formada.
     */
    val fastApiBaseUrlValidation: Result<String> by lazy {
        val raw = runCatching { BuildConfig.FASTAPI_BASE_URL }.getOrDefault("")
        validateFastApiBaseUrl(raw).onFailure { err ->
            Log.w(TAG, "BuildConfig.FASTAPI_BASE_URL inválido: ${err.message}")
        }
    }

    /**
     * URL base HTTPS validada del backend FastAPI proveniente de `BuildConfig`,
     * o cadena vacía si aún no se configuró o falló la validación.
     */
    val fastApiBaseUrl: String
        get() = fastApiBaseUrlValidation.getOrDefault("")

    /**
     * Mensaje descriptivo si `BuildConfig.FASTAPI_BASE_URL` contiene un valor no válido,
     * o `null` si está vacío (sin configurar) o válido.
     */
    val fastApiConfigError: String?
        get() = fastApiBaseUrlValidation.exceptionOrNull()?.localizedMessage

    val isFastApiConfigured: Boolean
        get() = fastApiBaseUrl.isNotEmpty()

    /**
     * Resuelve la URL efectiva priorizando una sobrescritura válida (por ejemplo,
     * guardada por el usuario en DataStore) y usando [fastApiBaseUrl] como respaldo seguro.
     */
    fun resolveFastApiBaseUrl(overrideUrl: String? = null): String {
        val candidate = overrideUrl?.trim().orEmpty()
        if (candidate.isNotEmpty()) {
            val validated = validateFastApiBaseUrl(candidate).getOrNull()
            if (!validated.isNullOrEmpty()) {
                return validated
            }
        }
        return fastApiBaseUrl
    }

    /**
     * Limpia comillas/espacios accidentales y valida que la URL use HTTPS
     * (permitiendo HTTP únicamente en hosts de desarrollo local).
     */
    fun validateFastApiBaseUrl(rawUrl: String?): Result<String> {
        val cleaned = rawUrl
            .orEmpty()
            .trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .trim()
            .trimEnd('/')

        if (cleaned.isEmpty()) return Result.success("")

        val parsed = cleaned.toHttpUrlOrNull()
            ?: return Result.failure(
                IllegalArgumentException("Ingresa una URL válida (ej. https://api.lexiapy.com).")
            )

        val host = parsed.host.lowercase()
        if (parsed.scheme.equals("http", ignoreCase = true) && host !in LOCAL_DEV_HOSTS) {
            return Result.failure(
                IllegalArgumentException(
                    "Por confidencialidad jurídica, usa HTTPS (HTTP solo se permite para desarrollo local 10.0.2.2/localhost)."
                )
            )
        }
        if (!parsed.scheme.equals("https", ignoreCase = true) &&
            !parsed.scheme.equals("http", ignoreCase = true)
        ) {
            return Result.failure(
                IllegalArgumentException("Esquema no soportado: usa https://")
            )
        }

        return Result.success(cleaned)
    }

    /**
     * Crea un cliente [OkHttpClient] preconfigurado con timeouts de producción y
     * logging básico en compilaciones debug con encabezados sensibles redactados.
     */
    fun createOkHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)

        if (isDebugBuild) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
                redactHeader("Cookie")
            }
            builder.addInterceptor(logging)
        }

        return builder.build()
    }

    /**
     * Inicializa [LexiaBackendClient] de forma segura a partir de [BuildConfig.FASTAPI_BASE_URL]
     * (o una URL de respaldo validada) y un [OkHttpClient] configurado.
     */
    fun createLexiaBackendClient(
        initialOverrideUrl: String? = null,
        httpClient: OkHttpClient = createOkHttpClient()
    ): LexiaBackendClient {
        return LexiaBackendClient(
            initialBaseUrl = resolveFastApiBaseUrl(initialOverrideUrl),
            httpClient = httpClient
        )
    }
}
