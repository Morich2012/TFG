package es.upm.tfg.progreso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** XP total para el nivel n = 50·n·(n−1). Las etapas se abren en los niveles 5, 10, 16 y 22. */
class CurvaNivelesTest {

    @Test
    void experienciaDeCadaNivel() {
        assertThat(CurvaNiveles.experienciaPara(1)).isZero();
        assertThat(CurvaNiveles.experienciaPara(2)).isEqualTo(100);
        assertThat(CurvaNiveles.experienciaPara(5)).isEqualTo(1_000);
        assertThat(CurvaNiveles.experienciaPara(10)).isEqualTo(4_500);
        assertThat(CurvaNiveles.experienciaPara(22)).isEqualTo(23_100);
        assertThatThrownBy(() -> CurvaNiveles.experienciaPara(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nivelDeUnaExperiencia() {
        assertThat(CurvaNiveles.nivelDe(0)).isEqualTo(1);
        assertThat(CurvaNiveles.nivelDe(99)).isEqualTo(1);
        assertThat(CurvaNiveles.nivelDe(100)).isEqualTo(2);
        assertThat(CurvaNiveles.nivelDe(999)).isEqualTo(4);
        assertThat(CurvaNiveles.nivelDe(1_000)).isEqualTo(5);
        assertThat(CurvaNiveles.nivelDe(4_500)).isEqualTo(10);
    }
}
