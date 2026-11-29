package es.upm.tfg.app.datos

import android.content.Context
import android.os.Build
import com.google.gson.Gson
import es.upm.tfg.app.BuildConfig
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Punto único de acceso a la API. Guarda la sesión actual, añade el token a cada petición y,
 * cuando caduca (401), lo renueva con el token de refresco y repite la petición.
 */
class Repositorio(contexto: Context) {

    private val almacen = AlmacenSesion(contexto.applicationContext)
    private val gson = Gson()

    private val _sesion = MutableStateFlow<Sesion?>(null)
    val sesion: StateFlow<Sesion?> = _sesion

    /** Cliente sin autenticación, para crear y renovar sesiones. */
    private val apiPublica: ApiTfg = retrofit(OkHttpClient.Builder().tiempos().build())

    val api: ApiTfg = retrofit(
        OkHttpClient.Builder()
            .tiempos()
            .addInterceptor { cadena ->
                val token = _sesion.value?.tokenAcceso
                val peticion = cadena.request().newBuilder()
                if (token != null) peticion.header("Authorization", "Bearer $token")
                cadena.proceed(peticion.build())
            }
            .authenticator(RenovarToken())
            .build(),
    )

    // ------------------------------------------------------------ sesión

    /**
     * Al abrir la app: si hay sesión guardada, la renueva. Devuelve false si hay que entrar de nuevo.
     * Sin conexión lanza [ErrorApp] y conserva la sesión guardada para el siguiente intento.
     */
    suspend fun recuperarSesion(): Boolean {
        val guardada = almacen.leer() ?: return false
        return try {
            iniciar(apiPublica.crearSesion(mapOf("tipo" to "TOKEN_REFRESCO", "tokenRefresco" to guardada.tokenRefresco)))
            true
        } catch (e: HttpException) {
            almacen.borrar()
            false
        } catch (e: IOException) {
            throw ErrorApp("No hay conexión con el servidor. ¿Está arrancado el backend?")
        }
    }

    suspend fun entrarAdulto(email: String, contrasena: String) = llamar {
        iniciar(
            apiPublica.crearSesion(
                mapOf("tipo" to "CONTRASENA", "email" to email.trim(), "contrasena" to contrasena,
                    "nombreDispositivo" to nombreDispositivo()),
            ),
        )
    }

    /** El móvil del hijo canjea el código que genera un adulto (RF-04). */
    suspend fun vincular(codigo: String) = llamar {
        iniciar(
            apiPublica.crearSesion(
                mapOf("tipo" to "CODIGO_VINCULACION", "codigo" to codigo.trim().uppercase(),
                    "nombreDispositivo" to nombreDispositivo()),
            ),
        )
    }

    suspend fun salir() {
        runCatching { api.cerrarSesion() }
        almacen.borrar()
        _sesion.value = null
    }

    private fun iniciar(sesion: Sesion) {
        almacen.guardar(sesion)
        _sesion.value = sesion
    }

    // ------------------------------------------------------------ llamadas

    /** Ejecuta una llamada y convierte los errores HTTP en un [ErrorApp] con el texto de la API. */
    suspend fun <T> llamar(bloque: suspend () -> T): T = try {
        bloque()
    } catch (e: HttpException) {
        val problema = runCatching { gson.fromJson(e.response()?.errorBody()?.string(), Problema::class.java) }.getOrNull()
        throw ErrorApp(problema?.detail ?: problema?.title ?: "Algo ha fallado (${e.code()})", problema?.codigo)
    } catch (e: IOException) {
        throw ErrorApp("No hay conexión con el servidor. ¿Está arrancado el backend?")
    }

    fun nuevaClave(): String = UUID.randomUUID().toString()

    private inner class RenovarToken : Authenticator {
        // synchronized: si varias peticiones caducan a la vez, solo una renueva; el token de
        // refresco se rota en cada uso y usarlo dos veces cerraría la sesión.
        @Synchronized
        override fun authenticate(route: Route?, response: Response): Request? {
            // Si ya se ha intentado una vez, no se insiste: hay que volver a entrar.
            if (response.priorResponse != null) return null
            val actual = _sesion.value ?: return null
            val usado = response.request.header("Authorization")?.removePrefix("Bearer ")
            if (usado != actual.tokenAcceso) {
                // Otra petición ya lo ha renovado mientras esta esperaba.
                return response.request.newBuilder().header("Authorization", "Bearer ${actual.tokenAcceso}").build()
            }
            val nueva = try {
                runBlocking {
                    apiPublica.crearSesion(mapOf("tipo" to "TOKEN_REFRESCO", "tokenRefresco" to actual.tokenRefresco))
                }
            } catch (e: HttpException) {
                // El servidor rechaza el token de refresco (revocado o usado): hay que volver a entrar.
                almacen.borrar()
                _sesion.value = null
                return null
            } catch (e: IOException) {
                // Sin conexión no se cierra la sesión: la petición falla y se reintenta más tarde.
                return null
            }
            iniciar(nueva)
            return response.request.newBuilder().header("Authorization", "Bearer ${nueva.tokenAcceso}").build()
        }
    }

    private fun retrofit(cliente: OkHttpClient): ApiTfg = Retrofit.Builder()
        .baseUrl(BuildConfig.API_URL)
        .client(cliente)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()
        .create(ApiTfg::class.java)

    private fun OkHttpClient.Builder.tiempos() =
        connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS)

    private fun nombreDispositivo() = "${Build.MANUFACTURER} ${Build.MODEL}".take(60)
}
