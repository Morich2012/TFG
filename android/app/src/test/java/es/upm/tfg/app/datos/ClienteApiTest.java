package es.upm.tfg.app.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/** Pruebas del cliente HTTP contra un servidor simulado (sin Android ni backend real). */
public class ClienteApiTest {

    private static final String SESION = "{\"tokenAcceso\":\"%s\",\"tokenRefresco\":\"%s\",\"familiaId\":1,"
            + "\"miembro\":{\"id\":2,\"rol\":\"HIJO\",\"nombre\":\"Lucía\"}}";

    private MockWebServer servidor;
    private AlmacenEnMemoria almacen;
    private ClienteApi cliente;

    @Before
    public void preparar() throws Exception {
        servidor = new MockWebServer();
        servidor.start();
        almacen = new AlmacenEnMemoria();
        cliente = new ClienteApi(servidor.url("/api/v1/").toString(), almacen);
    }

    @After
    public void cerrar() throws Exception {
        servidor.shutdown();
    }

    @Test
    public void elLoginGuardaLaSesionYUsaElTokenEnLasSiguientesLlamadas() throws Exception {
        servidor.enqueue(json(200, String.format(SESION, "acceso-1", "refresco-1")));
        servidor.enqueue(json(200, "[]"));

        Dto.Sesion s = cliente.ejecutar(cliente.api().crearSesion(Dto.PeticionSesion.conCodigoVinculacion("ABC123", "Móvil")));
        cliente.iniciar(s);
        cliente.ejecutar(cliente.api().listarCuentas(1));

        RecordedRequest login = servidor.takeRequest();
        assertEquals("/api/v1/sesiones", login.getPath());
        assertTrue(login.getBody().readUtf8().contains("\"tipo\":\"CODIGO_VINCULACION\""));
        assertEquals("refresco-1", almacen.tokenRefresco());
        assertEquals("Lucía", almacen.sesion().nombre);
        assertEquals("Bearer acceso-1", servidor.takeRequest().getHeader("Authorization"));
    }

    @Test
    public void unTokenCaducadoSeRenuevaYLaPeticionSeRepite() throws Exception {
        almacen.token = "refresco-1";
        servidor.enqueue(new MockResponse().setResponseCode(401));
        servidor.enqueue(json(200, String.format(SESION, "acceso-2", "refresco-2")));
        servidor.enqueue(json(200, "[{\"id\":7,\"tipo\":\"MONEDERO\",\"nombre\":\"Monedero\",\"saldo\":40}]"));

        List<Dto.Cuenta> cuentas = cliente.ejecutar(cliente.api().listarCuentas(1));

        assertEquals(40, cuentas.get(0).saldo);
        servidor.takeRequest();
        RecordedRequest renovacion = servidor.takeRequest();
        assertTrue(renovacion.getBody().readUtf8().contains("\"tokenRefresco\":\"refresco-1\""));
        assertEquals("Bearer acceso-2", servidor.takeRequest().getHeader("Authorization"));
        assertEquals("refresco-2", almacen.tokenRefresco()); // el servidor rota el token de refresco
    }

    @Test
    public void siElServidorRechazaElTokenDeRefrescoSeBorraLaSesion() {
        almacen.token = "revocado";
        servidor.enqueue(new MockResponse().setResponseCode(401));
        servidor.enqueue(new MockResponse().setResponseCode(401));

        try {
            cliente.ejecutar(cliente.api().listarCuentas(1));
            fail();
        } catch (ErrorApi e) {
            assertTrue(e.sesionCaducada());
        }
        assertNull(almacen.tokenRefresco());
        assertEquals(2, servidor.getRequestCount());
    }

    @Test
    public void losErroresDeLaApiLlevanSuCodigo() {
        servidor.enqueue(new MockResponse().setResponseCode(409)
                .setHeader("Content-Type", "application/problem+json")
                .setBody("{\"codigo\":\"ESTADO_INVALIDO\",\"title\":\"Conflicto\",\"detail\":\"La tarea ya está entregada\",\"status\":409}"));

        try {
            cliente.ejecutar(cliente.api().marcarHecha(1, 5));
            fail();
        } catch (ErrorApi e) {
            assertEquals("ESTADO_INVALIDO", e.codigo());
            assertEquals("La tarea ya está entregada", e.getMessage());
        }
    }

    @Test
    public void cambiarUnaTareaSoloEnviaLoQueCambia() throws Exception {
        servidor.enqueue(json(200, "{\"id\":4,\"titulo\":\"Poner la mesa\",\"recompensa\":8}"));
        Dto.CambiosTarea cambios = new Dto.CambiosTarea();
        cambios.recompensa = 8L;

        cliente.ejecutar(cliente.api().editarTarea(1, 4, cambios));

        RecordedRequest r = servidor.takeRequest();
        assertEquals("PATCH", r.getMethod());
        assertEquals("/api/v1/familias/1/tareas/4", r.getPath());
        assertEquals("{\"recompensa\":8}", r.getBody().readUtf8());
    }

    @Test
    public void laAprobacionEnviaLaClaveDeIdempotencia() throws Exception {
        servidor.enqueue(json(200, "{\"id\":5,\"estado\":\"APROBADA\"}"));

        cliente.ejecutar(cliente.api().revisarTarea(1, 5, "clave-1", new Dto.Revision("APROBADA", null)));

        RecordedRequest r = servidor.takeRequest();
        assertEquals("/api/v1/familias/1/asignaciones/5/revisiones", r.getPath());
        assertEquals("clave-1", r.getHeader("Idempotency-Key"));
        assertEquals("{\"resultado\":\"APROBADA\"}", r.getBody().readUtf8());
    }

    @Test
    public void elAdultoQuitaMonedasConMotivoYDaDeBajaAUnHijo() throws Exception {
        servidor.enqueue(json(201, "{\"id\":9,\"cantidad\":5}"));
        servidor.enqueue(new MockResponse().setResponseCode(204));

        cliente.ejecutar(cliente.api().ajusteManual(1, "clave-1", new Dto.Ajuste(2, -5, "Se rompió la taza")));
        cliente.ejecutar(cliente.api().bajaMiembro(1, 2));

        RecordedRequest ajuste = servidor.takeRequest();
        assertEquals("/api/v1/familias/1/ajustes", ajuste.getPath());
        assertEquals("clave-1", ajuste.getHeader("Idempotency-Key"));
        String cuerpo = ajuste.getBody().readUtf8();
        assertTrue(cuerpo, cuerpo.contains("\"cantidad\":-5"));
        assertTrue(cuerpo, cuerpo.contains("\"hijoId\":2"));
        RecordedRequest baja = servidor.takeRequest();
        assertEquals("DELETE", baja.getMethod());
        assertEquals("/api/v1/familias/1/miembros/2", baja.getPath());
    }

    @Test
    public void elAdultoGeneraElCodigoDeVinculacionDelHijo() throws Exception {
        servidor.enqueue(json(201, "{\"codigo\":\"K7M2-9QXP\",\"expiraEn\":\"2026-11-29T18:10:00Z\"}"));

        Dto.CodigoAcceso c = cliente.ejecutar(cliente.api().generarCodigoVinculacion(1, 2));

        assertEquals("K7M2-9QXP", c.codigo);
        RecordedRequest r = servidor.takeRequest();
        assertEquals("POST", r.getMethod());
        assertEquals("/api/v1/familias/1/miembros/2/codigos-vinculacion", r.getPath());
    }

    @Test
    public void unSegundoAdultoSeUneConLaInvitacion() throws Exception {
        servidor.enqueue(json(201, "{\"codigo\":\"ABCD-1234\",\"expiraEn\":\"2026-12-24T18:00:00Z\"}"));
        servidor.enqueue(json(201, String.format(SESION, "acceso-1", "refresco-1")));

        assertEquals("ABCD-1234", cliente.ejecutar(cliente.api().invitarAdulto(1)).codigo);
        cliente.ejecutar(cliente.api().crearSesion(Dto.PeticionSesion.conCodigoInvitacion("ABCD-1234", "Papá",
                "papa@example.org", "contrasena-1", "Pixel")));

        RecordedRequest invitar = servidor.takeRequest();
        assertEquals("POST", invitar.getMethod());
        assertEquals("/api/v1/familias/1/invitaciones", invitar.getPath());
        String cuerpo = servidor.takeRequest().getBody().readUtf8();
        assertTrue(cuerpo, cuerpo.contains("\"tipo\":\"CODIGO_INVITACION\""));
        assertTrue(cuerpo, cuerpo.contains("\"codigo\":\"ABCD-1234\""));
        assertTrue(cuerpo, cuerpo.contains("\"nombre\":\"Papá\""));
        assertTrue(cuerpo, cuerpo.contains("\"aceptaPrivacidad\":true"));
        assertFalse(cuerpo, cuerpo.contains("tokenRefresco"));
    }

    @Test
    public void sinServidorElErrorEsSinConexion() throws Exception {
        servidor.shutdown();
        try {
            cliente.ejecutar(cliente.api().listarCuentas(1));
            fail();
        } catch (ErrorApi e) {
            assertEquals(ErrorApi.SIN_CONEXION, e.codigo());
        }
    }

    private static MockResponse json(int codigo, String cuerpo) {
        return new MockResponse().setResponseCode(codigo).setHeader("Content-Type", "application/json").setBody(cuerpo);
    }

    private static final class AlmacenEnMemoria implements AlmacenTokens {
        String token;
        SesionGuardada sesion;

        @Override
        public String tokenRefresco() {
            return token;
        }

        @Override
        public SesionGuardada sesion() {
            return sesion;
        }

        @Override
        public void guardar(Dto.Sesion s) {
            token = s.tokenRefresco;
            sesion = new SesionGuardada(s.familiaId, s.miembro.id, s.miembro.rol, s.miembro.nombre);
        }

        @Override
        public void borrar() {
            token = null;
            sesion = null;
        }
    }
}
