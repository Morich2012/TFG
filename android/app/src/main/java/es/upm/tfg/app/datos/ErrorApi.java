package es.upm.tfg.app.datos;

/** Error de una llamada, con el código estable del Problema (SALDO_INSUFICIENTE...) y su texto. */
public class ErrorApi extends Exception {

    public static final String SIN_CONEXION = "SIN_CONEXION";
    public static final String NO_AUTENTICADO = "NO_AUTENTICADO";

    private final String codigo;

    public ErrorApi(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    public String codigo() {
        return codigo;
    }

    public boolean sesionCaducada() {
        return NO_AUTENTICADO.equals(codigo);
    }
}
