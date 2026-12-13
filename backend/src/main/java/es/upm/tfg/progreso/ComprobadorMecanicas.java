package es.upm.tfg.progreso;

import es.upm.tfg.seguridad.UsuarioActual;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Aplica {@link RequiereMecanica} (la etiqueta {@code x-mecanica} del contrato) en un único sitio,
 * antes de llegar al controlador: un hijo sin la mecánica desbloqueada recibe 403
 * MECANICA_BLOQUEADA. Va después de {@code ComprobadorFamilia}, para que una familia ajena siga
 * dando 404.
 */
@Component
public class ComprobadorMecanicas implements HandlerInterceptor, WebMvcConfigurer {

    private final ServicioMecanicas mecanicas;

    public ComprobadorMecanicas(ServicioMecanicas mecanicas) {
        this.mecanicas = mecanicas;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(this).addPathPatterns("/api/v1/**").order(Ordered.LOWEST_PRECEDENCE);
    }

    @Override
    public boolean preHandle(HttpServletRequest peticion, HttpServletResponse respuesta, Object handler) {
        if (!(handler instanceof HandlerMethod metodo)) {
            return true;
        }
        RequiereMecanica requiere = metodo.getMethodAnnotation(RequiereMecanica.class);
        if (requiere == null
                || !(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token)) {
            return true; // sin token: Spring Security ya responde 401
        }
        mecanicas.exigir(UsuarioActual.de(token.getToken()), requiere.value());
        return true;
    }
}
