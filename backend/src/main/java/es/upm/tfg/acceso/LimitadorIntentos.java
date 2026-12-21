package es.upm.tfg.acceso;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Límite de intentos fallidos seguidos: tras {@code maximo} fallos, la clave queda bloqueada durante
 * {@code bloqueo}. Se usa para el PIN (clave: el dispositivo; un PIN de 4 cifras solo tiene 10.000
 * combinaciones) y para la contraseña del adulto (clave: el correo), para que no se puedan probar
 * contraseñas sin fin.
 *
 * <p>Se guarda en memoria: basta para un único servidor. Con varios habría que llevarlo a la base
 * de datos o a Redis.
 */
@Component
public class LimitadorIntentos {

    private final Map<String, Fallos> fallos = new ConcurrentHashMap<>();
    private final Clock reloj;

    public LimitadorIntentos(Clock reloj) {
        this.reloj = reloj;
    }

    public boolean estaBloqueado(String clave) {
        Fallos f = fallos.get(clave);
        return f != null && f.bloqueadoHasta() != null && reloj.instant().isBefore(f.bloqueadoHasta());
    }

    public void registrarFallo(String clave, int maximo, Duration bloqueo) {
        fallos.compute(clave, (k, f) -> {
            int n = (f == null || f.bloqueadoHasta() != null) ? 1 : f.numero() + 1;
            Instant hasta = n >= maximo ? reloj.instant().plus(bloqueo) : null;
            return new Fallos(n, hasta);
        });
    }

    public void registrarAcierto(String clave) {
        fallos.remove(clave);
    }

    private record Fallos(int numero, Instant bloqueadoHasta) {
    }
}
