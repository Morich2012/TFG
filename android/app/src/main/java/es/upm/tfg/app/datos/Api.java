package es.upm.tfg.app.datos;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/** Operaciones del contrato que usa la app (mismas rutas que openapi.yaml). */
public interface Api {

    @POST("sesiones")
    Call<Dto.Sesion> crearSesion(@Body Dto.PeticionSesion peticion);

    /** Crea la familia con su adulto administrador y devuelve ya la sesión abierta. */
    @POST("familias")
    Call<Dto.Sesion> registrarFamilia(@Body Dto.Registro registro);

    @POST("familias/{familiaId}/miembros")
    Call<Dto.Miembro> altaHijo(@Path("familiaId") long familiaId, @Body Dto.AltaHijo hijo);

    // ---- Tareas (adulto)

    @GET("plantillas-tarea")
    Call<List<Dto.PlantillaTarea>> plantillasTareas();

    // ---- Mis plantillas (V28): las del catálogo con los cambios de la familia, y las suyas

    @GET("familias/{familiaId}/plantillas-tarea")
    Call<List<Dto.PlantillaTarea>> listarPlantillasTarea(@Path("familiaId") long familiaId);

    @POST("familias/{familiaId}/plantillas-tarea")
    Call<Dto.PlantillaTarea> crearPlantillaTarea(@Path("familiaId") long familiaId, @Body Dto.NuevaPlantillaTarea p);

    @PATCH("familias/{familiaId}/plantillas-tarea/{plantillaId}")
    Call<Dto.PlantillaTarea> editarPlantillaTarea(@Path("familiaId") long familiaId, @Path("plantillaId") long id,
            @Body Dto.CambiosPlantilla cambios);

    @DELETE("familias/{familiaId}/plantillas-tarea/{plantillaId}")
    Call<Void> quitarPlantillaTarea(@Path("familiaId") long familiaId, @Path("plantillaId") long id);

    @GET("familias/{familiaId}/plantillas-recompensa")
    Call<List<Dto.PlantillaRecompensa>> listarPlantillasRecompensa(@Path("familiaId") long familiaId);

    @POST("familias/{familiaId}/plantillas-recompensa")
    Call<Dto.PlantillaRecompensa> crearPlantillaRecompensa(@Path("familiaId") long familiaId,
            @Body Dto.NuevaPlantillaRecompensa p);

    @PATCH("familias/{familiaId}/plantillas-recompensa/{plantillaId}")
    Call<Dto.PlantillaRecompensa> editarPlantillaRecompensa(@Path("familiaId") long familiaId,
            @Path("plantillaId") long id, @Body Dto.CambiosPlantilla cambios);

    @DELETE("familias/{familiaId}/plantillas-recompensa/{plantillaId}")
    Call<Void> quitarPlantillaRecompensa(@Path("familiaId") long familiaId, @Path("plantillaId") long id);

    @GET("familias/{familiaId}/tareas")
    Call<List<Dto.Tarea>> listarTareas(@Path("familiaId") long familiaId);

    @POST("familias/{familiaId}/tareas")
    Call<Dto.Tarea> crearTarea(@Path("familiaId") long familiaId, @Body Dto.NuevaTarea tarea);

    /** Solo cambian los campos que vienen; lo ya asignado conserva su recompensa pactada. */
    @PATCH("familias/{familiaId}/tareas/{tareaId}")
    Call<Dto.Tarea> editarTarea(@Path("familiaId") long familiaId, @Path("tareaId") long tareaId,
            @Body Dto.CambiosTarea cambios);

    @DELETE("familias/{familiaId}/tareas/{tareaId}")
    Call<Void> archivarTarea(@Path("familiaId") long familiaId, @Path("tareaId") long tareaId);

    @DELETE("sesiones/actual")
    Call<Void> cerrarSesion();

    /** RGPD art. 17: borra la familia y todos sus datos. Solo el administrador. */
    @DELETE("familias/{familiaId}")
    Call<Void> borrarFamilia(@Path("familiaId") long familiaId);

    @GET("familias/{familiaId}/miembros")
    Call<List<Dto.Miembro>> listarMiembros(@Path("familiaId") long familiaId);

    /** Código para que un segundo adulto se una a la familia (solo el administrador; dura 48 h). */
    @POST("familias/{familiaId}/invitaciones")
    Call<Dto.CodigoAcceso> invitarAdulto(@Path("familiaId") long familiaId);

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

    @GET("familias/{familiaId}")
    Call<Dto.Familia> obtenerFamilia(@Path("familiaId") long familiaId);

    /** Solo se usa para cambiar el avatar de un hijo desde su ficha. */
    @PATCH("familias/{familiaId}/miembros/{miembroId}")
    Call<Dto.Miembro> editarMiembro(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId,
                                    @Body Dto.CambioAvatar cambios);

    @PATCH("familias/{familiaId}")
    Call<Dto.Familia> editarFamilia(@Path("familiaId") long familiaId, @Body Dto.CambiosFamilia cambios);

    /** Un hijo envía monedas a un hermano (RF-13). */
    /** Ingreso (cantidad positiva) o retirada (negativa) manual en el monedero de un hijo (RF-12). */
    @POST("familias/{familiaId}/ajustes")
    Call<Dto.Movimiento> ajusteManual(@Path("familiaId") long familiaId, @Header("Idempotency-Key") String clave,
            @Body Dto.Ajuste ajuste);

    /** Baja de un hijo: se anonimiza y se desvinculan sus móviles (solo el administrador, RF-05). */
    @DELETE("familias/{familiaId}/miembros/{miembroId}")
    Call<Void> bajaMiembro(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId);

    @POST("familias/{familiaId}/transferencias")
    Call<Dto.Movimiento> transferir(@Path("familiaId") long familiaId, @Header("Idempotency-Key") String clave,
            @Body Dto.Transferencia transferencia);

    @GET("familias/{familiaId}/categorias")
    Call<List<Dto.Categoria>> listarCategorias(@Path("familiaId") long familiaId);

    // ---- Tienda

    @GET("plantillas-recompensa")
    Call<List<Dto.PlantillaRecompensa>> plantillasRecompensas();

    @GET("familias/{familiaId}/recompensas")
    Call<List<Dto.Recompensa>> listarRecompensas(@Path("familiaId") long familiaId);

    /** Cómo ha cambiado el precio de una recompensa (alta, edición, inflación), RF-17. */
    @GET("familias/{familiaId}/recompensas/{recompensaId}/precios")
    Call<List<Dto.PrecioHistorico>> historialPrecios(@Path("familiaId") long familiaId,
            @Path("recompensaId") long recompensaId);

    @POST("familias/{familiaId}/recompensas")
    Call<Dto.Recompensa> crearRecompensa(@Path("familiaId") long familiaId, @Body Dto.NuevaRecompensa recompensa);

    @DELETE("familias/{familiaId}/recompensas/{recompensaId}")
    Call<Void> archivarRecompensa(@Path("familiaId") long familiaId, @Path("recompensaId") long recompensaId);

    @POST("familias/{familiaId}/compras")
    Call<Dto.Compra> comprarRecompensa(@Path("familiaId") long familiaId, @Header("Idempotency-Key") String clave,
            @Body Dto.NuevaCompra compra);

    /** estado null: todas. Un hijo solo recibe las suyas. */
    @GET("familias/{familiaId}/compras")
    Call<List<Dto.Compra>> listarCompras(@Path("familiaId") long familiaId, @Query("estado") String estado);

    @PUT("familias/{familiaId}/compras/{compraId}/entrega")
    Call<Dto.Compra> entregarCompra(@Path("familiaId") long familiaId, @Path("compraId") long compraId);

    @PUT("familias/{familiaId}/compras/{compraId}/cancelacion")
    Call<Dto.Compra> cancelarCompra(@Path("familiaId") long familiaId, @Path("compraId") long compraId);

    @GET("familias/{familiaId}/adelantos")
    Call<List<Dto.Adelanto>> listarAdelantos(@Path("familiaId") long familiaId, @Query("estado") String estado);

    @POST("familias/{familiaId}/adelantos")
    Call<Dto.Adelanto> pedirAdelanto(@Path("familiaId") long familiaId, @Body Dto.Cantidad cantidad);

    @PUT("familias/{familiaId}/adelantos/{adelantoId}/resolucion")
    Call<Dto.Adelanto> resolverAdelanto(@Path("familiaId") long familiaId, @Path("adelantoId") long adelantoId,
            @Body Dto.ResolucionAdelanto resolucion);

    @GET("familias/{familiaId}/avisos")
    Call<List<Dto.Aviso>> listarAvisos(@Path("familiaId") long familiaId, @Query("desde") String desde);

    @POST("familias/{familiaId}/prestamos")
    Call<Dto.Prestamo> pedirPrestamo(@Path("familiaId") long familiaId, @Body Dto.NuevoPrestamo prestamo);

    @GET("familias/{familiaId}/prestamos")
    Call<List<Dto.Prestamo>> listarPrestamos(@Path("familiaId") long familiaId, @Query("estado") String estado);

    @PUT("familias/{familiaId}/prestamos/{prestamoId}/estado")
    Call<Dto.Prestamo> cambiarEstadoPrestamo(@Path("familiaId") long familiaId, @Path("prestamoId") long prestamoId,
            @Body Dto.EstadoPrestamo estado);

    @GET("familias/{familiaId}/bote")
    Call<Dto.Bote> obtenerBote(@Path("familiaId") long familiaId);

    @PUT("familias/{familiaId}/bote")
    Call<Dto.Bote> configurarBote(@Path("familiaId") long familiaId, @Body Dto.ConfigBote config);

    @POST("familias/{familiaId}/bote/gastos")
    Call<Dto.Bote> gastarBote(@Path("familiaId") long familiaId, @Header("Idempotency-Key") String clave,
            @Body Dto.GastoBote gasto);

    // ---- Clan: muro y megahucha
    @GET("familias/{familiaId}/muro")
    Call<List<Dto.MensajeMuro>> listarMuro(@Path("familiaId") long familiaId);

    @POST("familias/{familiaId}/muro")
    Call<Dto.MensajeMuro> escribirMuro(@Path("familiaId") long familiaId, @Body Dto.NuevoMensajeMuro mensaje);

    @DELETE("familias/{familiaId}/muro/{mensajeId}")
    Call<Void> borrarMensajeMuro(@Path("familiaId") long familiaId, @Path("mensajeId") long mensajeId);

    @PUT("familias/{familiaId}/muro/{mensajeId}/reacciones/{miembroId}")
    Call<Dto.MensajeMuro> reaccionarMuro(@Path("familiaId") long familiaId, @Path("mensajeId") long mensajeId,
            @Path("miembroId") long miembroId, @Body Dto.ReaccionMuro reaccion);

    @DELETE("familias/{familiaId}/muro/{mensajeId}/reacciones/{miembroId}")
    Call<Dto.MensajeMuro> quitarReaccionMuro(@Path("familiaId") long familiaId, @Path("mensajeId") long mensajeId,
            @Path("miembroId") long miembroId);

    @GET("familias/{familiaId}/megahucha")
    Call<Dto.Megahucha> obtenerMegahucha(@Path("familiaId") long familiaId);

    @PUT("familias/{familiaId}/megahucha")
    Call<Dto.Megahucha> configurarMegahucha(@Path("familiaId") long familiaId, @Body Dto.ConfigMegahucha config);

    @POST("familias/{familiaId}/megahucha/aportaciones")
    Call<Dto.Megahucha> aportarMegahucha(@Path("familiaId") long familiaId, @Header("Idempotency-Key") String clave,
            @Body Dto.AportacionMegahucha aportacion);

    @POST("familias/{familiaId}/megahucha/usos")
    Call<Dto.Megahucha> usarMegahucha(@Path("familiaId") long familiaId, @Header("Idempotency-Key") String clave);

    // ---- Aprende

    @GET("familias/{familiaId}/videos")
    Call<List<Dto.Video>> listarVideos(@Path("familiaId") long familiaId, @Query("hijoId") Long hijoId);

    @POST("familias/{familiaId}/videos")
    Call<Dto.Video> anadirVideo(@Path("familiaId") long familiaId, @Body Dto.NuevoVideo video);

    @DELETE("familias/{familiaId}/videos/{videoId}")
    Call<Void> borrarVideo(@Path("familiaId") long familiaId, @Path("videoId") long videoId);

    @PUT("familias/{familiaId}/videos/{videoId}/oculto")
    Call<Dto.Video> ocultarVideo(@Path("familiaId") long familiaId, @Path("videoId") long videoId,
            @Body Dto.VideoOculto oculto);

    @PUT("familias/{familiaId}/videos/{videoId}/recomendaciones/{hijoId}")
    Call<Dto.Video> recomendarVideo(@Path("familiaId") long familiaId, @Path("videoId") long videoId,
            @Path("hijoId") long hijoId);

    @DELETE("familias/{familiaId}/videos/{videoId}/recomendaciones/{hijoId}")
    Call<Dto.Video> quitarRecomendacion(@Path("familiaId") long familiaId, @Path("videoId") long videoId,
            @Path("hijoId") long hijoId);

    @POST("familias/{familiaId}/videos/{videoId}/visualizaciones")
    Call<Dto.Visualizacion> verVideo(@Path("familiaId") long familiaId, @Path("videoId") long videoId,
            @Body Dto.RespuestaVideo respuesta);

    @GET("familias/{familiaId}/comparaciones/hoy")
    Call<Dto.Comparacion> obtenerComparacion(@Path("familiaId") long familiaId);

    @PUT("familias/{familiaId}/comparaciones/{comparacionId}/respuesta")
    Call<Dto.Comparacion> responderComparacion(@Path("familiaId") long familiaId,
            @Path("comparacionId") long comparacionId, @Body Dto.RespuestaComparacion respuesta);

    @GET("familias/{familiaId}/servicios")
    Call<List<Dto.Servicio>> listarServicios(@Path("familiaId") long familiaId);

    @POST("familias/{familiaId}/servicios")
    Call<Dto.Servicio> ofrecerServicio(@Path("familiaId") long familiaId, @Body Dto.NuevoServicio servicio);

    @DELETE("familias/{familiaId}/servicios/{servicioId}")
    Call<Void> retirarServicio(@Path("familiaId") long familiaId, @Path("servicioId") long servicioId);

    @POST("familias/{familiaId}/servicios/{servicioId}/contratos")
    Call<Dto.Contrato> contratarServicio(@Path("familiaId") long familiaId, @Path("servicioId") long servicioId);

    @GET("familias/{familiaId}/contratos")
    Call<List<Dto.Contrato>> listarContratos(@Path("familiaId") long familiaId, @Query("estado") String estado);

    @PUT("familias/{familiaId}/contratos/{contratoId}/estado")
    Call<Dto.Contrato> cambiarEstadoContrato(@Path("familiaId") long familiaId, @Path("contratoId") long contratoId,
            @Body Dto.EstadoContrato estado);

    @GET("familias/{familiaId}/suscripciones")
    Call<List<Dto.Suscripcion>> listarSuscripciones(@Path("familiaId") long familiaId, @Query("estado") String estado);

    @POST("familias/{familiaId}/suscripciones")
    Call<Dto.Suscripcion> suscribirse(@Path("familiaId") long familiaId, @Body Dto.NuevaSuscripcion peticion);

    @PUT("familias/{familiaId}/suscripciones/{suscripcionId}/estado")
    Call<Dto.Suscripcion> cambiarEstadoSuscripcion(@Path("familiaId") long familiaId,
            @Path("suscripcionId") long suscripcionId, @Body Dto.EstadoSuscripcion estado);

    @GET("familias/{familiaId}/deseos")
    Call<List<Dto.Deseo>> listarDeseos(@Path("familiaId") long familiaId, @Query("estado") String estado);

    @POST("familias/{familiaId}/deseos")
    Call<Dto.Deseo> apuntarDeseo(@Path("familiaId") long familiaId, @Body Dto.NuevoDeseo deseo);

    @DELETE("familias/{familiaId}/deseos/{deseoId}")
    Call<Void> descartarDeseo(@Path("familiaId") long familiaId, @Path("deseoId") long deseoId);

    @POST("familias/{familiaId}/canjes")
    Call<Dto.PagoPendiente> canjearEuros(@Path("familiaId") long familiaId, @Header("Idempotency-Key") String clave,
            @Body Dto.Cantidad cantidad);

    @GET("familias/{familiaId}/pagos-pendientes")
    Call<List<Dto.PagoPendiente>> listarPagosPendientes(@Path("familiaId") long familiaId);

    @PUT("familias/{familiaId}/pagos-pendientes/{pagoId}/pago")
    Call<Dto.PagoPendiente> marcarPagado(@Path("familiaId") long familiaId, @Path("pagoId") long pagoId);

    // ---- Huchas e interés

    @POST("familias/{familiaId}/huchas")
    Call<Dto.Cuenta> crearHucha(@Path("familiaId") long familiaId, @Body Dto.NuevaHucha hucha);

    @DELETE("familias/{familiaId}/huchas/{huchaId}")
    Call<Void> cerrarHucha(@Path("familiaId") long familiaId, @Path("huchaId") long huchaId);

    @POST("familias/{familiaId}/huchas/{huchaId}/aportaciones")
    Call<Dto.Movimiento> aportarHucha(@Path("familiaId") long familiaId, @Path("huchaId") long huchaId,
            @Header("Idempotency-Key") String clave, @Body Dto.Cantidad cantidad);

    @POST("familias/{familiaId}/huchas/{huchaId}/retiradas")
    Call<Dto.Movimiento> retirarHucha(@Path("familiaId") long familiaId, @Path("huchaId") long huchaId,
            @Header("Idempotency-Key") String clave, @Body Dto.Cantidad cantidad);

    /** Bloquea la hucha hasta una fecha a cambio de un premio (RF-20). */
    @POST("familias/{familiaId}/huchas/{huchaId}/donaciones")
    Call<Dto.Donacion> donarHucha(@Path("familiaId") long familiaId, @Path("huchaId") long huchaId,
            @Header("Idempotency-Key") String clave, @Body Dto.Cantidad cantidad);

    @GET("familias/{familiaId}/donaciones")
    Call<List<Dto.Donacion>> listarDonaciones(@Path("familiaId") long familiaId, @Query("estado") String estado);

    @PUT("familias/{familiaId}/donaciones/{donacionId}/entrega")
    Call<Dto.Donacion> entregarDonacion(@Path("familiaId") long familiaId, @Path("donacionId") long donacionId,
            @Body Dto.EntregaDonacion entrega);

    @PUT("familias/{familiaId}/huchas/{huchaId}/bloqueo")
    Call<Dto.Cuenta> bloquearHucha(@Path("familiaId") long familiaId, @Path("huchaId") long huchaId,
            @Body Dto.Bloqueo bloqueo);

    /** 404 (NO_ENCONTRADO) si la familia aún no tiene regla de interés. */
    @GET("familias/{familiaId}/reglas/interes")
    Call<Dto.ReglaInteres> obtenerInteres(@Path("familiaId") long familiaId);

    @PUT("familias/{familiaId}/reglas/interes")
    Call<Dto.ReglaInteres> configurarInteres(@Path("familiaId") long familiaId, @Body Dto.ReglaInteres regla);

    // ---- Presupuesto

    /** semana: su lunes (AAAA-MM-DD) o "actual". 404 (NO_ENCONTRADO) si no hay presupuesto. */
    @GET("familias/{familiaId}/miembros/{miembroId}/presupuestos/{semana}")
    Call<Dto.Presupuesto> obtenerPresupuesto(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId,
            @Path("semana") String semana);

    @PUT("familias/{familiaId}/miembros/{miembroId}/presupuestos/{semana}")
    Call<Dto.Presupuesto> definirPresupuesto(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId,
            @Path("semana") String semana, @Body Dto.DefinirPresupuesto presupuesto);

    // ---- Retos

    @POST("familias/{familiaId}/retos")
    Call<Dto.Reto> proponerReto(@Path("familiaId") long familiaId, @Body Dto.NuevoReto reto);

    /** El hijo recibe solo los suyos; el adulto, todos o los de hijoId. */
    @GET("familias/{familiaId}/retos")
    Call<List<Dto.Reto>> listarRetos(@Path("familiaId") long familiaId, @Query("hijoId") Long hijoId);

    @PUT("familias/{familiaId}/retos/{retoId}/aceptacion")
    Call<Dto.Reto> aceptarReto(@Path("familiaId") long familiaId, @Path("retoId") long retoId);

    @PUT("familias/{familiaId}/retos/{retoId}/retirada")
    Call<Dto.Reto> retirarReto(@Path("familiaId") long familiaId, @Path("retoId") long retoId);

    @GET("familias/{familiaId}/cuentas/{cuentaId}/movimientos")
    Call<Dto.PaginaMovimientos> listarMovimientos(@Path("familiaId") long familiaId, @Path("cuentaId") long cuentaId,
            @Query("desde") String desde, @Query("tamano") int tamano);

    // ---- Felicitaciones
    @POST("familias/{familiaId}/miembros/{miembroId}/felicitaciones")
    Call<Dto.Felicitacion> felicitar(@Path("familiaId") long familiaId, @Path("miembroId") long hijoId,
            @Body Dto.NuevaFelicitacion felicitacion);

    @GET("familias/{familiaId}/miembros/{miembroId}/felicitaciones")
    Call<List<Dto.Felicitacion>> listarFelicitaciones(@Path("familiaId") long familiaId,
            @Path("miembroId") long hijoId, @Query("sinLeer") boolean sinLeer);

    @PUT("familias/{familiaId}/felicitaciones/{felicitacionId}/lectura")
    Call<Dto.Felicitacion> leerFelicitacion(@Path("familiaId") long familiaId,
            @Path("felicitacionId") long felicitacionId);

    // ---- Paga e inflación

    /** 404 (NO_ENCONTRADO) si el hijo no tiene paga. */
    @GET("familias/{familiaId}/miembros/{miembroId}/paga")
    Call<Dto.ReglaPaga> obtenerPaga(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId);

    @PUT("familias/{familiaId}/miembros/{miembroId}/paga")
    Call<Dto.ReglaPaga> configurarPaga(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId,
            @Body Dto.ReglaPaga regla);

    @DELETE("familias/{familiaId}/miembros/{miembroId}/paga")
    Call<Void> quitarPaga(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId);

    /** 404 (NO_ENCONTRADO) si la familia aún no tiene regla de inflación. */
    @GET("familias/{familiaId}/reglas/inflacion")
    Call<Dto.ReglaInflacion> obtenerInflacion(@Path("familiaId") long familiaId);

    @PUT("familias/{familiaId}/reglas/inflacion")
    Call<Dto.ReglaInflacion> configurarInflacion(@Path("familiaId") long familiaId, @Body Dto.ReglaInflacion regla);

    @PATCH("familias/{familiaId}/recompensas/{recompensaId}")
    Call<Dto.Recompensa> editarRecompensa(@Path("familiaId") long familiaId, @Path("recompensaId") long recompensaId,
            @Body Dto.CambiosRecompensa cambios);

    @PATCH("familias/{familiaId}/huchas/{huchaId}")
    Call<Dto.Cuenta> editarHucha(@Path("familiaId") long familiaId, @Path("huchaId") long huchaId,
            @Body Dto.CambiosHucha cambios);

    // ---- Progreso y mecánicas

    @GET("familias/{familiaId}/miembros/{miembroId}/progreso")
    Call<Dto.Progreso> obtenerProgreso(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId);

    @GET("familias/{familiaId}/miembros/{miembroId}/mecanicas")
    Call<List<Dto.MecanicaMiembro>> listarMecanicas(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId);

    @GET("familias/{familiaId}/miembros/{miembroId}/adornos")
    Call<List<Dto.Adorno>> listarAdornos(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId);

    @PUT("familias/{familiaId}/miembros/{miembroId}/apariencia")
    Call<Dto.Apariencia> cambiarApariencia(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId,
                                           @Body Dto.Apariencia apariencia);

    @PUT("familias/{familiaId}/miembros/{miembroId}/mecanicas/{codigo}")
    Call<Dto.MecanicaMiembro> ajustarMecanica(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId,
            @Path("codigo") String codigo, @Body Dto.AjusteMecanica ajuste);

    @PUT("familias/{familiaId}/miembros/{miembroId}/etapa")
    Call<Dto.Progreso> fijarEtapa(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId,
            @Body Dto.EtapaFijada etapa);

    @GET("familias/{familiaId}/miembros/{miembroId}/eventos-experiencia")
    Call<Dto.PaginaEventos> historialExperiencia(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId,
            @Query("pagina") int pagina, @Query("tamano") int tamano);

    @PUT("familias/{familiaId}/miembros/{miembroId}/lecciones/{mecanica}")
    Call<Dto.Leccion> completarLeccion(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId,
            @Path("mecanica") String mecanica);

    @GET("familias/{familiaId}/hitos")
    Call<List<Dto.HitoFamiliar>> hitosFamilia(@Path("familiaId") long familiaId);

    /** agrupacion: DIA, SEMANA o MES; sin fechas, los últimos periodos. */
    @GET("familias/{familiaId}/miembros/{miembroId}/estadisticas")
    Call<Dto.Estadisticas> estadisticasMiembro(@Path("familiaId") long familiaId, @Path("miembroId") long miembroId,
            @Query("agrupacion") String agrupacion);

    // ---- Cuestionarios

    @GET("cuestionarios/{codigo}")
    Call<Dto.Cuestionario> obtenerCuestionario(@Path("codigo") String codigo);

    @POST("familias/{familiaId}/miembros/{miembroId}/intentos-cuestionario")
    Call<Dto.IntentoResultado> responderCuestionario(@Path("familiaId") long familiaId,
            @Path("miembroId") long miembroId, @Body Dto.IntentoPeticion intento);

    /** Un adulto recibe los de toda la familia; un hijo, solo los suyos. */
    @GET("familias/{familiaId}/resultados-cuestionarios")
    Call<List<Dto.IntentoResultado>> resultadosCuestionarios(@Path("familiaId") long familiaId);
}
