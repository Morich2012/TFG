package es.upm.tfg.app.datos

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Las operaciones de la API que usa la app. Rutas relativas a /api/v1/. */
interface ApiTfg {

    /** Login, refresco o vinculación según {@code tipo} (CONTRASENA, TOKEN_REFRESCO, CODIGO_VINCULACION). */
    @POST("sesiones")
    suspend fun crearSesion(@Body peticion: Map<String, String?>): Sesion

    @DELETE("sesiones/actual")
    suspend fun cerrarSesion()

    @GET("familias/{familiaId}")
    suspend fun familia(@Path("familiaId") familiaId: Long): Familia

    @GET("familias/{familiaId}/miembros")
    suspend fun miembros(@Path("familiaId") familiaId: Long): List<Miembro>

    @GET("familias/{familiaId}/cuentas")
    suspend fun cuentas(@Path("familiaId") familiaId: Long): List<Cuenta>

    @GET("familias/{familiaId}/asignaciones")
    suspend fun asignaciones(
        @Path("familiaId") familiaId: Long,
        @Query("estado") estado: String? = null,
    ): List<Asignacion>

    @POST("familias/{familiaId}/asignaciones/{id}/entregas")
    suspend fun entregar(@Path("familiaId") familiaId: Long, @Path("id") asignacionId: Long): Asignacion

    @POST("familias/{familiaId}/asignaciones/{id}/revisiones")
    suspend fun revisar(
        @Path("familiaId") familiaId: Long,
        @Path("id") asignacionId: Long,
        @Header("Idempotency-Key") clave: String,
        @Body peticion: Map<String, String?>,
    ): Asignacion
}
