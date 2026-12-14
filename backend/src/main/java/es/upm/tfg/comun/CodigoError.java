package es.upm.tfg.comun;

import org.springframework.http.HttpStatus;

/**
 * Códigos de error estables de la API (campo {@code codigo} del Problema, RFC 9457).
 * La app los traduce a mensajes pensados para niños.
 */
public enum CodigoError {
    DATOS_INVALIDOS(HttpStatus.BAD_REQUEST, "Datos no válidos"),
    NO_AUTENTICADO(HttpStatus.UNAUTHORIZED, "No autenticado"),
    PROHIBIDO(HttpStatus.FORBIDDEN, "Operación no permitida"),
    MECANICA_BLOQUEADA(HttpStatus.FORBIDDEN, "Todavía no está desbloqueado"),
    NO_ENCONTRADO(HttpStatus.NOT_FOUND, "No encontrado"),
    CORREO_EN_USO(HttpStatus.CONFLICT, "El correo ya está registrado"),
    CODIGO_CADUCADO(HttpStatus.GONE, "Código caducado o ya usado"),
    DEMASIADOS_INTENTOS(HttpStatus.TOO_MANY_REQUESTS, "Demasiados intentos"),
    SALDO_INSUFICIENTE(HttpStatus.CONFLICT, "Saldo insuficiente"),
    ESTADO_INVALIDO(HttpStatus.CONFLICT, "La operación no es válida en el estado actual"),
    YA_CORREGIDO(HttpStatus.CONFLICT, "El movimiento ya está corregido"),
    AGOTADA(HttpStatus.CONFLICT, "No quedan existencias"),
    PRECIO_CAMBIADO(HttpStatus.CONFLICT, "El precio ha cambiado"),
    HUCHA_BLOQUEADA(HttpStatus.CONFLICT, "La hucha está bloqueada"),
    YA_RESPONDIDO(HttpStatus.CONFLICT, "El cuestionario ya está respondido"),
    SEMANA_CERRADA(HttpStatus.CONFLICT, "La semana ya está cerrada");

    private final HttpStatus estado;
    private final String titulo;

    CodigoError(HttpStatus estado, String titulo) {
        this.estado = estado;
        this.titulo = titulo;
    }

    public HttpStatus estado() {
        return estado;
    }

    public String titulo() {
        return titulo;
    }
}
