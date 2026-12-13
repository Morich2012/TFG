package es.upm.tfg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;

import com.jayway.jsonpath.JsonPath;

import es.upm.tfg.progreso.RequiereMecanica;

/**
 * Comprueba que el código no se separa del contrato de diseño (contract-first): cada operación que
 * publica el backend (springdoc, /v3/api-docs) existe en docs/diseno/api/openapi.yaml con la misma
 * ruta, el mismo método y el mismo operationId. El contrato tiene más operaciones de las que hay
 * hechas; se irán implementando por iteraciones.
 *
 * <p>También comprueba que cada operación lleva en el código ({@link RequiereMecanica}) la misma
 * mecánica que su etiqueta {@code x-mecanica} del contrato, ni más ni menos.</p>
 */
class ContratoApiTest extends PruebaIntegracion {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping rutas;

    private static final Path CONTRATO = Path.of("..", "docs", "diseno", "api", "openapi.yaml");
    private static final Set<String> METODOS = Set.of("get", "post", "put", "patch", "delete");

    @Test
    void cadaOperacionImplementadaEstaEnElContrato() throws Exception {
        Map<String, String> contrato = operaciones(leerContrato(), "");
        String generado = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Map<String, String> implementadas = operaciones(JsonPath.read(generado, "$"), "/api/v1");

        assertThat(implementadas).isNotEmpty();
        assertThat(contrato).containsAllEntriesOf(implementadas);
    }

    @Test
    void cadaOperacionPideLaMecanicaDeSuEtiquetaXMecanica() throws Exception {
        Map<String, String> contrato = mecanicasDelContrato(leerContrato());
        Map<String, String> codigo = new TreeMap<>();
        Map<String, String> enCodigo = new HashMap<>();
        rutas.getHandlerMethods().values().forEach(m -> {
            String operacion = m.getMethod().getName();
            RequiereMecanica r = m.getMethodAnnotation(RequiereMecanica.class);
            codigo.put(operacion, r == null ? null : r.value());
            enCodigo.put(operacion, Objects.toString(contrato.get(operacion), null));
        });
        assertThat(codigo).as("@RequiereMecanica de cada operación frente a x-mecanica del contrato")
                .containsExactlyInAnyOrderEntriesOf(enCodigo);
        assertThat(codigo.values()).contains("TIENDA", "HUCHA_META");
    }

    /** operationId -> x-mecanica, solo de las operaciones que la tienen. */
    @SuppressWarnings("unchecked")
    private static Map<String, String> mecanicasDelContrato(Map<String, Object> openApi) {
        Map<String, String> resultado = new HashMap<>();
        Map<String, Map<String, Object>> rutas = (Map<String, Map<String, Object>>) openApi.get("paths");
        rutas.values().forEach(metodos -> metodos.forEach((metodo, op) -> {
            if (METODOS.contains(metodo)) {
                Map<String, Object> operacion = (Map<String, Object>) op;
                if (operacion.get("x-mecanica") != null) {
                    resultado.put((String) operacion.get("operationId"), (String) operacion.get("x-mecanica"));
                }
            }
        }));
        return resultado;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> leerContrato() throws Exception {
        try (InputStream in = Files.newInputStream(CONTRATO)) {
            return new Yaml().load(in);
        }
    }

    /** "POST /familias" -> "registrarFamilia". */
    @SuppressWarnings("unchecked")
    private static Map<String, String> operaciones(Map<String, Object> openApi, String prefijo) {
        Map<String, String> resultado = new TreeMap<>();
        Map<String, Map<String, Object>> rutas = (Map<String, Map<String, Object>>) openApi.get("paths");
        rutas.forEach((ruta, metodos) -> metodos.forEach((metodo, op) -> {
            if (METODOS.contains(metodo) && ruta.startsWith(prefijo)) {
                String clave = metodo.toUpperCase() + " " + ruta.substring(prefijo.length());
                resultado.put(clave, (String) ((Map<String, Object>) op).get("operationId"));
            }
        }));
        return resultado;
    }
}
