package es.upm.tfg.progreso;

import es.upm.tfg.comun.CodigoError;
import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.Miembro;
import es.upm.tfg.familia.MiembroRepositorio;
import es.upm.tfg.familia.ServicioEtapas;
import es.upm.tfg.familia.ServicioFamilia;
import es.upm.tfg.progreso.MecanicaMiembroDto.AjusteMecanica;
import es.upm.tfg.progreso.MecanicaMiembroDto.EstadoMecanica;
import es.upm.tfg.seguridad.UsuarioActual;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Qué mecánicas puede usar cada hijo (RF-25, RF-34). Cada mecánica del catálogo pertenece a una
 * etapa y pide un nivel mínimo:
 * <ul>
 *   <li>las de etapas anteriores a la del hijo están desbloqueadas;</li>
 *   <li>las de su etapa, cuando llega a su nivel mínimo;</li>
 *   <li>las de etapas siguientes, bloqueadas.</li>
 * </ul>
 * Con la etapa automática esto es lo mismo que pedir etapa y nivel a la vez, porque cada etapa
 * empieza en un nivel mayor que el de cualquier mecánica de la anterior. La diferencia está cuando
 * los padres fijan la etapa: al adelantarla se abre todo lo de las etapas anteriores, y al
 * retrasarla se cierra lo de las siguientes. Además pueden activar o desactivar una mecánica
 * concreta ({@code mecanica_miembro}), y eso manda sobre todo lo demás. Los adultos no tienen
 * restricciones.
 */
@Service
public class ServicioMecanicas {

    private final JdbcClient jdbc;
    private final MiembroRepositorio miembros;
    private final ServicioFamilia familia;
    private final ServicioEtapas etapas;
    private volatile Map<String, Mecanica> catalogo;

    public ServicioMecanicas(JdbcClient jdbc, MiembroRepositorio miembros, ServicioFamilia familia,
            ServicioEtapas etapas) {
        this.jdbc = jdbc;
        this.miembros = miembros;
        this.familia = familia;
        this.etapas = etapas;
    }

    /** Fila del catálogo {@code mecanica} (lo carga V1 y no cambia en ejecución). */
    record Mecanica(String codigo, String nombre, String concepto, String areaPisa, int etapa, int nivelMinimo,
            boolean implementada) {
    }

    /** Todas las mecánicas del catálogo con su estado para un miembro. Un hijo solo ve las suyas. */
    @Transactional(readOnly = true)
    public List<MecanicaMiembroDto> listar(UsuarioActual u, long miembroId) {
        Miembro m = visible(u, miembroId);
        Map<String, AjusteMecanica> ajustes = ajustes(m.getId());
        return catalogo().values().stream()
                .map(mec -> estado(m, mec, ajustes.getOrDefault(mec.codigo(), AjusteMecanica.AUTOMATICA)))
                .toList();
    }

    /** Los padres adelantan, desactivan o devuelven a automática una mecánica de un hijo. */
    @Transactional
    public MecanicaMiembroDto ajustar(UsuarioActual u, long miembroId, String codigo, AjusteMecanica ajuste) {
        Miembro m = familia.miembroDeLaFamilia(u, miembroId);
        if (m.getRol().esAdulto()) {
            throw ErrorApi.datosInvalidos("Las mecánicas solo se ajustan para los hijos");
        }
        Mecanica mec = catalogo().get(codigo);
        if (mec == null) {
            throw ErrorApi.noEncontrado();
        }
        if (!mec.implementada()) {
            throw ErrorApi.estadoInvalido("La mecánica " + mec.nombre() + " todavía no está disponible en la app");
        }
        if (ajuste == AjusteMecanica.AUTOMATICA) {
            jdbc.sql("DELETE FROM mecanica_miembro WHERE miembro_id = ? AND mecanica_codigo = ?")
                    .params(m.getId(), codigo).update();
        } else {
            jdbc.sql("""
                    INSERT INTO mecanica_miembro (miembro_id, mecanica_codigo, estado, cambiado_por)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT (miembro_id, mecanica_codigo) DO UPDATE SET
                        estado = EXCLUDED.estado, cambiado_por = EXCLUDED.cambiado_por, cambiado_en = now()""")
                    .params(m.getId(), codigo, ajuste.name(), u.miembroId()).update();
        }
        return estado(m, mec, ajuste);
    }

    /** Si el miembro puede usar la mecánica ahora mismo. Los adultos siempre pueden. */
    @Transactional(readOnly = true)
    public boolean activa(long miembroId, String codigo) {
        Miembro m = miembros.findById(miembroId).orElseThrow(ErrorApi::noEncontrado);
        return estado(m, codigo).estado() == EstadoMecanica.DESBLOQUEADA;
    }

    /**
     * Para las operaciones con {@code x-mecanica}: si el miembro del token es un hijo sin la mecánica
     * desbloqueada, responde 403 MECANICA_BLOQUEADA con un texto que entiende un niño.
     */
    @Transactional(readOnly = true)
    public void exigir(UsuarioActual u, String codigo) {
        if (u.esAdulto()) {
            return;
        }
        Miembro m = familia.miembroDeLaFamilia(u, u.miembroId());
        MecanicaMiembroDto e = estado(m, codigo);
        if (e.estado() != EstadoMecanica.DESBLOQUEADA) {
            String detalle = e.desbloqueo() == null ? "Todavía no puedes usar esto" : e.desbloqueo();
            throw new ErrorApi(CodigoError.MECANICA_BLOQUEADA, e.nombre() + ": " + detalle);
        }
    }

    private MecanicaMiembroDto estado(Miembro m, String codigo) {
        Mecanica mec = catalogo().get(codigo);
        if (mec == null) {
            throw new IllegalArgumentException("No existe la mecánica " + codigo);
        }
        AjusteMecanica ajuste = ajustes(m.getId()).getOrDefault(codigo, AjusteMecanica.AUTOMATICA);
        return estado(m, mec, ajuste);
    }

    private MecanicaMiembroDto estado(Miembro m, Mecanica mec, AjusteMecanica ajuste) {
        EstadoMecanica estado;
        String desbloqueo = null;
        if (!mec.implementada()) {
            estado = EstadoMecanica.NO_DISPONIBLE;
            desbloqueo = "Próximamente";
        } else if (m.getRol().esAdulto() || ajuste == AjusteMecanica.ACTIVADA) {
            estado = EstadoMecanica.DESBLOQUEADA;
        } else if (ajuste == AjusteMecanica.DESACTIVADA) {
            estado = EstadoMecanica.BLOQUEADA;
            desbloqueo = "Tus padres la han desactivado por ahora";
        } else {
            desbloqueo = motivoBloqueo(m, mec);
            estado = desbloqueo == null ? EstadoMecanica.DESBLOQUEADA : EstadoMecanica.BLOQUEADA;
        }
        return new MecanicaMiembroDto(mec.codigo(), mec.nombre(), mec.concepto(), mec.areaPisa(), mec.etapa(),
                mec.nivelMinimo(), estado, ajuste, desbloqueo);
    }

    /** {@code null} si la mecánica está desbloqueada por etapa y nivel; si no, cuándo lo estará. */
    private String motivoBloqueo(Miembro m, Mecanica mec) {
        int etapa = etapas.etapaDe(m);
        int nivel = m.getNivel();
        if (mec.etapa() < etapa || (mec.etapa() == etapa && nivel >= mec.nivelMinimo())) {
            return null;
        }
        if (mec.etapa() == etapa) {
            return "Se desbloquea en el nivel " + mec.nivelMinimo();
        }
        if (m.getEtapaFijada() != null) {
            return "Se desbloquea cuando tus padres lo decidan";
        }
        // Etapa siguiente: hace falta su edad y el nivel de la mecánica (que ya incluye el de la etapa).
        int edadMinima = etapas.etapa(mec.etapa()).edadMinima();
        Integer edad = etapas.edad(m);
        if (edad != null && edad < edadMinima) {
            return "Se desbloquea a partir de los " + edadMinima + " años, en el nivel " + mec.nivelMinimo();
        }
        return "Se desbloquea en el nivel " + mec.nivelMinimo();
    }

    /** Un adulto ve a cualquier miembro de su familia; un hijo, solo a sí mismo (RNF-02). */
    Miembro visible(UsuarioActual u, long miembroId) {
        if (!u.esAdulto() && miembroId != u.miembroId()) {
            throw ErrorApi.noEncontrado();
        }
        return familia.miembroDeLaFamilia(u, miembroId);
    }

    private Map<String, AjusteMecanica> ajustes(long miembroId) {
        return jdbc.sql("SELECT mecanica_codigo, estado FROM mecanica_miembro WHERE miembro_id = ?")
                .param(miembroId)
                .query((rs, i) -> Map.entry(rs.getString(1), AjusteMecanica.valueOf(rs.getString(2))))
                .list().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /** Vuelve a leer el catálogo la próxima vez (para las pruebas que lo cambian). */
    void olvidarCatalogo() {
        catalogo = null;
    }

    /** En el orden en que se desbloquean: por etapa, nivel y código. */
    private Map<String, Mecanica> catalogo() {
        Map<String, Mecanica> actual = catalogo;
        if (actual == null) {
            actual = jdbc.sql("""
                    SELECT codigo, nombre, concepto, area_pisa, etapa, nivel_minimo, implementada
                      FROM mecanica ORDER BY etapa, nivel_minimo, codigo""")
                    .query((rs, i) -> new Mecanica(rs.getString(1), rs.getString(2), rs.getString(3),
                            rs.getString(4), rs.getInt(5), rs.getInt(6), rs.getBoolean(7)))
                    .list().stream()
                    .collect(Collectors.toMap(Mecanica::codigo, x -> x, (a, b) -> a, java.util.LinkedHashMap::new));
            catalogo = actual;
        }
        return actual;
    }
}
