package es.upm.tfg.reglas;

/**
 * SIMPLE: el interés se calcula solo sobre lo que el hijo ha aportado. COMPUESTO: también sobre los
 * intereses anteriores, así que el dinero crece cada vez más deprisa (RF-19).
 */
public enum Modalidad {
    SIMPLE,
    COMPUESTO
}
