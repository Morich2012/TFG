package es.upm.tfg.app.datos;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

/** Operaciones del contrato que usa la app (mismas rutas que openapi.yaml). */
public interface Api {

    @POST("sesiones")
    Call<Dto.Sesion> crearSesion(@Body Dto.PeticionSesion peticion);

    @DELETE("sesiones/actual")
    Call<Void> cerrarSesion();

    @GET("familias/{familiaId}/miembros")
    Call<List<Dto.Miembro>> listarMiembros(@Path("familiaId") long familiaId);

    /** Código de un solo uso para vincular el móvil de un hijo (lo genera un adulto). */
    @POST("familias/{familiaId}/miembros/{miembroId}/codigos-vinculacion")
    Call<Dto.CodigoAcceso> generarCodigoVinculacion(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId);

    @GET("familias/{familiaId}/cuentas")
    Call<List<Dto.Cuenta>> listarCuentas(@Path("familiaId") long familiaId);

    /** Sin estado: las de hoy. Con estado=HECHA: las que esperan revisión. */
    @GET("familias/{familiaId}/asignaciones")
    Call<List<Dto.Asignacion>> listarAsignaciones(@Path("familiaId") long familiaId,
            @Query("estado") String estado);

    @POST("familias/{familiaId}/asignaciones/{asignacionId}/entregas")
    Call<Dto.Asignacion> marcarHecha(@Path("familiaId") long familiaId, @Path("asignacionId") long asignacionId);

    /** La Idempotency-Key evita pagar dos veces si la petición se repite (p. ej. mala cobertura). */
    @POST("familias/{familiaId}/asignaciones/{asignacionId}/revisiones")
    Call<Dto.Asignacion> revisarTarea(@Path("familiaId") long familiaId, @Path("asignacionId") long asignacionId,
            @Header("Idempotency-Key") String clave, @Body Dto.Revision revision);
}
