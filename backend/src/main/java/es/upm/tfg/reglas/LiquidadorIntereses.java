package es.upm.tfg.reglas;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * El actor Sistema de CU-23: cada hora (y al arrancar) liquida el interés de los periodos que se
 * hayan cerrado. Como cada familia tiene su zona horaria, no basta con una ejecución el lunes a
 * las 00:00 del servidor; liquidar dos veces no es un problema porque {@code liquidacion} lo impide.
 *
 * <p>Se desactiva con {@code app.intereses.activo=false} (lo hacen las pruebas, que llaman al
 * servicio con fechas fijas).</p>
 */
@Component
@ConditionalOnProperty(name = "app.intereses.activo", havingValue = "true", matchIfMissing = true)
class LiquidadorIntereses {

    private static final Logger log = LoggerFactory.getLogger(LiquidadorIntereses.class);

    private final ServicioIntereses intereses;

    LiquidadorIntereses(ServicioIntereses intereses) {
        this.intereses = intereses;
    }

    @EventListener(ApplicationReadyEvent.class)
    void alArrancar() {
        liquidar();
    }

    @Scheduled(cron = "${app.intereses.cron:0 5 * * * *}")
    void liquidar() {
        int pagos = intereses.liquidarPendientes();
        if (pagos > 0) {
            log.info("Intereses liquidados en {} huchas", pagos);
        }
    }
}
