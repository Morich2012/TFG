package es.upm.tfg.app.datos

/**
 * Representaciones de la API (docs/diseno/api/openapi.yaml) con los mismos nombres de campo.
 * Los campos que la API puede omitir son nulos.
 */

data class Miembro(
    val id: Long,
    val rol: String,
    val nombre: String,
    val avatar: String? = null,
    val nivel: Int? = null,
    val etapa: Int? = null,
) {
    val esHijo: Boolean get() = rol == "HIJO"
}

data class Sesion(
    val tokenAcceso: String,
    val tokenRefresco: String,
    val expiraEn: String? = null,
    val familiaId: Long,
    val miembro: Miembro,
)

data class Familia(
    val id: Long,
    val nombre: String,
    val nombreMoneda: String = "monedas",
    val monedasPorEuro: Int = 10,
)

data class Cuenta(
    val id: Long,
    val tipo: String,
    val titularId: Long? = null,
    val nombre: String,
    val saldo: Long,
    val saldoEuros: Double? = null,
)

data class Asignacion(
    val id: Long,
    val tareaId: Long,
    val titulo: String,
    val icono: String? = null,
    val recompensa: Long,
    val hijoId: Long,
    val fecha: String,
    val estado: String,
    val hechaEn: String? = null,
    val comentario: String? = null,
    val movimientoId: Long? = null,
)

/** Error RFC 9457 que devuelve la API, con su código estable. */
data class Problema(
    val title: String? = null,
    val detail: String? = null,
    val codigo: String? = null,
)

/** Error que se enseña en pantalla. */
class ErrorApp(mensaje: String, val codigo: String? = null) : Exception(mensaje)
