package es.upm.tfg.progreso;

import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.familia.Miembro;
import es.upm.tfg.familia.ServicioEtapas;
import es.upm.tfg.familia.ServicioFamilia;
import es.upm.tfg.progreso.ProgresoDto.LogroConseguido;
import es.upm.tfg.seguridad.UsuarioActual;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Nivel, experiencia, etapa y logros de un miembro (RF-22, RF-23, RF-34). */
@Service
public class ServicioProgreso {

    private final JdbcClient jdbc;
    private final ServicioFamilia familia;
    private final ServicioEtapas etapas;
    private final ServicioMecanicas mecanicas;

    public ServicioProgreso(JdbcClient jdbc, ServicioFamilia familia, ServicioEtapas etapas,
            ServicioMecanicas mecanicas) {
        this.jdbc = jdbc;
        this.familia = familia;
        this.etapas = etapas;
        this.mecanicas = mecanicas;
    }

    @Transactional(readOnly = true)
    public ProgresoDto obtener(UsuarioActual u, long miembroId) {
        return progreso(mecanicas.visible(u, miembroId));
    }

    /** Los padres fijan la etapa de un hijo, o la devuelven a automática con {@code null} (RF-34). */
    @Transactional
    public ProgresoDto fijarEtapa(UsuarioActual u, long miembroId, Integer etapaFijada) {
        Miembro m = familia.miembroDeLaFamilia(u, miembroId);
        if (m.getRol().esAdulto()) {
            throw ErrorApi.datosInvalidos("La etapa solo es para los hijos");
        }
        m.setEtapaFijada(etapaFijada == null ? null : etapaFijada.shortValue());
        return progreso(m);
    }

    private ProgresoDto progreso(Miembro m) {
        int nivel = m.getNivel();
        Integer etapa = etapas.etapaDe(m);
        return new ProgresoDto(m.getId(), nivel, m.getExperiencia(), CurvaNiveles.experienciaPara(nivel),
                CurvaNiveles.experienciaPara(nivel + 1), etapa,
                m.getEtapaFijada() == null ? null : m.getEtapaFijada().intValue(),
                etapa == null ? null : etapas.etapa(etapa).nombre(), logros(m));
    }

    /** El catálogo de logros de su tipo (de hijo o de adulto), con la fecha de los conseguidos. */
    private List<LogroConseguido> logros(Miembro m) {
        return jdbc.sql("""
                SELECT l.codigo, l.nombre, l.descripcion, l.concepto, l.area_pisa, l.icono, lm.conseguido_en
                  FROM logro l
                  LEFT JOIN logro_miembro lm ON lm.logro_codigo = l.codigo AND lm.miembro_id = ?
                 WHERE l.para_adultos = ?
                 ORDER BY lm.conseguido_en NULLS LAST, l.puntos, l.codigo""")
                .params(m.getId(), m.getRol().esAdulto())
                .query((rs, i) -> new LogroConseguido(rs.getString(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getString(5), rs.getString(6), rs.getObject(7, OffsetDateTime.class)))
                .list();
    }
}
