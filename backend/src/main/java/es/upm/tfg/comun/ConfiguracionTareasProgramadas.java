package es.upm.tfg.comun;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Activa {@code @Scheduled} para los procesos periódicos del sistema (liquidar intereses, CU-23). */
@Configuration
@EnableScheduling
class ConfiguracionTareasProgramadas {
}
