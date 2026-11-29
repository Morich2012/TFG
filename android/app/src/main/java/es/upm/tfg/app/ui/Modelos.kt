package es.upm.tfg.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import es.upm.tfg.app.datos.Asignacion
import es.upm.tfg.app.datos.Cuenta
import es.upm.tfg.app.datos.ErrorApp
import es.upm.tfg.app.datos.Miembro
import es.upm.tfg.app.datos.Repositorio
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Qué pantalla toca según la sesión. */
enum class Pantalla { CARGANDO, ENTRAR, HIJO, ADULTO }

/** Lo que enseñan las pantallas. Un único estado para que Compose repinte al cambiar. */
data class Estado(
    val pantalla: Pantalla = Pantalla.CARGANDO,
    val miembro: Miembro? = null,
    val nombreMoneda: String = "monedas",
    val ocupado: Boolean = false,
    val error: String? = null,
    val aviso: String? = null,
    // Hijo
    val saldo: Long? = null,
    val tareasHoy: List<Asignacion> = emptyList(),
    // Adulto
    val porRevisar: List<Asignacion> = emptyList(),
    val hijos: Map<Long, String> = emptyMap(),
    val monederos: List<Cuenta> = emptyList(),
)

/**
 * Lógica de la app: entrar, cargar los datos de cada rol y las acciones (entregar, aprobar,
 * rechazar). Las pantallas solo leen [estado] y llaman a estos métodos.
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Repositorio(app)
    private val _estado = MutableStateFlow(Estado())
    val estado: StateFlow<Estado> = _estado

    init {
        viewModelScope.launch {
            val recuperada = try {
                repo.recuperarSesion()
            } catch (e: ErrorApp) {
                _estado.update { it.copy(error = e.message) }
                false
            }
            if (recuperada) entrarEnSuPantalla() else _estado.update { it.copy(pantalla = Pantalla.ENTRAR) }
        }
        // Si la sesión se pierde (token de refresco revocado), se vuelve a la entrada.
        viewModelScope.launch {
            repo.sesion.collect { s ->
                if (s == null && _estado.value.pantalla in setOf(Pantalla.HIJO, Pantalla.ADULTO)) {
                    _estado.value = Estado(pantalla = Pantalla.ENTRAR, error = "La sesión ha caducado. Vuelve a entrar.")
                }
            }
        }
    }

    fun entrarAdulto(email: String, contrasena: String) = accion { repo.entrarAdulto(email, contrasena); entrarEnSuPantalla() }

    fun vincular(codigo: String) = accion { repo.vincular(codigo); entrarEnSuPantalla() }

    // Se cambia de pantalla antes de cerrar la sesión para que no salga el aviso de sesión caducada.
    fun salir() = accion { _estado.value = Estado(pantalla = Pantalla.ENTRAR, ocupado = true); repo.salir() }

    fun actualizar() = accion { cargar() }

    /** El hijo entrega su tarea (RF-07). */
    fun entregar(tarea: Asignacion) = accion {
        repo.llamar { repo.api.entregar(familia(), tarea.id) }
        cargar()
        _estado.update { it.copy(aviso = "¡Entregada! Ahora la revisará un adulto.") }
    }

    /** El adulto aprueba la tarea y se ingresa la recompensa (RF-08). */
    fun aprobar(tarea: Asignacion) = accion {
        repo.llamar { repo.api.revisar(familia(), tarea.id, repo.nuevaClave(), mapOf("resultado" to "APROBADA")) }
        cargar()
        _estado.update { it.copy(aviso = "Aprobada: +${tarea.recompensa} ${it.nombreMoneda}") }
    }

    fun rechazar(tarea: Asignacion, motivo: String) = accion {
        repo.llamar {
            repo.api.revisar(familia(), tarea.id, repo.nuevaClave(),
                mapOf("resultado" to "RECHAZADA", "comentario" to motivo))
        }
        cargar()
        _estado.update { it.copy(aviso = "Devuelta para que la repita") }
    }

    fun olvidarMensajes() = _estado.update { it.copy(error = null, aviso = null) }

    // ------------------------------------------------------------ apoyo

    private suspend fun entrarEnSuPantalla() {
        val miembro = repo.sesion.value?.miembro ?: return
        _estado.update {
            it.copy(miembro = miembro, pantalla = if (miembro.esHijo) Pantalla.HIJO else Pantalla.ADULTO)
        }
        cargar()
    }

    private suspend fun cargar() {
        val f = familia()
        val moneda = repo.llamar { repo.api.familia(f) }.nombreMoneda
        if (_estado.value.pantalla == Pantalla.HIJO) {
            val tareas = repo.llamar { repo.api.asignaciones(f) }
            val monedero = repo.llamar { repo.api.cuentas(f) }.firstOrNull { it.tipo == "MONEDERO" }
            _estado.update { it.copy(nombreMoneda = moneda, tareasHoy = tareas, saldo = monedero?.saldo) }
        } else {
            val porRevisar = repo.llamar { repo.api.asignaciones(f, estado = "HECHA") }
            val hijos = repo.llamar { repo.api.miembros(f) }.filter { it.esHijo }.associate { it.id to it.nombre }
            val monederos = repo.llamar { repo.api.cuentas(f) }.filter { it.tipo == "MONEDERO" }
            _estado.update { it.copy(nombreMoneda = moneda, porRevisar = porRevisar, hijos = hijos, monederos = monederos) }
        }
    }

    private fun familia(): Long = repo.sesion.value?.familiaId ?: throw ErrorApp("No hay sesión")

    private fun accion(bloque: suspend () -> Unit) {
        viewModelScope.launch {
            _estado.update { it.copy(ocupado = true, error = null, aviso = null) }
            try {
                bloque()
            } catch (e: ErrorApp) {
                _estado.update { it.copy(error = e.message) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Una respuesta inesperada no debe cerrar la app.
                _estado.update { it.copy(error = "Algo ha fallado: ${e.message ?: e.javaClass.simpleName}") }
            } finally {
                _estado.update { it.copy(ocupado = false) }
            }
        }
    }
}
