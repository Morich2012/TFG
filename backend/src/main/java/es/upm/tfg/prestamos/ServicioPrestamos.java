package es.upm.tfg.prestamos;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.cuentas.Movimiento;
import es.upm.tfg.cuentas.NuevoMovimiento;
import es.upm.tfg.cuentas.ServicioLibro;
import es.upm.tfg.cuentas.TipoMovimiento;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.progreso.ServicioExperiencia;
import es.upm.tfg.progreso.ServicioMecanicas;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Préstamos entre hermanos (mecánica PRESTAMOS). Quien pide propone cantidad, intereses y fecha;
 * el hermano acepta y un adulto aprueba (es quien vigila que el trato sea justo). En la fecha la
 * devolución se cobra sola ({@link #cobrarPendientes()}); sin saldo queda VENCIDO y se reintenta.
 */
@Service
@Transactional
public class ServicioPrestamos {

    static final String ORIGEN = "PRESTAMO";
    static final int PLAZO_MAXIMO = 60;

    private final JdbcClient jdbc;
    private final ServicioLibro libro;
    private final ServicioMecanicas mecanicas;
    private final ServicioExperiencia experiencia;
    private final CalendarioFamilia calendario;

    public ServicioPrestamos(JdbcClient jdbc, ServicioLibro libro, ServicioMecanicas mecanicas,
            ServicioExperiencia experiencia, CalendarioFamilia calendario) {
        this.jdbc = jdbc;
        this.libro = libro;
        this.mecanicas = mecanicas;
        this.experiencia = experiencia;
        this.calendario = calendario;
    }

    public PrestamoDto pedir(UsuarioActual u, PrestamoPeticion p) {
        if (p.prestamistaId() == u.miembroId()) {
            throw ErrorApi.datosInvalidos("No puedes pedirte un préstamo a ti mismo");
        }
        if (libro.monedero(u.familiaId(), p.prestamistaId()).isEmpty()) {
            throw ErrorApi.datosInvalidos("Solo puedes pedir prestado a un hermano");
        }
        if (!mecanicas.activa(p.prestamistaId(), "PRESTAMOS")) {
            throw ErrorApi.estadoInvalido("Tu hermano todavía no puede hacer préstamos");
        }
        if (p.intereses() * 2 > p.cantidad()) {
            throw ErrorApi.datosInvalidos("Los intereses no pueden pasar de la mitad de lo prestado");
        }
        LocalDate hoy = calendario.hoy(u.familiaId());
        if (!p.fechaDevolucion().isAfter(hoy) || p.fechaDevolucion().isAfter(hoy.plusDays(PLAZO_MAXIMO))) {
            throw ErrorApi.datosInvalidos("La devolución tiene que ser entre mañana y dentro de " + PLAZO_MAXIMO + " días");
        }
        String motivo = p.motivo() == null || p.motivo().isBlank() ? null : p.motivo().strip();
        long id = jdbc.sql("""
                INSERT INTO prestamo (familia_id, prestatario_id, prestamista_id, cantidad, intereses, fecha_devolucion, motivo)
                VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id""")
                .params(u.familiaId(), u.miembroId(), p.prestamistaId(), p.cantidad(), p.intereses(),
                        p.fechaDevolucion(), motivo)
                .query(Long.class).single();
        return obtener(u.familiaId(), id);
    }

    /** Un adulto ve todos; un hijo, los que ha pedido o le han pedido. */
    @Transactional(readOnly = true)
    public List<PrestamoDto> listar(UsuarioActual u, String estado) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE p.familia_id = :familia");
        Map<String, Object> params = new HashMap<>();
        params.put("familia", u.familiaId());
        if (!u.esAdulto()) {
            sql.append(" AND (p.prestatario_id = :yo OR p.prestamista_id = :yo)");
            params.put("yo", u.miembroId());
        }
        if (estado != null) {
            sql.append(" AND p.estado = :estado");
            params.put("estado", estado);
        }
        sql.append(" ORDER BY p.id DESC");
        return jdbc.sql(sql.toString()).params(params).query(ServicioPrestamos::dto).list();
    }

    public PrestamoDto cambiarEstado(UsuarioActual u, long id, String nuevo) {
        Map<String, Object> p = jdbc.sql("""
                SELECT prestatario_id, prestamista_id, cantidad, intereses, estado, fecha_devolucion
                  FROM prestamo WHERE id = ? AND familia_id = ? FOR UPDATE""")
                .params(id, u.familiaId()).query().listOfRows().stream().findFirst()
                .orElseThrow(ErrorApi::noEncontrado);
        long prestatario = n(p, "prestatario_id");
        long prestamista = n(p, "prestamista_id");
        String estado = (String) p.get("estado");
        boolean esPrestatario = !u.esAdulto() && u.miembroId() == prestatario;
        boolean esPrestamista = !u.esAdulto() && u.miembroId() == prestamista;
        if (!u.esAdulto() && !esPrestatario && !esPrestamista) {
            throw ErrorApi.noEncontrado();
        }
        switch (nuevo) {
            case "ACEPTADO" -> {
                exigir(esPrestamista, "Solo acepta el hermano que presta");
                exigirEstado(estado, "PROPUESTO");
                jdbc.sql("UPDATE prestamo SET estado = 'ACEPTADO', aceptado_en = now() WHERE id = ?").param(id).update();
            }
            case "RECHAZADO" -> {
                if (u.esAdulto()) {
                    if (!"PROPUESTO".equals(estado) && !"ACEPTADO".equals(estado)) {
                        throw ErrorApi.estadoInvalido("Ese préstamo ya no se puede rechazar");
                    }
                } else {
                    exigir(esPrestamista, "Solo rechaza el hermano que presta o un adulto");
                    exigirEstado(estado, "PROPUESTO");
                }
                actualizar(id, "RECHAZADO");
            }
            case "CANCELADO" -> {
                exigir(esPrestatario, "Solo cancela quien lo pidió");
                if (!"PROPUESTO".equals(estado) && !"ACEPTADO".equals(estado)) {
                    throw ErrorApi.estadoInvalido("El préstamo ya está en marcha: ahora toca devolverlo");
                }
                actualizar(id, "CANCELADO");
            }
            case "ACTIVO" -> {
                exigir(u.esAdulto(), "Solo un adulto aprueba el préstamo");
                exigirEstado(estado, "ACEPTADO");
                if (!((java.sql.Date) p.get("fecha_devolucion")).toLocalDate().isAfter(calendario.hoy(u.familiaId()))) {
                    throw ErrorApi.estadoInvalido("La fecha de devolución ya ha pasado: que lo pidan de nuevo");
                }
                long origen = libro.monedero(u.familiaId(), prestamista).orElseThrow(ErrorApi::noEncontrado);
                long destino = libro.monedero(u.familiaId(), prestatario).orElseThrow(ErrorApi::noEncontrado);
                Movimiento m = libro.registrar(NuevoMovimiento.de(u.familiaId(), origen, destino, n(p, "cantidad"),
                        TipoMovimiento.PRESTAMO, "Préstamo de " + nombre(prestamista) + " a " + nombre(prestatario),
                        u.miembroId()).originadoPor(ORIGEN, id));
                jdbc.sql("UPDATE prestamo SET estado = 'ACTIVO', aprobado_por = ?, prestado_mov_id = ? WHERE id = ?")
                        .params(u.miembroId(), m.getId(), id).update();
            }
            case "DEVUELTO" -> {
                exigir(esPrestatario, "Solo devuelve quien lo pidió");
                if (!"ACTIVO".equals(estado) && !"VENCIDO".equals(estado)) {
                    throw ErrorApi.estadoInvalido("Ese préstamo no está pendiente de devolver");
                }
                devolver(u.familiaId(), id, prestatario, prestamista, n(p, "cantidad") + n(p, "intereses"),
                        "ACTIVO".equals(estado), u.miembroId());
            }
            default -> throw ErrorApi.datosInvalidos("Estado no válido");
        }
        return obtener(u.familiaId(), id);
    }

    /** Las devoluciones que vencen hoy o antes, en todas las familias. */
    public int cobrarPendientes() {
        List<Long> familias = jdbc.sql("SELECT DISTINCT familia_id FROM prestamo WHERE estado IN ('ACTIVO', 'VENCIDO') ORDER BY 1")
                .query(Long.class).list();
        int n = 0;
        for (long f : familias) {
            n += cobrarFamilia(f, calendario.hoy(f));
        }
        return n;
    }

    /**
     * Cobra lo prestado más los intereses de los préstamos que vencen hasta {@code hoy}. Sin saldo
     * suficiente no se cobra nada (no hay pagos a medias) y queda VENCIDO.
     */
    public int cobrarFamilia(long familiaId, LocalDate hoy) {
        List<Map<String, Object>> vencen = jdbc.sql("""
                SELECT id, prestatario_id, prestamista_id, cantidad + intereses AS total, estado FROM prestamo
                 WHERE familia_id = ? AND estado IN ('ACTIVO', 'VENCIDO') AND fecha_devolucion <= ? ORDER BY id FOR UPDATE""")
                .params(familiaId, hoy).query().listOfRows();
        int cobrados = 0;
        for (Map<String, Object> p : vencen) {
            long id = n(p, "id");
            long prestatario = n(p, "prestatario_id");
            var monedero = libro.monedero(familiaId, prestatario);
            long total = n(p, "total");
            long saldo = monedero.map(c -> jdbc.sql("SELECT saldo FROM cuenta WHERE id = ?").param(c)
                    .query(Long.class).single()).orElse(0L);
            if (monedero.isEmpty() || libro.monedero(familiaId, n(p, "prestamista_id")).isEmpty() || saldo < total) {
                actualizar(id, "VENCIDO");
                continue;
            }
            devolver(familiaId, id, prestatario, n(p, "prestamista_id"), total, "ACTIVO".equals(p.get("estado")), null);
            cobrados++;
        }
        return cobrados;
    }

    private void devolver(long familiaId, long id, long prestatario, long prestamista, long total, boolean aTiempo,
            Long autor) {
        long origen = libro.monedero(familiaId, prestatario).orElseThrow(ErrorApi::noEncontrado);
        long destino = libro.monedero(familiaId, prestamista).orElseThrow(ErrorApi::noEncontrado);
        Movimiento m = libro.registrar(NuevoMovimiento.de(familiaId, origen, destino, total,
                TipoMovimiento.DEVOLUCION_PRESTAMO, "Devolución del préstamo de " + nombre(prestamista), autor)
                .originadoPor(ORIGEN, id));
        jdbc.sql("UPDATE prestamo SET estado = 'DEVUELTO', devuelto_mov_id = ?, devuelto_en = now() WHERE id = ?")
                .params(m.getId(), id).update();
        if (aTiempo) {
            experiencia.conceder(familiaId, prestatario, "BUEN_PAGADOR");
        }
    }

    private void actualizar(long id, String estado) {
        jdbc.sql("UPDATE prestamo SET estado = ? WHERE id = ?").params(estado, id).update();
    }

    private static void exigir(boolean condicion, String mensaje) {
        if (!condicion) {
            throw ErrorApi.prohibido(mensaje);
        }
    }

    private static void exigirEstado(String actual, String esperado) {
        if (!esperado.equals(actual)) {
            throw ErrorApi.estadoInvalido("El préstamo no está " + esperado.toLowerCase());
        }
    }

    private String nombre(long miembroId) {
        return jdbc.sql("SELECT nombre FROM miembro WHERE id = ?").param(miembroId).query(String.class).single();
    }

    private static long n(Map<String, Object> fila, String columna) {
        return ((Number) fila.get(columna)).longValue();
    }

    private PrestamoDto obtener(long familiaId, long id) {
        return jdbc.sql(SELECT + " WHERE p.familia_id = :familia AND p.id = :id").param("familia", familiaId)
                .param("id", id).query(ServicioPrestamos::dto).single();
    }

    private static final String SELECT = """
            SELECT p.id, p.prestatario_id, a.nombre AS prestatario, p.prestamista_id, b.nombre AS prestamista,
                   p.cantidad, p.intereses, p.fecha_devolucion, p.motivo, p.estado, p.creado_en, p.devuelto_en
              FROM prestamo p JOIN miembro a ON a.id = p.prestatario_id JOIN miembro b ON b.id = p.prestamista_id""";

    private static PrestamoDto dto(ResultSet rs, int fila) throws SQLException {
        long cantidad = rs.getLong("cantidad");
        long intereses = rs.getLong("intereses");
        return new PrestamoDto(rs.getLong("id"), rs.getLong("prestatario_id"), rs.getString("prestatario"),
                rs.getLong("prestamista_id"), rs.getString("prestamista"), cantidad, intereses, cantidad + intereses,
                rs.getObject("fecha_devolucion", LocalDate.class), rs.getString("motivo"), rs.getString("estado"),
                rs.getObject("creado_en", OffsetDateTime.class), rs.getObject("devuelto_en", OffsetDateTime.class));
    }
}
