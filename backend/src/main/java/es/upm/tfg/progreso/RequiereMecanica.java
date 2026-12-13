package es.upm.tfg.progreso;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca una operación que un hijo solo puede usar con la mecánica desbloqueada: es la etiqueta
 * {@code x-mecanica} del contrato llevada al código. {@link ComprobadorMecanicas} la aplica antes
 * de llegar al controlador y {@code ContratoApiTest} comprueba que coincide con el contrato.
 * A los adultos no les afecta.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface RequiereMecanica {

    /** Código de la tabla {@code mecanica}, p. ej. {@code "HUCHA_META"}. */
    String value();
}
