package es.upm.tfg.reglas;

import es.upm.tfg.prestamos.ServicioPrestamos;
import es.upm.tfg.tienda.ServicioSuscripciones;
import es.upm.tfg.cuentas.ServicioDesbloqueos;
import es.upm.tfg.presupuesto.ServicioPresupuestos;
import es.upm.tfg.retos.ServicioRetos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * El actor Sistema de las reglas periódicas: cada hora (y al arrancar) paga las pagas del día
 * (CU-09), liquida el interés de los periodos cerrados (CU-23), paga el premio de las huchas
 * bloqueadas que llegan a su fecha (RF-20), sube los precios por la inflación
 * (CU-15), cobra las suscripciones del lunes, las devoluciones de los préstamos, cierra las semanas de presupuesto terminadas (CU-25) y los retos de esas semanas (RF-24). Como cada familia tiene su zona horaria, no basta con una ejecución a medianoche del
 * servidor; repetir no es un problema porque {@code liquidacion} lo impide.
 *
 * <p>Se desactiva con {@code app.liquidaciones.activo=false} (lo hacen las pruebas, que llaman a los
 * servicios con fechas fijas).</p>
 */
@Component
@ConditionalOnProperty(name = "app.liquidaciones.activo", havingValue = "true", matchIfMissing = true)
class LiquidadorReglas {

    private static final Logger log = LoggerFactory.getLogger(LiquidadorReglas.class);

    private final ServicioPagas pagas;
    private final ServicioIntereses intereses;
    private final ServicioInflacion inflacion;
    private final ServicioPresupuestos presupuestos;
    private final ServicioRetos retos;
    private final ServicioDesbloqueos desbloqueos;
    private final ServicioSuscripciones suscripciones;
    private final ServicioPrestamos prestamos;

    LiquidadorReglas(ServicioPagas pagas, ServicioIntereses intereses, ServicioInflacion inflacion,
            ServicioPresupuestos presupuestos, ServicioRetos retos, ServicioDesbloqueos desbloqueos,
            ServicioSuscripciones suscripciones, ServicioPrestamos prestamos) {
        this.suscripciones = suscripciones;
        this.prestamos = prestamos;
        this.desbloqueos = desbloqueos;
        this.pagas = pagas;
        this.intereses = intereses;
        this.inflacion = inflacion;
        this.presupuestos = presupuestos;
        this.retos = retos;
    }

    @EventListener(ApplicationReadyEvent.class)
    void alArrancar() {
        liquidar();
    }

    /** Primero la paga, para que el interés y los precios del día vean el dinero que ha entrado. */
    @Scheduled(cron = "${app.liquidaciones.cron:0 5 * * * *}")
    void liquidar() {
        int n = pagas.liquidarPendientes();
        if (n > 0) {
            log.info("Pagas ingresadas: {}", n);
        }
        n = intereses.liquidarPendientes();
        if (n > 0) {
            log.info("Intereses liquidados en {} huchas", n);
        }
        n = desbloqueos.liquidarPendientes();
        if (n > 0) {
            log.info("Huchas desbloqueadas: {}", n);
        }
        n = inflacion.aplicarPendientes();
        if (n > 0) {
            log.info("Precios subidos por la inflación: {}", n);
        }
        // Tras la inflación: la suscripción se cobra al precio nuevo.
        n = suscripciones.cobrarPendientes();
        if (n > 0) {
            log.info("Suscripciones cobradas: {}", n);
        }
        // Tras la paga: la devolución de un préstamo puede contar con ella.
        n = prestamos.cobrarPendientes();
        if (n > 0) {
            log.info("Préstamos devueltos: {}", n);
        }
        n = presupuestos.cerrarPendientes();
        if (n > 0) {
            log.info("Semanas de presupuesto cerradas: {}", n);
        }
        // Después del presupuesto: el reto CUMPLIR_PRESUPUESTO usa su resultado.
        n = retos.resolverPendientes();
        if (n > 0) {
            log.info("Retos cerrados: {}", n);
        }
    }
}
