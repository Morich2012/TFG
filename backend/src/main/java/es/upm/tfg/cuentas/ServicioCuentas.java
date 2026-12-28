package es.upm.tfg.cuentas;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.upm.tfg.comun.CodigoError;
import es.upm.tfg.comun.ErrorApi;
import es.upm.tfg.seguridad.UsuarioActual;

/**
 * Apertura de cuentas, operaciones de los adultos sobre el libro (ajustes manuales, RF-12, y
 * correcciones, RNF-09) y transferencias entre hermanos (RF-13). Las huchas están en {@link ServicioHuchas}.
 */
@Service
@Transactional
public class ServicioCuentas {

    private final CuentaRepositorio cuentas;
    private final MovimientoRepositorio movimientos;
    private final ServicioLibro libro;
    private final ConsultasCuentas consultas;
    private final JdbcClient jdbc;

    public ServicioCuentas(CuentaRepositorio cuentas, MovimientoRepositorio movimientos, ServicioLibro libro,
            ConsultasCuentas consultas, JdbcClient jdbc) {
        this.jdbc = jdbc;
        this.cuentas = cuentas;
        this.movimientos = movimientos;
        this.libro = libro;
        this.consultas = consultas;
    }

    public Cuenta abrirBanco(long familiaId) {
        return cuentas.save(new Cuenta(familiaId, TipoCuenta.BANCO, null, "Banco familiar"));
    }

    public Cuenta abrirMonedero(long familiaId, long titularId, String nombre) {
        return cuentas.save(new Cuenta(familiaId, TipoCuenta.MONEDERO, titularId, nombre));
    }

    /**
     * Ingreso (cantidad positiva: banco → monedero) o retirada (negativa: monedero → banco)
     * justificada en el monedero de un hijo (RF-12). Si la app repite la petición con la misma
     * {@code Idempotency-Key}, devuelve el movimiento ya hecho sin cobrar dos veces.
     */
    public MovimientoDto ajustar(UsuarioActual u, AjustePeticion p, String clave) {
        var repetido = libro.porClave(u.familiaId(), clave);
        if (repetido.isPresent()) {
            return consultas.movimiento(u.familiaId(), repetido.get().getId());
        }
        long monedero = libro.monedero(u.familiaId(), p.hijoId())
                .orElseThrow(() -> ErrorApi.datosInvalidos("El hijo no existe en esta familia"));
        long banco = libro.banco(u.familiaId());
        boolean ingreso = p.cantidad() > 0;
        NuevoMovimiento n = NuevoMovimiento.de(u.familiaId(), ingreso ? banco : monedero, ingreso ? monedero : banco,
                Math.abs(p.cantidad()), TipoMovimiento.AJUSTE_MANUAL, p.concepto().strip(), u.miembroId())
                .conClave(clave);
        return consultas.movimiento(u.familiaId(), libro.registrar(n).getId());
    }

    /**
     * Un hijo envía monedas de su monedero al de un hermano con un concepto (RF-13): pagar lo que
     * se debe, poner a medias un regalo... Solo entre hermanos activos de la misma familia y nunca a
     * uno mismo. Sin saldo, el disparador responde SALDO_INSUFICIENTE. No da experiencia: si la
     * diera, dos hermanos podrían ganarla pasándose las mismas monedas una y otra vez.
     */
    public MovimientoDto transferir(UsuarioActual u, TransferenciaPeticion p, String clave) {
        var repetido = libro.porClave(u.familiaId(), clave);
        if (repetido.isPresent()) {
            return consultas.movimiento(u.familiaId(), repetido.get().getId());
        }
        if (p.destinatarioId() == u.miembroId()) {
            throw ErrorApi.datosInvalidos("No puedes enviarte bellotas a ti mismo");
        }
        boolean hermano = jdbc.sql("""
                SELECT count(*) > 0 FROM miembro
                 WHERE id = ? AND familia_id = ? AND rol = 'HIJO' AND dado_de_baja_en IS NULL""")
                .params(p.destinatarioId(), u.familiaId()).query(Boolean.class).single();
        Optional<Long> monederoHermano = hermano ? libro.monedero(u.familiaId(), p.destinatarioId()) : Optional.empty();
        long destino = monederoHermano
                .orElseThrow(() -> ErrorApi.datosInvalidos("Solo puedes enviar bellotas a un hermano"));
        long origen = libro.monedero(u.familiaId(), u.miembroId()).orElseThrow(ErrorApi::noEncontrado);
        NuevoMovimiento n = NuevoMovimiento.de(u.familiaId(), origen, destino, p.cantidad(),
                TipoMovimiento.TRANSFERENCIA, p.concepto().strip(), u.miembroId()).conClave(clave);
        return consultas.movimiento(u.familiaId(), libro.registrar(n).getId());
    }

    /**
     * Anula un movimiento con otro igual en sentido contrario, enlazado con corrige_a_id. El
     * original no se toca y solo se corrige una vez (RNF-09). Si el hijo ya gastó ese dinero, no
     * hay saldo para devolverlo y responde SALDO_INSUFICIENTE.
     */
    public MovimientoDto corregir(UsuarioActual u, long movimientoId, CorreccionPeticion p) {
        Movimiento original = movimientos.findByIdAndFamiliaId(movimientoId, u.familiaId())
                .orElseThrow(ErrorApi::noEncontrado);
        if (original.getTipo() == TipoMovimiento.CORRECCION) {
            throw ErrorApi.estadoInvalido("Una corrección no se puede corregir");
        }
        if (movimientos.existsByCorrigeAId(original.getId())) {
            throw new ErrorApi(CodigoError.YA_CORREGIDO);
        }
        NuevoMovimiento n = NuevoMovimiento.de(u.familiaId(), original.getCuentaDestinoId(),
                original.getCuentaOrigenId(), original.getCantidad(), TipoMovimiento.CORRECCION,
                p.concepto().strip(), u.miembroId()).corrigiendo(original.getId());
        return consultas.movimiento(u.familiaId(), libro.registrar(n).getId());
    }
}
