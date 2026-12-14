package es.upm.tfg.progreso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.time.DayOfWeek;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

import es.upm.tfg.PruebaIntegracion;

/** Reglas que garantiza la base de datos en las tablas nuevas de V6. */
class EsquemaIteracion4Test extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    private long familia;
    private long hijo;
    private long admin;
    private long banco;
    private long monedero;

    private void preparar() throws Exception {
        Sesion adulto = registrarFamilia();
        admin = adulto.miembroId();
        familia = adulto.familiaId();
        hijo = altaHijo(adulto, "Lucía", 2016, null);
        banco = jdbc.sql("SELECT id FROM cuenta WHERE familia_id = ? AND tipo = 'BANCO'").param(familia)
                .query(Long.class).single();
        monedero = jdbc.sql("SELECT id FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    private void experiencia(int puntos, String motivo, Long origen) {
        jdbc.sql("""
                INSERT INTO evento_experiencia (familia_id, miembro_id, puntos, motivo, origen_tipo, origen_id)
                VALUES (?, ?, ?, ?, 'PRUEBA', ?)""").params(familia, hijo, puntos, motivo, origen).update();
    }

    private int experienciaDelHijo() {
        return jdbc.sql("SELECT experiencia FROM miembro WHERE id = ?").param(hijo).query(Integer.class).single();
    }

    private static LocalDate lunes() {
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    @Test
    void laExperienciaSeSumaUnaVezYNoSeModifica() throws Exception {
        preparar();
        experiencia(30, "TAREA_APROBADA", 1L);
        experiencia(20, "TAREA_APROBADA", 2L);
        assertThat(experienciaDelHijo()).isEqualTo(50);

        assertThatThrownBy(() -> experiencia(30, "TAREA_APROBADA", 1L)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.sql("UPDATE evento_experiencia SET puntos = 999 WHERE miembro_id = ?")
                .param(hijo).update()).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM evento_experiencia WHERE miembro_id = ?")
                .param(hijo).update()).isInstanceOf(DataAccessException.class);
        assertThat(experienciaDelHijo()).isEqualTo(50);
    }

    @Test
    void laRecompensaDeUnRetoSoloVaDelBancoAlMonedero() throws Exception {
        preparar();
        String mover = """
                INSERT INTO movimiento (familia_id, cuenta_origen_id, cuenta_destino_id, cantidad, tipo, concepto)
                VALUES (?, ?, ?, ?, 'RECOMPENSA_RETO', 'Reto superado')""";
        jdbc.sql(mover).params(familia, banco, monedero, 20).update();
        assertThatThrownBy(() -> jdbc.sql(mover).params(familia, monedero, banco, 5).update())
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void unRetoLlevaObjetivoYCategoriaSegunSuTipo() throws Exception {
        preparar();
        long categoria = jdbc.sql("SELECT id FROM categoria WHERE codigo = 'CAPRICHOS'").query(Long.class).single();
        String reto = """
                INSERT INTO reto (familia_id, hijo_id, tipo, objetivo, categoria_id, semana, recompensa, propuesto_por)
                VALUES (?, ?, ?, ?, ?, ?, 10, ?)""";
        // Cada uno en su semana (V9: un reto por hijo y semana); los que fallan, en semanas libres.
        jdbc.sql(reto).params(familia, hijo, "AHORRAR_CANTIDAD", 50, null, lunes(), admin).update();
        jdbc.sql(reto).params(familia, hijo, "NO_GASTAR_EN_CATEGORIA", null, categoria, lunes().plusWeeks(1), admin).update();
        jdbc.sql(reto).params(familia, hijo, "GASTAR_MENOS", null, null, lunes().plusWeeks(2), admin).update();
        jdbc.sql(reto).params(familia, hijo, "GASTAR_MENOS", null, categoria, lunes().plusWeeks(3), admin).update();

        assertThatThrownBy(() -> jdbc.sql(reto).params(familia, hijo, "AHORRAR_CANTIDAD", null, null, lunes().plusWeeks(10), admin)
                .update()).as("sin objetivo").isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.sql(reto).params(familia, hijo, "NO_TOCAR_HUCHA", 5, null, lunes().plusWeeks(11), admin)
                .update()).as("objetivo de más").isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.sql(reto).params(familia, hijo, "NO_GASTAR_EN_CATEGORIA", null, null, lunes().plusWeeks(12), admin)
                .update()).as("sin categoría").isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.sql(reto).params(familia, hijo, "TASA_AHORRO", 150, null, lunes().plusWeeks(13), admin)
                .update()).as("más del 100 %").isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.sql(reto).params(familia, hijo, "COMPLETAR_TAREAS", 3, null, lunes().plusWeeks(14).plusDays(1), admin)
                .update()).as("semana que no empieza en lunes").isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.sql(reto).params(familia, hijo, "COMPLETAR_TAREAS", 3, null, lunes(), admin)
                .update()).as("dos retos la misma semana").isInstanceOf(DataAccessException.class);
        // Uno retirado no cuenta: se puede proponer otro esa semana.
        jdbc.sql("UPDATE reto SET estado = 'RETIRADO' WHERE hijo_id = ? AND semana = ?").params(hijo, lunes()).update();
        jdbc.sql(reto).params(familia, hijo, "COMPLETAR_TAREAS", 3, null, lunes(), admin).update();
    }

    @Test
    void borrarLaFamiliaBorraTambienSuExperienciaYSusRetos() throws Exception {
        preparar();
        experiencia(30, "TAREA_APROBADA", 1L);
        jdbc.sql("""
                INSERT INTO reto (familia_id, hijo_id, tipo, semana, recompensa, propuesto_por)
                VALUES (?, ?, 'NO_TOCAR_HUCHA', ?, 10, ?)""").params(familia, hijo, lunes(), admin).update();
        jdbc.sql("INSERT INTO logro_miembro (miembro_id, logro_codigo) VALUES (?, 'PRIMERA_TAREA')").param(hijo).update();

        jdbc.sql("SELECT borrar_familia(?)").param(familia).query().singleRow();
        for (String tabla : new String[] {"evento_experiencia", "reto"}) {
            Long quedan = jdbc.sql("SELECT count(*) FROM " + tabla + " WHERE familia_id = ?").param(familia)
                    .query(Long.class).single();
            assertThat(quedan).as(tabla).isZero();
        }
    }
}
