package es.upm.tfg.avisos;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Avisos para las notificaciones locales de la app (sin servicios de terceros: la app pregunta cada
 * cierto tiempo). No hay tabla propia: se calculan a partir de lo que ya guarda cada módulo.
 * <ul>
 * <li>Un hijo: el dinero que le llega de otros (pagos, paga, préstamos...), las compras que ya le
 * han dado, las tareas que tiene que repetir, los préstamos que le piden y los servicios que le
 * contratan.</li>
 * <li>Un adulto: lo que espera su respuesta (tareas hechas, compras, préstamos aceptados,
 * adelantos, servicios hechos y donaciones por entregar).</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class ServicioAvisos {

    static final int MAXIMO = 20;

    private final JdbcClient jdbc;

    public ServicioAvisos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<AvisoDto> listar(UsuarioActual u, OffsetDateTime desde) {
        List<AvisoDto> lista = new ArrayList<>();
        if (u.esAdulto()) {
            avisosAdulto(u.familiaId(), desde, lista);
        } else {
            avisosHijo(u.familiaId(), u.miembroId(), desde, lista);
        }
        lista.sort(Comparator.comparing(AvisoDto::cuando).reversed());
        return lista.size() > MAXIMO ? lista.subList(0, MAXIMO) : lista;
    }

    private void avisosHijo(long f, long yo, OffsetDateTime desde, List<AvisoDto> lista) {
        consulta(lista, """
                SELECT 'mov' || m.id, 'DINERO', 'Te han llegado ' || m.cantidad || CASE WHEN m.cantidad = 1 THEN ' bellota' ELSE ' bellotas' END,
                       m.concepto, m.creado_en
                  FROM movimiento m JOIN cuenta c ON c.id = m.cuenta_destino_id
                 WHERE m.familia_id = :f AND c.titular_id = :yo AND m.creado_en > :desde
                   AND m.autor_id IS DISTINCT FROM :yo
                   AND m.tipo NOT IN ('AHORRO', 'RETIRADA_HUCHA', 'CORRECCION')""", f, yo, desde);
        consulta(lista, """
                SELECT 'compra' || c.id, 'COMPRA_ENTREGADA', '¡Ya tienes «' || r.nombre || '»!',
                       'Tus padres te la han dado.', c.resuelta_en
                  FROM compra c JOIN recompensa r ON r.id = c.recompensa_id
                 WHERE c.familia_id = :f AND c.hijo_id = :yo AND c.estado = 'ENTREGADA' AND c.resuelta_en > :desde""",
                f, yo, desde);
        consulta(lista, """
                SELECT 'revision' || rv.id, 'TAREA_RECHAZADA', 'Tienes que repetir «' || t.titulo || '»',
                       coalesce(rv.comentario, ''), rv.revisada_en
                  FROM revision_tarea rv JOIN asignacion_tarea a ON a.id = rv.asignacion_id JOIN tarea t ON t.id = a.tarea_id
                 WHERE a.familia_id = :f AND a.hijo_id = :yo AND rv.resultado = 'RECHAZADA' AND rv.revisada_en > :desde""",
                f, yo, desde);
        consulta(lista, """
                SELECT 'prestamo' || p.id, 'PRESTAMO_PEDIDO', m.nombre || ' te pide un préstamo',
                       p.cantidad || ' bellotas, y te devolverá ' || (p.cantidad + p.intereses) || '.', p.creado_en
                  FROM prestamo p JOIN miembro m ON m.id = p.prestatario_id
                 WHERE p.familia_id = :f AND p.prestamista_id = :yo AND p.estado = 'PROPUESTO' AND p.creado_en > :desde""",
                f, yo, desde);
        consulta(lista, """
                SELECT 'contrato' || cs.id, 'SERVICIO_CONTRATADO', 'Te han contratado «' || s.nombre || '»',
                       'Cuando lo hagas, márcalo como hecho para cobrar.', cs.contratado_en
                  FROM contrato_servicio cs JOIN servicio s ON s.id = cs.servicio_id
                 WHERE cs.familia_id = :f AND cs.hijo_id = :yo AND cs.contratado_en > :desde""", f, yo, desde);
    }

    private void avisosAdulto(long f, OffsetDateTime desde, List<AvisoDto> lista) {
        consulta(lista, """
                SELECT 'hecha' || a.id, 'TAREA_HECHA', m.nombre || ' ha hecho «' || t.titulo || '»',
                       'Revísala para pagarle.', a.hecha_en
                  FROM asignacion_tarea a JOIN tarea t ON t.id = a.tarea_id JOIN miembro m ON m.id = a.hijo_id
                 WHERE a.familia_id = :f AND a.estado = 'HECHA' AND a.hecha_en > :desde""", f, null, desde);
        consulta(lista, """
                SELECT 'pedida' || c.id, 'COMPRA_PEDIDA', m.nombre || ' ha comprado «' || r.nombre || '»',
                       'Dásela cuando puedas y márcala como entregada.', c.pedida_en
                  FROM compra c JOIN recompensa r ON r.id = c.recompensa_id JOIN miembro m ON m.id = c.hijo_id
                 WHERE c.familia_id = :f AND c.estado = 'PEDIDA' AND c.pedida_en > :desde""", f, null, desde);
        consulta(lista, """
                SELECT 'aceptado' || p.id, 'PRESTAMO_ACEPTADO', b.nombre || ' presta ' || p.cantidad || ' bellotas a ' || a.nombre,
                       'Falta tu aprobación.', p.aceptado_en
                  FROM prestamo p JOIN miembro a ON a.id = p.prestatario_id JOIN miembro b ON b.id = p.prestamista_id
                 WHERE p.familia_id = :f AND p.estado = 'ACEPTADO' AND p.aceptado_en > :desde""", f, null, desde);
        consulta(lista, """
                SELECT 'adelanto' || ad.id, 'ADELANTO_PEDIDO', m.nombre || ' pide un adelanto de la paga',
                       ad.cantidad || ' bellotas. Falta tu respuesta.', ad.creado_en
                  FROM adelanto_paga ad JOIN miembro m ON m.id = ad.hijo_id
                 WHERE ad.familia_id = :f AND ad.estado = 'PEDIDO' AND ad.creado_en > :desde""", f, null, desde);
        consulta(lista, """
                SELECT 'servicio' || cs.id, 'SERVICIO_HECHO', m.nombre || ' ha hecho «' || s.nombre || '»',
                       'Págaselo desde el inicio.', cs.hecho_en
                  FROM contrato_servicio cs JOIN servicio s ON s.id = cs.servicio_id JOIN miembro m ON m.id = cs.hijo_id
                 WHERE cs.familia_id = :f AND cs.estado = 'HECHO' AND cs.hecho_en > :desde""", f, null, desde);
        consulta(lista, """
                SELECT 'donacion' || d.id, 'DONACION', m.nombre || ' ha donado a una causa',
                       'Entrega los euros cuando puedas.', d.creada_en
                  FROM donacion d JOIN miembro m ON m.id = d.hijo_id
                 WHERE d.familia_id = :f AND d.estado = 'PENDIENTE' AND d.creada_en > :desde""", f, null, desde);
    }

    private void consulta(List<AvisoDto> lista, String sql, long familia, Long yo, OffsetDateTime desde) {
        var c = jdbc.sql(sql + " ORDER BY 5 DESC LIMIT " + MAXIMO).param("f", familia).param("desde", desde);
        if (yo != null) {
            c = c.param("yo", yo);
        }
        lista.addAll(c.query(ServicioAvisos::aviso).list());
    }

    private static AvisoDto aviso(ResultSet rs, int fila) throws SQLException {
        return new AvisoDto(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getObject(5, OffsetDateTime.class));
    }
}
