package es.upm.tfg.reglas;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.CalendarioFamilia;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Inflación de la tienda (RF-17, CU-15): el día 1 de cada mes los precios de las recompensas suben
 * el porcentaje que fijan los padres, para que los hijos vean que el dinero guardado sin interés
 * compra cada vez menos.
 *
 * <p><b>Sin perder decimales.</b> Cada recompensa guarda su precio exacto ({@code precio_exacto},
 * con 4 decimales); la inflación sube ese y el precio que se cobra es su redondeo. Así un 1 % al mes
 * sobre 10 monedas no se pierde: a los cinco meses el precio pasa a 11. Si el adulto cambia el precio
 * a mano, el exacto se olvida y se parte del nuevo. Cada cambio de precio queda en el historial con
 * el motivo INFLACION.</p>
 *
 * <p><b>Qué sube.</b> Las recompensas de la tienda que no están archivadas, salvo las de dinero real:
 * su precio es una cantidad de euros al cambio de la familia y no se puede inflar sin cambiar el
 * cambio. Es una regla de la familia, así que sube para todos los hijos; la app la explica a quien
 * tiene desbloqueada la mecánica INFLACION.</p>
 *
 * <p><b>Cuándo.</b> El día 1 de cada mes posterior a la activación, en la zona de la familia, una vez
 * por mes (fila en {@code liquidacion}). Los meses atrasados se aplican en orden.</p>
 */
@Service
public class ServicioInflacion {

    private static final Logger log = LoggerFactory.getLogger(ServicioInflacion.class);
    private static final PeriodicidadRegla MES = PeriodicidadRegla.MENSUAL;

    private final JdbcClient jdbc;
    private final CalendarioFamilia calendario;
    private final TransactionTemplate transaccion;

    public ServicioInflacion(JdbcClient jdbc, CalendarioFamilia calendario, PlatformTransactionManager transacciones) {
        this.jdbc = jdbc;
        this.calendario = calendario;
        this.transaccion = new TransactionTemplate(transacciones);
    }

    private record Regla(int tipoMensualPb, boolean activa, OffsetDateTime activaDesde) {
    }

    @Transactional(readOnly = true)
    public ReglaInflacionDto obtener(UsuarioActual u) {
        Regla r = regla(u.familiaId());
        if (r == null) {
            throw ErrorApi.noEncontrado();
        }
        return dto(u.familiaId(), r);
    }

    /** Crea o cambia la regla. Al crearla o activarla empieza a contar desde ahora. */
    @Transactional
    public ReglaInflacionDto configurar(UsuarioActual u, ReglaInflacionDto p) {
        boolean activa = p.activa() == null || p.activa();
        jdbc.sql("""
                INSERT INTO regla_inflacion (familia_id, tipo_mensual_pb, activa) VALUES (:familia, :tipo, :activa)
                ON CONFLICT (familia_id) DO UPDATE SET
                    tipo_mensual_pb = EXCLUDED.tipo_mensual_pb, activa = EXCLUDED.activa,
                    activa_desde = CASE WHEN regla_inflacion.activa THEN regla_inflacion.activa_desde ELSE now() END""")
                .param("familia", u.familiaId()).param("tipo", p.tipoMensualPb()).param("activa", activa)
                .update();
        return dto(u.familiaId(), regla(u.familiaId()));
    }

    /** Aplica los meses pendientes de todas las familias. Devuelve cuántos precios han cambiado. */
    public int aplicarPendientes() {
        List<Long> familias = jdbc.sql("SELECT familia_id FROM regla_inflacion WHERE activa ORDER BY familia_id")
                .query(Long.class).list();
        int cambios = 0;
        for (long f : familias) {
            cambios += aplicarFamilia(f, calendario.hoy(f));
        }
        return cambios;
    }

    /** Sube los precios por cada día 1 desde la activación hasta {@code hoy} que falte. */
    public int aplicarFamilia(long familiaId, LocalDate hoy) {
        Regla r = regla(familiaId);
        if (r == null || !r.activa()) {
            return 0;
        }
        ZoneId zona = calendario.zona(familiaId);
        LocalDate mes = MES.inicio(r.activaDesde().atZoneSameInstant(zona).toLocalDate());
        if (mes.atStartOfDay(zona).toOffsetDateTime().isBefore(r.activaDesde())) {
            mes = MES.siguiente(mes);
        }
        LocalDate limite = MES.inicio(hoy);
        for (int i = 1; i < ServicioIntereses.MAXIMO_PERIODOS_ATRASADOS; i++) {
            limite = MES.anterior(limite);
        }
        if (mes.isBefore(limite)) {
            mes = limite;
        }
        int cambios = 0;
        for (; !mes.isAfter(hoy); mes = MES.siguiente(mes)) {
            LocalDate m = mes;
            try {
                Integer n = transaccion.execute(e -> subir(familiaId, r.tipoMensualPb(), m));
                cambios += n == null ? 0 : n;
            } catch (RuntimeException e) {
                log.warn("No se pudo aplicar la inflación de la familia {} (mes {})", familiaId, m, e);
            }
        }
        return cambios;
    }

    private int subir(long familiaId, int tipoPb, LocalDate mes) {
        Long liquidacion = jdbc.sql("""
                INSERT INTO liquidacion (familia_id, tipo, referencia_id, periodo) VALUES (?, 'INFLACION', ?, ?)
                ON CONFLICT (tipo, referencia_id, periodo) DO NOTHING RETURNING id""")
                .params(familiaId, familiaId, mes).query(Long.class).optional().orElse(null);
        if (liquidacion == null) {
            return 0;
        }
        List<long[]> cambiados = jdbc.sql("""
                WITH nuevo AS (
                    SELECT id, precio AS antes,
                           round(COALESCE(precio_exacto, precio) * (10000 + :tipo) / 10000.0, 4) AS exacto
                      FROM recompensa
                     WHERE familia_id = :familia AND archivada_en IS NULL AND tipo <> 'DINERO_REAL'
                       FOR UPDATE)
                UPDATE recompensa r SET precio_exacto = n.exacto, precio = GREATEST(1, round(n.exacto))
                  FROM nuevo n WHERE r.id = n.id
                RETURNING r.id, n.antes, r.precio""")
                .param("tipo", tipoPb).param("familia", familiaId)
                .query((rs, i) -> new long[] {rs.getLong(1), rs.getLong(2), rs.getLong(3)}).list();
        int cambios = 0;
        for (long[] c : cambiados) {
            if (c[1] != c[2]) {
                jdbc.sql("""
                        INSERT INTO precio_recompensa (recompensa_id, precio, motivo) VALUES (?, ?, 'INFLACION')
                        ON CONFLICT (recompensa_id, desde) DO UPDATE SET precio = EXCLUDED.precio, motivo = EXCLUDED.motivo""")
                        .params(c[0], c[2]).update();
                cambios++;
            }
        }
        return cambios;
    }

    private Regla regla(long familiaId) {
        return jdbc.sql("SELECT tipo_mensual_pb, activa, activa_desde FROM regla_inflacion WHERE familia_id = ?")
                .param(familiaId)
                .query((rs, i) -> new Regla(rs.getInt(1), rs.getBoolean(2), rs.getObject(3, OffsetDateTime.class)))
                .optional().orElse(null);
    }

    /** La próxima subida: el día 1 siguiente a hoy y a la activación. */
    private ReglaInflacionDto dto(long familiaId, Regla r) {
        LocalDate proxima = null;
        if (r.activa()) {
            LocalDate hoy = calendario.hoy(familiaId);
            LocalDate activacion = r.activaDesde().atZoneSameInstant(calendario.zona(familiaId)).toLocalDate();
            proxima = MES.siguiente(MES.inicio(hoy.isAfter(activacion) ? hoy : activacion));
        }
        return new ReglaInflacionDto(r.tipoMensualPb(), r.activa(), proxima);
    }
}
