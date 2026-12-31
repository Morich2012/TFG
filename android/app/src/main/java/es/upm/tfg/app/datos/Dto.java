package es.upm.tfg.app.datos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Objetos que viajan por la API, con los nombres de campo del contrato
 * (docs/diseno/api/openapi.yaml). Son clases con campos públicos porque Gson las rellena por
 * reflexión; los campos que el servidor no envía quedan a null.
 */
public final class Dto {

    private Dto() {
    }

    /** Esquema Sesion: respuesta de POST /sesiones. */
    public static class Sesion {
        public String tokenAcceso;
        public String tokenRefresco;
        public String expiraEn;
        public long familiaId;
        public Miembro miembro;
    }

    /** Esquema Miembro. rol: ADULTO_ADMIN, ADULTO o HIJO. */
    public static class Miembro {
        public long id;
        public String rol;
        public String nombre;
        public String avatar;
        /** Solo los hijos tienen etapa (1 a 5). */
        public Integer nivel;
        public Integer etapa;
        /** Solo de los hijos: el año (nunca la fecha entera, por privacidad del menor). */
        public Integer anioNacimiento;
        /** Adornos equipados (RF-42); puede faltar. */
        public Apariencia apariencia;

        public boolean esAdulto() {
            return !"HIJO".equals(rol);
        }
    }

    /** Esquema CodigoAcceso: respuesta al generar un código de vinculación. */
    public static class CodigoAcceso {
        public String codigo;
        public String expiraEn;
    }

    /** Esquema Familia: el tipo de cambio sirve para enseñar cuánto valen las monedas en euros. */
    public static class Familia {
        public long id;
        public String nombre;
        public String nombreMoneda;
        public int monedasPorEuro;
        /** Premio semanal de una hucha bloqueada en puntos básicos (100 = 1 %, RF-20). */
        public int bloqueoPbSemanal;
        /** Días que espera un deseo de la lista antes de poder comprarlo (1-7). */
        public int diasEsperaDeseos = 2;
        /** Bellotas que pagan los padres por cada logro del hijo (0 = ninguna, V27). */
        public int bellotasPorLogro;
    }

    /** Cuerpo de editarFamilia: solo se envían los campos que cambian (Gson omite los null). */
    public static class CambiosFamilia {
        public final Integer bloqueoPbSemanal;
        public final Integer diasEsperaDeseos;
        public final Integer bellotasPorLogro;

        public CambiosFamilia(Integer bloqueoPbSemanal) {
            this(bloqueoPbSemanal, null);
        }

        public CambiosFamilia(Integer bloqueoPbSemanal, Integer diasEsperaDeseos) {
            this(bloqueoPbSemanal, diasEsperaDeseos, null);
        }

        public CambiosFamilia(Integer bloqueoPbSemanal, Integer diasEsperaDeseos, Integer bellotasPorLogro) {
            this.bloqueoPbSemanal = bloqueoPbSemanal;
            this.diasEsperaDeseos = diasEsperaDeseos;
            this.bellotasPorLogro = bellotasPorLogro;
        }
    }

    /** Esquema Deseo: algo de la tienda en la lista de deseos del hijo. estado: ESPERANDO, COMPRADO o DESCARTADO. */
    public static class Deseo {
        public long id;
        public long hijoId;
        public long recompensaId;
        public String nombreRecompensa;
        public long precioApuntado;
        public long precioActual;
        public String disponibleEn;
        public boolean disponible;
        public String estado;
    }

    /** Cuerpo de apuntarDeseo. */
    public static class NuevoDeseo {
        public final long recompensaId;

        public NuevoDeseo(long recompensaId) {
            this.recompensaId = recompensaId;
        }
    }

    /** Cuerpo de bloquearHucha: hasta qué día (yyyy-MM-dd). */
    public static class Bloqueo {
        public final String hasta;

        public Bloqueo(String hasta) {
            this.hasta = hasta;
        }
    }

    /** Cuerpo de transferir (RF-13). */
    public static class Transferencia {
        public final long destinatarioId;
        public final long cantidad;
        public final String concepto;

        public Transferencia(long destinatarioId, long cantidad, String concepto) {
            this.destinatarioId = destinatarioId;
            this.cantidad = cantidad;
            this.concepto = concepto;
        }
    }

    /** Esquema Cuenta. tipo: BANCO, MONEDERO o HUCHA. Meta, fecha e interés solo en las huchas. */
    public static class Cuenta {
        public long id;
        public String tipo;
        public String nombre;
        public long saldo;
        public Long titularId;
        public String icono;
        public Long meta;
        public Double progresoMeta;
        public String fechaObjetivo;
        public String bloqueadaHasta;
        /** Monedas que cobrará al llegar bloqueadaHasta, fijadas al bloquear. */
        public Long bonificacionPrometida;
        public long interesGenerado;
        /** Solo en las huchas solidarias: para qué se dona. */
        public String causa;

        public boolean solidaria() {
            return causa != null;
        }
    }

    /** Esquema Adelanto: parte de la próxima paga pedida ahora. estado: PEDIDO, APROBADO, RECHAZADO o DEVUELTO. */
    public static class Adelanto {
        public long id;
        public long hijoId;
        public long cantidad;
        public long comision;
        public long aDevolver;
        public String estado;
    }

    /** Esquema ResolucionAdelanto. */
    public static class ResolucionAdelanto {
        public final boolean aprobado;

        public ResolucionAdelanto(boolean aprobado) {
            this.aprobado = aprobado;
        }
    }

    /** Esquema Donacion: lo que dona un hijo desde una hucha solidaria y lo que añade la familia. */
    public static class Donacion {
        public long id;
        public long hijoId;
        public long huchaId;
        public String causa;
        public long cantidad;
        public long importeCentimos;
        public Long aportacionFamiliaCentimos;
        public String estado;
    }

    /** Esquema EntregaDonacion. */
    public static class EntregaDonacion {
        public final long aportacionFamiliaCentimos;

        public EntregaDonacion(long aportacionFamiliaCentimos) {
            this.aportacionFamiliaCentimos = aportacionFamiliaCentimos;
        }
    }

    /** Esquema Categoria (RF-16). */
    /** Esquema PrecioHistorico. motivo: ALTA, EDICION, INFLACION o DEMANDA. */
    public static class PrecioHistorico {
        public String desde;
        public long precio;
        public String motivo;
    }

    public static class Categoria {
        public long id;
        public String nombre;
        public String icono;

        @Override
        public String toString() {
            return nombre; // lo usa el desplegable
        }
    }

    /** Esquema Recompensa. tipo: REGALO, ACTIVIDAD o DINERO_REAL. existencias null = ilimitadas. */
    public static class Recompensa {
        public long id;
        public String nombre;
        public String descripcion;
        public String tipo;
        public Categoria categoria;
        public long precio;
        public Double precioEuros;
        public Integer existencias;
        public String icono;
        /** El precio es por semana: se suscribe en vez de comprar. */
        public boolean suscripcion;
        /** Sin el recargo de escasez; {@code escasez}: quedan pocas y {@code precio} lleva un 20 % más. */
        public long precioBase;
        public boolean escasez;
        /** Pack opcional: {@code packUnidades} por {@code packPrecio} (solo con COMPARAR_PRECIOS). */
        public Integer packUnidades;
        public Long packPrecio;

        public boolean tienePack() {
            return packUnidades != null && packPrecio != null;
        }
    }

    /** Esquema Aviso: algo que contar con una notificación local. */
    public static class Aviso {
        public String clave;
        public String tipo;
        public String titulo;
        public String texto;
        public String cuando;
    }

    /** Esquema Prestamo (mecánica PRESTAMOS). */
    public static class Prestamo {
        public long id;
        public long prestatarioId;
        public String prestatario;
        public long prestamistaId;
        public String prestamista;
        public long cantidad;
        public long intereses;
        public long aDevolver;
        public String fechaDevolucion;
        public String motivo;
        public String estado;
    }

    /** Esquema PrestamoPeticion. */
    public static class NuevoPrestamo {
        public final long prestamistaId;
        public final long cantidad;
        public final long intereses;
        public final String fechaDevolucion;
        public final String motivo;

        public NuevoPrestamo(long prestamistaId, long cantidad, long intereses, String fechaDevolucion, String motivo) {
            this.prestamistaId = prestamistaId;
            this.cantidad = cantidad;
            this.intereses = intereses;
            this.fechaDevolucion = fechaDevolucion;
            this.motivo = motivo;
        }
    }

    /** Cuerpo de PUT /prestamos/{id}/estado. */
    public static class EstadoPrestamo {
        public final String estado;

        public EstadoPrestamo(String estado) {
            this.estado = estado;
        }
    }

    /** Esquema Bote: el bote común (mecánica ESTADO_FAMILIAR). */
    public static class Bote {
        public boolean configurado;
        public String nombre;
        public int porcentaje;
        public Long meta;
        public long saldo;
        public long totalAportado;
        public List<Aportacion> aportaciones;
        public List<Gasto> gastos;

        public static class Aportacion {
            public long miembroId;
            public String nombre;
            public long total;
        }

        public static class Gasto {
            public long movimientoId;
            public String concepto;
            public long importe;
            public String fecha;
        }
    }

    /** Esquema BoteConfig. */
    public static class ConfigBote {
        public final String nombre;
        public final int porcentaje;
        public final Long meta;

        public ConfigBote(String nombre, int porcentaje, Long meta) {
            this.nombre = nombre;
            this.porcentaje = porcentaje;
            this.meta = meta;
        }
    }

    /** Esquema GastoBote. */
    public static class GastoBote {
        public final long importe;
        public final String concepto;

        public GastoBote(long importe, String concepto) {
            this.importe = importe;
            this.concepto = concepto;
        }
    }

    /** Esquema Comparacion: la del día. respuesta, acertada y correcta, null hasta responder. */
    public static class Comparacion {
        public long id;
        public String producto;
        public Oferta a;
        public Oferta b;
        public String respuesta;
        public Boolean acertada;
        public String correcta;

        public static class Oferta {
            public int unidades;
            public long precio;
        }
    }

    /** Esquema RespuestaComparacion. */
    public static class RespuestaComparacion {
        public final String respuesta;

        public RespuestaComparacion(String respuesta) {
            this.respuesta = respuesta;
        }
    }

    /** Esquema Servicio: lo que un hijo ofrece y por cuánto. */
    public static class Servicio {
        public long id;
        public long hijoId;
        public String nombre;
        public String descripcion;
        public long precio;
        public int vecesPagado;
    }

    /** Esquema ServicioPeticion. */
    public static class NuevoServicio {
        public final String nombre;
        public final String descripcion;
        public final long precio;

        public NuevoServicio(String nombre, String descripcion, long precio) {
            this.nombre = nombre;
            this.descripcion = descripcion;
            this.precio = precio;
        }
    }

    /** Esquema Contrato. estado: CONTRATADO, HECHO, PAGADO o CANCELADO. */
    public static class Contrato {
        public long id;
        public long servicioId;
        public String nombreServicio;
        public long hijoId;
        public long precio;
        public String estado;
    }

    /** Esquema EstadoContrato. */
    public static class EstadoContrato {
        public final String estado;

        public EstadoContrato(String estado) {
            this.estado = estado;
        }
    }

    /** Esquema Suscripcion. estado: ACTIVA, PAUSADA o CANCELADA. */
    public static class Suscripcion {
        public long id;
        public long hijoId;
        public long recompensaId;
        public String nombreRecompensa;
        public long precioSemanal;
        public long alMes;
        public long alAnio;
        public String estado;
        public String proximoCobro;
        public int cobros;
        public long gastado;
    }

    /** Cuerpo de POST /suscripciones. */
    public static class NuevaSuscripcion {
        public final long recompensaId;

        public NuevaSuscripcion(long recompensaId) {
            this.recompensaId = recompensaId;
        }
    }

    /** Esquema EstadoSuscripcion: ACTIVA o CANCELADA. */
    public static class EstadoSuscripcion {
        public final String estado;

        public EstadoSuscripcion(String estado) {
            this.estado = estado;
        }
    }

    /** Esquema PlantillaRecompensa (RF-37). precioEuros solo viene en las de dinero real. */
    public static class PlantillaRecompensa {
        public long id;
        public String nombre;
        public String tipo;
        public long categoriaId;
        public long precioSugerido;
        public Double precioEuros;
        public String icono;
        /** La ha añadido la familia (V28); si no, es del catálogo. */
        public boolean propia;
    }

    /** Esquema Compra. estado: PEDIDA, ENTREGADA o CANCELADA. */
    public static class Compra {
        public long id;
        public long recompensaId;
        public String nombreRecompensa;
        public long hijoId;
        public long precioPagado;
        public String estado;
        public String pedidaEn;
        public Long pagoPendienteId;
        public Long saldoRestante;
        public String mensajeCosteOportunidad;
        public int unidades = 1;
    }

    /** Esquema PagoPendiente: euros que un adulto debe dar en mano a un hijo. */
    public static class PagoPendiente {
        public long id;
        public long hijoId;
        public long importeCentimos;
        public String origen;
        public Long compraId;
        public String estado;
    }

    /** Esquema ReglaInteres. tipoPb en puntos básicos por periodo: 200 = 2 %. */
    public static class ReglaInteres {
        public int tipoPb;
        public String modalidad;
        public String periodicidad;
        public Boolean activa;
        public String proximaLiquidacion;

        public ReglaInteres() {
        }

        public ReglaInteres(int tipoPb, String modalidad, String periodicidad, boolean activa) {
            this.tipoPb = tipoPb;
            this.modalidad = modalidad;
            this.periodicidad = periodicidad;
            this.activa = activa;
        }
    }

    /** Esquema ReglaPaga (RF-11). dia: 1-7 (lunes-domingo) si es semanal; 1-28 si es mensual. */
    public static class ReglaPaga {
        public long cantidad;
        public String periodicidad;
        public int dia;
        public Integer porcentajeAhorro;
        public Long huchaDestinoId;
        public Boolean activa;
        public String proximaPaga;

        public ReglaPaga() {
        }

        public ReglaPaga(long cantidad, String periodicidad, int dia, int porcentajeAhorro, Long huchaDestinoId) {
            this.cantidad = cantidad;
            this.periodicidad = periodicidad;
            this.dia = dia;
            this.porcentajeAhorro = porcentajeAhorro;
            this.huchaDestinoId = huchaDestinoId;
            this.activa = true;
        }

        public int ahorro() {
            return porcentajeAhorro == null ? 0 : porcentajeAhorro;
        }
    }

    /** Esquema ReglaInflacion (RF-17): 100 = 1 % al mes. */
    public static class ReglaInflacion {
        public int tipoMensualPb;
        public Boolean activa;
        public String proximaSubida;

        public ReglaInflacion() {
        }

        public ReglaInflacion(int tipoMensualPb, boolean activa) {
            this.tipoMensualPb = tipoMensualPb;
            this.activa = activa;
        }
    }

    /** Esquema Presupuesto (RF-21). cumplido es null mientras la semana está abierta. */
    public static class Presupuesto {
        public long id;
        public long hijoId;
        public String semana;
        public boolean cerrado;
        public Boolean cumplido;
        public boolean cuentaParaLogros;
        public List<PartidaPresupuesto> partidas = new ArrayList<>();
    }

    /** Una partida del presupuesto; las categorías con gasto y sin partida vienen con límite 0. */
    public static class PartidaPresupuesto {
        public Categoria categoria;
        public long limite;
        public long gastado;
        public double porcentaje;

        public PartidaPresupuesto() {
        }

        public PartidaPresupuesto(Categoria categoria, long limite, long gastado) {
            this.categoria = categoria;
            this.limite = limite;
            this.gastado = gastado;
        }
    }

    /** Cuerpo de definirPresupuesto. */
    public static class DefinirPresupuesto {
        public final List<PartidaNueva> partidas;

        public DefinirPresupuesto(List<PartidaNueva> partidas) {
            this.partidas = partidas;
        }
    }

    public static class PartidaNueva {
        public final long categoriaId;
        public final long limite;

        public PartidaNueva(long categoriaId, long limite) {
            this.categoriaId = categoriaId;
            this.limite = limite;
        }
    }

    /** Esquema Reto (RF-24). progreso solo viene mientras está aceptado y su semana abierta. */
    public static class Reto {
        public long id;
        public long hijoId;
        public String tipo;
        public Long objetivo;
        public Categoria categoria;
        public String semana;
        public long recompensa;
        public int puntos;
        public String estado;
        public String descripcion;
        public ProgresoReto progreso;
    }

    public static class ProgresoReto {
        public Long valor;
        public Long referencia;
        public boolean vaBien;
    }

    /** Cuerpo de proponerReto. semana null = la actual. */
    public static class NuevoReto {
        public final long hijoId;
        public final String tipo;
        public final Long objetivo;
        public final Long categoriaId;
        public final String semana;
        public final long recompensa;

        public NuevoReto(long hijoId, String tipo, Long objetivo, Long categoriaId, String semana, long recompensa) {
            this.hijoId = hijoId;
            this.tipo = tipo;
            this.objetivo = objetivo;
            this.categoriaId = categoriaId;
            this.semana = semana;
            this.recompensa = recompensa;
        }
    }

    /** Esquema Movimiento (solo lo que la app muestra). */
    public static class Movimiento {
        public long id;
        public String tipo;
        public long cantidad;
        public String concepto;
        /** ENTRADA o SALIDA respecto a la cuenta consultada en el historial. */
        public String sentido;
        public String creadoEn;
    }

    /**
     * Esquema MensajeMuro: un mensaje del muro del Clan (MENSAJE, con texto) o un aviso automático
     * (LOGRO, APORTACION, MEGAHUCHA_LLENA), con sus reacciones.
     */
    public static class MensajeMuro {
        public long id;
        public String tipo;
        public long autorId;
        public String autorNombre;
        public String autorAvatar;
        public String texto;
        public String logroCodigo;
        public String logroNombre;
        public Long cantidad;
        public String creadoEn;
        public Map<String, Integer> reacciones = new HashMap<>();
        public String miReaccion;
        public boolean puedoBorrar;

        public int reacciones(String emoji) {
            Integer n = reacciones == null ? null : reacciones.get(emoji);
            return n == null ? 0 : n;
        }
    }

    public static class NuevoMensajeMuro {
        public final String texto;

        public NuevoMensajeMuro(String texto) {
            this.texto = texto;
        }
    }

    public static class ReaccionMuro {
        public final String emoji;

        public ReaccionMuro(String emoji) {
            this.emoji = emoji;
        }
    }

    /** Esquema Megahucha: la meta común de la familia y lo que ha puesto cada uno. */
    public static class Megahucha {
        public boolean existe;
        public String nombre;
        public long meta;
        public long saldo;
        public String llenaEn;
        public List<AportacionMiembro> aportaciones = new ArrayList<>();

        public boolean llena() {
            return llenaEn != null;
        }

        public int porcentaje() {
            return meta <= 0 ? 0 : (int) Math.min(100, saldo * 100 / meta);
        }
    }

    /** Lo que ha puesto un miembro en la megahucha. */
    public static class AportacionMiembro {
        public long miembroId;
        public String nombre;
        public long total;
        /** Es un adulto, que ha puesto bellotas del banco respaldadas por su dinero (V28). */
        public boolean respaldada;
    }

    public static class ConfigMegahucha {
        public final String nombre;
        public final long meta;

        public ConfigMegahucha(String nombre, long meta) {
            this.nombre = nombre;
            this.meta = meta;
        }
    }

    public static class AportacionMegahucha {
        public final long cantidad;

        public AportacionMegahucha(long cantidad) {
            this.cantidad = cantidad;
        }
    }

    /** Esquema Felicitacion: un mensaje corto de un adulto a un hijo. */
    public static class Felicitacion {
        public long id;
        public long hijoId;
        public long autorId;
        public String autorNombre;
        public String texto;
        /** Por qué le felicitan, dicho al hijo («Has llenado tu hucha «Bici»»), o null. */
        public String motivo;
        public String creadaEn;
        /** null mientras el hijo no la ha leído. */
        public String leidaEn;
    }

    /** Cuerpo de felicitar. */
    public static class NuevaFelicitacion {
        public final String texto;
        /** Opcional: null para felicitar sin motivo. */
        public final String motivo;

        public NuevaFelicitacion(String texto, String motivo) {
            this.texto = texto;
            this.motivo = motivo;
        }
    }

    /** Esquema PaginaMovimientos. */
    public static class PaginaMovimientos {
        public List<Movimiento> contenido;
    }

    /** Cuerpo de POST /recompensas. Se envía el precio en monedas. */
    public static class NuevaRecompensa {
        public final String nombre;
        public final String tipo;
        public final long categoriaId;
        public final long precio;
        public final Long plantillaId;
        public final String icono;
        public final boolean suscripcion;
        /** null = ilimitadas. */
        public final Integer existencias;
        public final Integer packUnidades;
        public final Long packPrecio;

        public NuevaRecompensa(String nombre, String tipo, long categoriaId, long precio, Long plantillaId,
                String icono, boolean suscripcion, Integer existencias, Integer packUnidades, Long packPrecio) {
            this.suscripcion = suscripcion;
            this.existencias = existencias;
            this.packUnidades = packUnidades;
            this.packPrecio = packPrecio;
            this.icono = icono;
            this.nombre = nombre;
            this.tipo = tipo;
            this.categoriaId = categoriaId;
            this.precio = precio;
            this.plantillaId = plantillaId;
        }
    }

    /** Cuerpo de POST /compras: el precio que vio el hijo, para no cobrarle otro distinto. */
    public static class NuevaCompra {
        public final long recompensaId;
        public final long precioEsperado;
        public final boolean pack;

        public NuevaCompra(long recompensaId, long precioEsperado) {
            this(recompensaId, precioEsperado, false);
        }

        public NuevaCompra(long recompensaId, long precioEsperado, boolean pack) {
            this.recompensaId = recompensaId;
            this.precioEsperado = precioEsperado;
            this.pack = pack;
        }
    }

    /** Cuerpo de POST /huchas. */
    public static class NuevaHucha {
        public final String nombre;
        public final long meta;
        /** null: la que pone el servidor. */
        public final String icono;
        /** Con causa es una hucha solidaria; null, una normal. */
        public final String causa;

        public NuevaHucha(String nombre, long meta) {
            this(nombre, meta, null);
        }

        public NuevaHucha(String nombre, long meta, String icono) {
            this(nombre, meta, icono, null);
        }

        public NuevaHucha(String nombre, long meta, String icono, String causa) {
            this.causa = causa;
            this.nombre = nombre;
            this.meta = meta;
            this.icono = icono;
        }
    }

    /** Cuerpo de aportaciones, retiradas y canjes. */
    public static class Cantidad {
        public final long cantidad;
        public final Boolean renunciarBonificacion;

        public Cantidad(long cantidad) {
            this(cantidad, null);
        }

        public Cantidad(long cantidad, Boolean renunciarBonificacion) {
            this.cantidad = cantidad;
            this.renunciarBonificacion = renunciarBonificacion;
        }
    }

    /** Esquema Asignacion. estado: PENDIENTE, HECHA, APROBADA, RECHAZADA o CADUCADA. */
    public static class Asignacion {
        public long id;
        public long tareaId;
        public long hijoId;
        public String fecha;
        public String estado;
        public String titulo;
        public String icono;
        public long recompensa;
        public String hechaEn;
        public Long movimientoId;
        public String comentario;
        /** Si es una tarea de ver un vídeo de Aprende: se entrega sola al acertar su pregunta. */
        public Long videoId;
    }

    /** Cuerpo de POST /sesiones. Cada tipo usa unos campos; Gson no envía los que quedan a null. */
    public static class PeticionSesion {
        public final String tipo;
        public String email;
        public String contrasena;
        public String tokenRefresco;
        public String codigo;
        public String nombreDispositivo;
        /** Solo al canjear una invitación: el adulto nuevo se da de alta a la vez. */
        public String nombre;
        public Boolean aceptaPrivacidad;

        private PeticionSesion(String tipo) {
            this.tipo = tipo;
        }

        public static PeticionSesion conContrasena(String email, String contrasena, String dispositivo) {
            PeticionSesion p = new PeticionSesion("CONTRASENA");
            p.email = email;
            p.contrasena = contrasena;
            p.nombreDispositivo = dispositivo;
            return p;
        }

        public static PeticionSesion conCodigoVinculacion(String codigo, String dispositivo) {
            PeticionSesion p = new PeticionSesion("CODIGO_VINCULACION");
            p.codigo = codigo;
            p.nombreDispositivo = dispositivo;
            return p;
        }

        /** Un segundo adulto se une a la familia con el código que le ha dado el administrador. */
        public static PeticionSesion conCodigoInvitacion(String codigo, String nombre, String email, String contrasena,
                String dispositivo) {
            PeticionSesion p = new PeticionSesion("CODIGO_INVITACION");
            p.codigo = codigo;
            p.nombre = nombre;
            p.email = email;
            p.contrasena = contrasena;
            p.aceptaPrivacidad = true;
            p.nombreDispositivo = dispositivo;
            return p;
        }

        public static PeticionSesion conTokenRefresco(String token) {
            PeticionSesion p = new PeticionSesion("TOKEN_REFRESCO");
            p.tokenRefresco = token;
            return p;
        }
    }

    /** Esquema RevisionPeticion. resultado: APROBADA o RECHAZADA (con comentario). */
    public static class Revision {
        public final String resultado;
        public final String comentario;

        public Revision(String resultado, String comentario) {
            this.resultado = resultado;
            this.comentario = comentario;
        }
    }

    /** Esquema Problema (RFC 9457): los errores de la API. */
    public static class Problema {
        public String codigo;
        public String title;
        public String detail;
        public int status;
    }

    // ---- Registro, hijos y tareas (para no depender de Swagger)

    /** Esquema RegistroPeticion: crea la familia y su adulto administrador, y abre sesión. */
    public static class Registro {
        public final String nombreFamilia;
        public final String nombre;
        public final String email;
        public final String contrasena;
        public final boolean aceptaPrivacidad;

        public Registro(String nombreFamilia, String nombre, String email, String contrasena, boolean aceptaPrivacidad) {
            this.nombreFamilia = nombreFamilia;
            this.nombre = nombre;
            this.email = email;
            this.contrasena = contrasena;
            this.aceptaPrivacidad = aceptaPrivacidad;
        }
    }

    /** Esquema AltaHijoPeticion. Del hijo solo se guarda el año de nacimiento. */
    /** Esquema MiembroCambios con solo el avatar (los demás campos nulos no se envían). */
    public static class CambioAvatar {
        public final String avatar;

        public CambioAvatar(String avatar) {
            this.avatar = avatar;
        }
    }

    public static class AltaHijo {
        public final String nombre;
        public final String avatar;
        public final Integer anioNacimiento;
        public final boolean consentimiento;

        public AltaHijo(String nombre, String avatar, Integer anioNacimiento, boolean consentimiento) {
            this.nombre = nombre;
            this.avatar = avatar;
            this.anioNacimiento = anioNacimiento;
            this.consentimiento = consentimiento;
        }
    }

    /** Esquema PlantillaTarea. */
    public static class PlantillaTarea {
        public long id;
        public String titulo;
        public String grupo;
        public long recompensaSugerida;
        public String icono;
        /** La ha añadido la familia (V28); si no, es del catálogo. */
        public boolean propia;
    }

    /** Esquema PlantillaTareaPeticion (V28). */
    public static class NuevaPlantillaTarea {
        public final String titulo;
        public final long recompensaSugerida;
        public final String icono;

        public NuevaPlantillaTarea(String titulo, long recompensaSugerida, String icono) {
            this.titulo = titulo;
            this.recompensaSugerida = recompensaSugerida;
            this.icono = icono;
        }
    }

    /** Esquema PlantillaRecompensaPeticion (V28): las de dinero real, con precioEuros; las demás, con precioSugerido. */
    public static class NuevaPlantillaRecompensa {
        public String nombre;
        public String tipo;
        public long categoriaId;
        public Long precioSugerido;
        public Double precioEuros;
        public String icono;
    }

    /** Esquema CambiosPlantilla (V28): solo se envían los campos que no son null. */
    public static class CambiosPlantilla {
        public String nombre;
        public Long precio;
        public Double precioEuros;
    }

    /** Esquema Tarea. periodicidad: UNICA, DIARIA o SEMANAL (con diasSemana). */
    public static class Tarea {
        public long id;
        public String titulo;
        public long recompensa;
        public String periodicidad;
        public List<String> diasSemana;
        public String fechaLimite;
        public List<Long> hijos;
        public boolean archivada;
        public Long videoId;
    }

    /** Esquema TareaCambios: solo lo que cambia (los null no se envían). La periodicidad no se cambia. */
    public static class CambiosTarea {
        public String titulo;
        public Long recompensa;
        public List<String> diasSemana;
        public List<Long> hijos;

        public boolean vacio() {
            return titulo == null && recompensa == null && diasSemana == null && hijos == null;
        }
    }

    /** Esquema TareaPeticion. */
    public static class NuevaTarea {
        public final String titulo;
        public final long recompensa;
        public final String periodicidad;
        public final List<String> diasSemana;
        public final List<Long> hijos;
        public final Long plantillaId;
        /** Tarea de ver un vídeo de Aprende (null en las normales). */
        public Long videoId;

        public NuevaTarea(String titulo, long recompensa, String periodicidad, List<String> diasSemana, List<Long> hijos,
                Long plantillaId) {
            this.titulo = titulo;
            this.recompensa = recompensa;
            this.periodicidad = periodicidad;
            this.diasSemana = diasSemana;
            this.hijos = hijos;
            this.plantillaId = plantillaId;
        }
    }

    /** Esquema Video (Aprende). La respuesta correcta no viene nunca. */
    public static class Video {
        public long id;
        public String mecanica;
        public String mecanicaNombre;
        public String concepto;
        public String youtubeId;
        public String titulo;
        public String canal;
        public boolean propio;
        public boolean oculto;
        public boolean recomendado;
        public PreguntaVideo pregunta;
        public boolean visto;
        public boolean acertado;
    }

    public static class PreguntaVideo {
        public String enunciado;
        public List<String> respuestas;
    }

    /** Esquema VideoPeticion: la pregunta es opcional (los null no se envían). */
    public static class NuevoVideo {
        public final String mecanica;
        public final String enlace;
        public final String titulo;
        public String pregunta;
        public String respuestaCorrecta;
        public List<String> respuestasIncorrectas;

        public NuevoVideo(String mecanica, String enlace, String titulo) {
            this.mecanica = mecanica;
            this.enlace = enlace;
            this.titulo = titulo;
        }
    }

    public static class VideoOculto {
        public final boolean oculto;

        public VideoOculto(boolean oculto) {
            this.oculto = oculto;
        }
    }

    /** Esquema VisualizacionPeticion: sin respuesta, solo «lo he visto». */
    public static class RespuestaVideo {
        public final String respuesta;

        public RespuestaVideo(String respuesta) {
            this.respuesta = respuesta;
        }
    }

    public static class Visualizacion {
        public long videoId;
        public boolean acertada;
        public int intentos;
        public int puntos;
        public int tareasEntregadas;
    }

    /** Esquema RecompensaCambios: solo se envían los campos que no son null. */
    public static class CambiosRecompensa {
        public String nombre;
        public String tipo;
        public Long categoriaId;
        public Long precio;
        public String icono;
        public Boolean suscripcion;
        public Integer existencias;
        public Integer packUnidades;
        public Long packPrecio;
    }

    /** Esquema HuchaCambios: solo se envían los campos que no son null. */
    public static class CambiosHucha {
        public final String nombre;
        public final Long meta;
        /** Dibujo y color que ha elegido el hijo («🚲:verde», ver EstiloHucha). */
        public final String icono;

        public CambiosHucha(String nombre, Long meta, String icono) {
            this.nombre = nombre;
            this.meta = meta;
            this.icono = icono;
        }
    }

    // ---- Progreso y mecánicas (iteración 4)

    /**
     * Esquema MecanicaMiembro. estado: DESBLOQUEADA, BLOQUEADA o NO_DISPONIBLE; ajuste: ACTIVADA,
     * DESACTIVADA o AUTOMATICA. desbloqueo explica al niño cuándo podrá usarla.
     */
    public static class MecanicaMiembro {
        public String codigo;
        public String nombre;
        public String concepto;
        public String areaPisa;
        public int etapa;
        public int nivelMinimo;
        public String estado;
        public String ajuste;
        public String desbloqueo;

        public boolean desbloqueada() {
            return "DESBLOQUEADA".equals(estado);
        }

        public boolean disponible() {
            return !"NO_DISPONIBLE".equals(estado);
        }
    }

    /** Esquema LogroConseguido. conseguidoEn es null si aún no lo tiene. */
    public static class LogroConseguido {
        public String codigo;
        public String nombre;
        public String descripcion;
        public String concepto;
        public String areaPisa;
        public String icono;
        public String conseguidoEn;
        /** Experiencia que da (null en los hitos de la familia). */
        public Integer puntos;
        /** Bellotas que pagan los padres al conseguirlo (0 = ninguna). */
        public Integer bellotas;
        /** Por dónde va (3 de 10 semanas), en los que se consiguen poco a poco; null en los demás. */
        public Integer progreso;
        public Integer meta;
    }

    /** Respuesta de completarLeccion: la experiencia ganada ahora (0 si ya la tenía). */
    public static class Leccion {
        public String mecanica;
        public int puntos;
        public Progreso progreso;
    }

    /** Esquema Progreso: nivel, experiencia, etapa y logros de un miembro. */
    public static class Progreso {
        public long miembroId;
        public int nivel;
        public int experiencia;
        public int experienciaNivelActual;
        public int experienciaSiguienteNivel;
        public Integer etapa;
        public Integer etapaFijada;
        public String nombreEtapa;
        public List<LogroConseguido> logros;

        /** 0-100: cuánto lleva del nivel actual. */
        public int porcentajeNivel() {
            int total = experienciaSiguienteNivel - experienciaNivelActual;
            return total <= 0 ? 100 : Math.min(100, Math.max(0, (experiencia - experienciaNivelActual) * 100 / total));
        }
    }

    /** Cuerpo de PUT .../mecanicas/{codigo}: ACTIVADA, DESACTIVADA o AUTOMATICA. */
    /** Esquema AjustePeticion: cantidad positiva = ingreso, negativa = retirada; concepto obligatorio. */
    public static class Ajuste {
        public final long hijoId;
        public final long cantidad;
        public final String concepto;

        public Ajuste(long hijoId, long cantidad, String concepto) {
            this.hijoId = hijoId;
            this.cantidad = cantidad;
            this.concepto = concepto;
        }
    }

    public static class AjusteMecanica {
        public final String ajuste;

        public AjusteMecanica(String ajuste) {
            this.ajuste = ajuste;
        }
    }

    /** Cuerpo de PUT .../etapa. null (no se envía) = etapa automática. */
    public static class EtapaFijada {
        public final Integer etapaFijada;

        public EtapaFijada(Integer etapaFijada) {
            this.etapaFijada = etapaFijada;
        }
    }

    /** Esquema EventoExperiencia: de dónde sale cada punto. */
    public static class EventoExperiencia {
        public int puntos;
        public String motivo;
        public String descripcion;
        public String creadoEn;
    }

    /** Esquema PaginaEventosExperiencia. */
    public static class PaginaEventos {
        public List<EventoExperiencia> contenido;
        public int pagina;
        public long totalElementos;
    }

    /** Esquema HitoFamiliar: quién tiene un logro y a quién le falta (sin puntos). */
    public static class HitoFamiliar {
        public LogroConseguido logro;
        public List<Long> conseguidoPor;
        public List<Long> faltan;
    }

    /** Esquema Estadisticas de un hijo. */
    public static class Estadisticas {
        public String desde;
        public String hasta;
        public String agrupacion;
        public List<PuntoSaldo> serieSaldo;
        public Map<String, Long> ingresosPorTipo;
        public List<GastoCategoria> gastosPorCategoria;
        public long interesGenerado;
        public double tasaAhorro;
    }

    public static class PuntoSaldo {
        public String periodo;
        public long monedero;
        public long huchas;
    }

    public static class GastoCategoria {
        /** null en lo que sale sin categoría (un ajuste, una transferencia): entonces va {@link #origen}. */
        public Categoria categoria;
        /** Tipo de movimiento de lo que sale sin categoría (TRANSFERENCIA, DONACION...), o null. */
        public String origen;
        public long total;
    }

    /** Esquema Cuestionario: las preguntas sin la respuesta correcta. */
    public static class Cuestionario {
        public String codigo;
        public String titulo;
        public List<Pregunta> preguntas;
    }

    public static class Pregunta {
        public long id;
        public String enunciado;
        /** DT, PG, RR o PF. */
        public String areaPisa;
        /** CONOCIMIENTO o HABITO (sin respuesta correcta; opciones de la peor costumbre a la mejor). */
        public String tipo;
        public List<String> opciones;

        public boolean habito() {
            return "HABITO".equals(tipo);
        }
    }

    /** Cuerpo de POST .../intentos-cuestionario. */
    public static class IntentoPeticion {
        public final String cuestionario;
        public final String momento;
        public final List<Respuesta> respuestas;

        public IntentoPeticion(String cuestionario, String momento, List<Respuesta> respuestas) {
            this.cuestionario = cuestionario;
            this.momento = momento;
            this.respuestas = respuestas;
        }
    }

    public static class Respuesta {
        public final long preguntaId;
        public final int opcion;

        public Respuesta(long preguntaId, int opcion) {
            this.preguntaId = preguntaId;
            this.opcion = opcion;
        }
    }

    /** Esquema IntentoResultado: aciertos de conocimiento en total y por área PISA, y hábitos. */
    public static class IntentoResultado {
        public long miembroId;
        public String cuestionario;
        /** INICIAL o FINAL. */
        public String momento;
        public int aciertos;
        public int total;
        public Map<String, AciertosArea> porArea;
        /** null si el cuestionario no tiene preguntas de hábito. */
        public Habitos habitos;
        public String respondidoEn;
    }

    public static class Habitos {
        public int puntos;
        public int maximo;
    }

    public static class AciertosArea {
        public int aciertos;
        public int total;
    }

    /** Esquema Apariencia: códigos de los adornos equipados; null = ninguno de ese tipo. */
    public static class Apariencia {
        public String color;
        public String marco;
        public String titulo;
        public String emblema;

        public Apariencia() {
        }

        public Apariencia(String color, String marco, String titulo, String emblema) {
            this.color = color;
            this.marco = marco;
            this.titulo = titulo;
            this.emblema = emblema;
        }
    }

    /** Esquema Adorno: un color, marco, título o emblema y si el miembro ya lo tiene. */
    public static class Adorno {
        public String codigo;
        public String tipo;
        public String nombre;
        public Integer nivelMinimo;
        public String logro;
        public boolean desbloqueado;
        public boolean equipado;
    }
}
